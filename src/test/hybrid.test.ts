import { beforeEach, describe, expect, it, vi } from "vitest";

const mocks = vi.hoisted(() => ({
  initializeApp: vi.fn(() => ({ name: "[DEFAULT]" })),
  getGenerativeModel: vi.fn(),
  generateContent: vi.fn(),
}));

vi.mock("firebase/app", () => ({ initializeApp: mocks.initializeApp, getApps: () => [] }));
vi.mock("firebase/ai", () => ({
  getAI: () => ({}),
  GoogleAIBackend: class {},
  InferenceMode: { ONLY_ON_DEVICE: "device", ONLY_IN_CLOUD: "cloud" },
  getGenerativeModel: mocks.getGenerativeModel,
}));

vi.mock("@/lib/gemini.functions", () => ({ generateCloudText: vi.fn(async () => ({ error: "off" })) }));

import { runHybrid } from "@/lib/hybrid";

describe("Firebase hybrid lanes", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    mocks.getGenerativeModel.mockReturnValue({ generateContent: mocks.generateContent });
    mocks.generateContent.mockResolvedValue({ response: { text: () => "AI response" } });
  });

  it("uses only on-device inference when offline", async () => {
    const result = await runHybrid("offline", "Drill", "Protocol");
    expect(mocks.getGenerativeModel).toHaveBeenCalledWith(expect.anything(), expect.objectContaining({ mode: "device" }));
    expect(result.source).toBe("nano");
  });

  it("uses only cloud inference for an online SITREP", async () => {
    const result = await runHybrid("online", "Drill", "Protocol");
    expect(mocks.getGenerativeModel).toHaveBeenCalledWith(expect.anything(), expect.objectContaining({ mode: "cloud" }));
    expect(result.text).toBe("AI response");
    expect(result.source).toBe("cloud");
  });

  it("keeps the offline protocol available when the device model fails", async () => {
    mocks.generateContent.mockRejectedValue(new Error("Model unavailable"));
    const result = await runHybrid("offline", "Drill", "Protocol");
    expect(result.source).toBe("rules");
    expect(result.text).toBe("Protocol");
  });
});