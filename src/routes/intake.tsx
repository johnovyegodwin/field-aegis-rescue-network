import { createFileRoute } from "@tanstack/react-router";
import { IntakeModule } from "@/components/aegis/modules/IntakeModule";

export const Route = createFileRoute("/intake")({
  head: () => ({
    meta: [
      { title: "Patient Intake | Aegis Triage" },
      { name: "description", content: "Capture casualty vitals, injuries, symptoms, allergies, and medications with live offline START triage." },
      { property: "og:title", content: "Patient Intake | Aegis Triage" },
      { property: "og:description", content: "Capture casualty vitals, injuries, symptoms, allergies, and medications with live offline START triage." },
      { property: "og:type", content: "website" },
      { name: "twitter:card", content: "summary_large_image" },
    ],
  }),
  component: IntakeModule,
});
