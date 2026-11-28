import { z } from "zod";

export const patientSchema = z.object({
  id: z.string().min(1).max(100), tag: z.string().min(1).max(40), team: z.string().min(1).max(60),
  age: z.number().min(0).max(110), weightKg: z.number().positive().max(500), ambulatory: z.boolean(),
  vitals: z.object({ hr: z.number().min(0).max(300), sbp: z.number().min(0).max(300), dbp: z.number().min(0).max(300), spo2: z.number().min(0).max(100), rr: z.number().min(0).max(300), gcs: z.number().min(0).max(15) }),
  injuries: z.array(z.enum(["burns", "blunt", "hemorrhage", "inhalation", "fracture", "penetrating"])).max(6),
  allergies: z.array(z.string().max(500)).max(50), meds: z.array(z.string().max(500)).max(50),
  symptoms: z.string().max(10000), triage: z.enum(["IMMEDIATE", "DELAYED", "MINIMAL", "EXPECTANT"]),
  transport: z.enum(["AWAITING", "GROUND", "AIR", "TREATED_ON_SITE"]),
  createdAt: z.number().int().nonnegative(), rationale: z.array(z.string().max(1000)).max(30),
});