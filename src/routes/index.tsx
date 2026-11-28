import { createFileRoute } from "@tanstack/react-router";
import { OverviewModule } from "@/components/aegis/modules/OverviewModule";

export const Route = createFileRoute("/")({
  head: () => ({
    meta: [
      { title: "Incident Overview | Aegis Triage" },
      { name: "description", content: "Open the five connected Aegis Triage field modules and monitor the current mass-casualty incident." },
      { property: "og:title", content: "Incident Overview | Aegis Triage" },
      { property: "og:description", content: "Open the five connected Aegis Triage field modules and monitor the current mass-casualty incident." },
      { property: "og:type", content: "website" },
      { name: "twitter:card", content: "summary_large_image" },
    ],
  }),
  component: OverviewModule,
});
