import { createFileRoute } from "@tanstack/react-router";
import { BedsideModule } from "@/components/aegis/modules/BedsideModule";

export const Route = createFileRoute("/bedside")({
  head: () => ({
    meta: [
      { title: "Bedside AI Triage | Aegis Triage" },
      { name: "description", content: "Review casualty-specific START rationale, contraindication alerts, transport status, and hybrid AI bedside actions." },
      { property: "og:title", content: "Bedside AI Triage | Aegis Triage" },
      { property: "og:description", content: "Review casualty-specific START rationale, contraindication alerts, transport status, and hybrid AI bedside actions." },
      { property: "og:type", content: "website" },
      { name: "twitter:card", content: "summary_large_image" },
    ],
  }),
  component: BedsideModule,
});
