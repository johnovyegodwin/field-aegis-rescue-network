import { createFileRoute } from "@tanstack/react-router";
import { PediatricModule } from "@/components/aegis/modules/PediatricModule";

export const Route = createFileRoute("/pediatric")({
  head: () => ({
    meta: [
      { title: "Pediatric Dosage Calculator | Aegis Triage" },
      { name: "description", content: "Calculate patient-specific pediatric emergency medication doses with the offline deterministic protocol engine." },
      { property: "og:title", content: "Pediatric Dosage Calculator | Aegis Triage" },
      { property: "og:description", content: "Calculate patient-specific pediatric emergency medication doses with the offline deterministic protocol engine." },
      { property: "og:type", content: "website" },
      { name: "twitter:card", content: "summary_large_image" },
    ],
  }),
  component: PediatricModule,
});
