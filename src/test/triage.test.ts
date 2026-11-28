import { describe, expect, it } from "vitest";
import { startTriage, estimateWeight } from "@/lib/triage";
const v = { hr: 90, sbp: 120, dbp: 80, spo2: 98, rr: 18, gcs: 15 };
describe("START triage", () => {
  it("walking wounded is minimal", () => expect(startTriage({ age: 30, ambulatory: true, vitals: v, injuries: [] }).triage).toBe("MINIMAL"));
  it("apneic is expectant", () => expect(startTriage({ age: 30, ambulatory: false, vitals: { ...v, rr: 0 }, injuries: [] }).triage).toBe("EXPECTANT"));
  it("RR > 30 is immediate", () => expect(startTriage({ age: 30, ambulatory: false, vitals: { ...v, rr: 34 }, injuries: [] }).triage).toBe("IMMEDIATE"));
  it("stable non-ambulatory is delayed", () => expect(startTriage({ age: 30, ambulatory: false, vitals: v, injuries: [] }).triage).toBe("DELAYED"));
  it("APLS weight for 6y is 20kg", () => expect(estimateWeight(6)).toBe(20));
});
