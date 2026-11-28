import { createServerFn } from "@tanstack/react-start";
import { z } from "zod";
import { requireSupabaseAuth } from "@/integrations/supabase/auth-middleware";
import { patientSchema } from "./patient-schema";

export const listPatientRecords = createServerFn({ method: "POST" })
  .middleware([requireSupabaseAuth])
  .inputValidator((input: unknown) => z.object({ accountId: z.string().uuid(), offset: z.number().int().min(0) }).strict().parse(input))
  .handler(async ({ data, context }) => {
    if (data.accountId !== context.userId) throw new Error("Account changed. Please retry with your current account.");
    const { data: rows, error } = await context.supabase.from("patient_records")
      .select("record").eq("owner_id", context.userId)
      .order("created_at", { ascending: false }).order("patient_id")
      .range(data.offset, data.offset + 199);
    if (error) throw new Error("Patient records could not be loaded. Please retry.");
    return (rows ?? []).map((row) => patientSchema.parse(row.record));
  });

export const savePatientRecords = createServerFn({ method: "POST" })
  .middleware([requireSupabaseAuth])
  .inputValidator((input: unknown) => z.object({ accountId: z.string().uuid(), patients: z.array(patientSchema).min(1).max(100) }).strict().parse(input))
  .handler(async ({ data, context }) => {
    if (data.accountId !== context.userId) throw new Error("Account changed. Records remain queued for the original account.");
    const { error } = await context.supabase.from("patient_records").upsert(data.patients.map((patient) => ({
      owner_id: context.userId, patient_id: patient.id, record: patient,
      created_at: patient.createdAt, updated_at: new Date().toISOString(),
    })), { onConflict: "owner_id,patient_id" });
    if (error) throw new Error("Cloud save failed. Records remain queued on this device.");
    return { saved: data.patients.length };
  });