import { createFileRoute } from "@tanstack/react-router";
import { IncidentBoardModule } from "@/components/aegis/modules/IncidentBoardModule";

export const Route = createFileRoute("/incident-board")({
  head: () => ({
    meta: [
      { title: "Live Incident Board | Aegis Triage" },
      { name: "description", content: "Filter the shared casualty registry by triage category, transport status, and vital-sign stability." },
      { property: "og:title", content: "Live Incident Board | Aegis Triage" },
      { property: "og:description", content: "Filter the shared casualty registry by triage category, transport status, and vital-sign stability." },
      { property: "og:type", content: "website" },
      { name: "twitter:card", content: "summary_large_image" },
    ],
  }),
  component: IncidentBoardModule,
});
