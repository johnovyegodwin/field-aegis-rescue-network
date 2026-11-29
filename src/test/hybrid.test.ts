import { beforeEach, describe, expect, it, vi } from "vitest";

const mocks = vi.hoisted(() => ({
  initializeApp: vi.fn(() => ({ name: "[DEFAULT]" })),
  getGenerativeModel: vi.fn(),
  generateContent: vi.fn(),
  generateCloudText: vi.fn(
    async (_input: { data: { prompt: string } }): Promise<{ text?: string; error?: string }> => ({ error: "off" }),
  ),
}));

vi.mock("firebase/app", () => ({ initializeApp: mocks.initializeApp, getApps: () => [] }));
vi.mock("firebase/ai", () => ({
  getAI: () => ({}),
  GoogleAIBackend: class {},
  InferenceMode: { ONLY_ON_DEVICE: "device", ONLY_IN_CLOUD: "cloud" },
  getGenerativeModel: mocks.getGenerativeModel,
}));

vi.mock("@/lib/gemini.functions", () => ({ generateCloudText: mocks.generateCloudText }));

import { runHybrid } from "@/lib/hybrid";

describe("Firebase hybrid lanes", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    mocks.generateCloudText.mockResolvedValue({ error: "off" });
    mocks.getGenerativeModel.mockReturnValue({ generateContent: mocks.generateContent });
    mocks.generateContent.mockResolvedValue({ response: { text: () => "AI response" } });
  });

  it("keeps the offline lane off the network and on the protocol engine", async () => {
    const result = await runHybrid("offline", "Drill", "Protocol");
    expect(mocks.getGenerativeModel).not.toHaveBeenCalled();
    expect(mocks.generateCloudText).not.toHaveBeenCalled();
    expect(result.source).toBe("rules");
    expect(result.text).toBe("Protocol");
  });

  it("uses cloud inference for an online SITREP", async () => {
    const result = await runHybrid("online", "Drill", "Protocol");
    expect(mocks.getGenerativeModel).toHaveBeenCalledWith(
      expect.anything(),
      expect.objectContaining({ mode: "cloud" }),
    );
    expect(result.text).toBe("AI response");
    expect(result.source).toBe("cloud");
  });

  it("reports the cloud engine when the server lane answers", async () => {
    mocks.generateCloudText.mockResolvedValue({ text: "Server answer" });
    const result = await runHybrid("online", "Drill", "Protocol");
    expect(result.text).toBe("Server answer");
    expect(result.source).toBe("cloud");
    expect(mocks.getGenerativeModel).not.toHaveBeenCalled();
  });

  it("keeps the protocol engine when the cloud lane fails", async () => {
    mocks.generateCloudText.mockRejectedValue(new Error("uplink down"));
    const result = await runHybrid("online", "Drill", "Protocol");
    expect(result.source).toBe("rules");
    expect(result.text).toBe("Protocol");
  });
});
