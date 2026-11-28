import { startTriage, type Patient, type Injury, type Transport } from "./triage";

type Seed = [string, string, number, boolean, [number, number, number, number, number, number], Injury[], string[], string[], string, Transport];
const SEEDS: Seed[] = [
  ["A-01", "Alpha", 34, false, [138, 82, 50, 86, 34, 11], ["hemorrhage", "blunt"], [], ["warfarin"], "Crush injury left leg under collapsed slab, pale, diaphoretic", "AWAITING"],
  ["A-02", "Alpha", 7, false, [150, 88, 55, 91, 48, 13], ["burns", "inhalation"], ["penicillin"], [], "Child with partial-thickness burns to arms, soot in nares, hoarse voice", "AWAITING"],
  ["A-03", "Alpha", 52, true, [96, 132, 84, 97, 18, 15], ["fracture"], [], [], "Deformed right wrist, walking, alert", "TREATED_ON_SITE"],
  ["B-01", "Bravo", 68, false, [0, 0, 0, 0, 0, 3], ["blunt"], [], [], "Found unresponsive under debris, apneic after airway repositioned", "AWAITING"],
  ["B-02", "Bravo", 45, false, [108, 118, 76, 95, 24, 15], ["blunt", "fracture"], ["morphine"], [], "Suspected femur fracture, cannot walk, oriented", "GROUND"],
  ["B-03", "Bravo", 29, false, [126, 84, 52, 93, 28, 12], ["penetrating", "hemorrhage"], ["latex"], ["oral contraceptive"], "Glass shard to abdomen, tourniquet not applicable", "AWAITING"],
  ["B-04", "Bravo", 4, true, [120, 98, 60, 98, 26, 15], ["blunt"], [], [], "Minor scalp laceration, crying, walking with parent", "TREATED_ON_SITE"],
  ["C-01", "Charlie", 61, false, [112, 196, 110, 90, 26, 10], ["blunt"], ["sulfa"], ["apixaban"], "Head strike, confused, unequal pupils", "AIR"],
  ["C-02", "Charlie", 38, false, [102, 124, 80, 96, 20, 15], ["burns"], [], [], "18% TBSA burns to back, pain 8/10, alert", "AWAITING"],
  ["C-03", "Charlie", 23, true, [88, 120, 78, 99, 16, 15], [], [], [], "Anxiety, minor abrasions", "TREATED_ON_SITE"],
  ["C-04", "Charlie", 74, false, [58, 86, 50, 88, 10, 9], ["inhalation"], [], [], "Smoke exposure, bradycardic, drowsy", "AWAITING"],
  ["D-01", "Delta", 12, false, [132, 92, 58, 94, 30, 14], ["fracture", "blunt"], [], [], "Open tib-fib fracture, alert, cannot walk", "AWAITING"],
];

export function scenarioPatients(): Patient[] {
  const base = Date.UTC(2026, 10, 28, 13, 0);
  return SEEDS.map(([tag, team, age, amb, [hr, sbp, dbp, spo2, rr, gcs], injuries, allergies, meds, symptoms, transport], i) => {
    const vitals = { hr, sbp, dbp, spo2, rr, gcs };
    const t = startTriage({ age, ambulatory: amb, vitals, injuries });
    return { id: tag, tag, team, age, weightKg: age < 12 ? (age + 4) * 2 : 75, ambulatory: amb, vitals, injuries, allergies, meds, symptoms, transport, createdAt: base + i * 180000, ...t };
  });
}
