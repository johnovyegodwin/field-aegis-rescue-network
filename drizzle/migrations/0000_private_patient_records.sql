CREATE TABLE public.patient_records (
  owner_id uuid NOT NULL,
  patient_id text NOT NULL,
  record jsonb NOT NULL CHECK (jsonb_typeof(record) = 'object'),
  created_at bigint NOT NULL,
  updated_at timestamptz NOT NULL DEFAULT now(),
  PRIMARY KEY (owner_id, patient_id)
);
GRANT SELECT, INSERT, UPDATE ON public.patient_records TO authenticated;
GRANT ALL ON public.patient_records TO service_role;
ALTER TABLE public.patient_records ENABLE ROW LEVEL SECURITY;
CREATE POLICY "Read own patient records" ON public.patient_records FOR SELECT TO authenticated USING (owner_id = (select auth.uid()));
CREATE POLICY "Create own patient records" ON public.patient_records FOR INSERT TO authenticated WITH CHECK (owner_id = (select auth.uid()));
CREATE POLICY "Update own patient records" ON public.patient_records FOR UPDATE TO authenticated USING (owner_id = (select auth.uid())) WITH CHECK (owner_id = (select auth.uid()));
CREATE INDEX patient_records_owner_created_idx ON public.patient_records (owner_id, created_at DESC, patient_id);
