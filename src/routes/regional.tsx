import { createFileRoute } from "@tanstack/react-router";
import { RegionalModule } from "@/components/aegis/modules/RegionalModule";

export const Route = createFileRoute("/regional")({
  head: () => ({
    meta: [
      { title: "Regional Command | Aegis Triage" },
      { name: "description", content: "Coordinate hospital capacity, transport priority, and cloud-generated incident command situation reports." },
      { property: "og:title", content: "Regional Command | Aegis Triage" },
      { property: "og:description", content: "Coordinate hospital capacity, transport priority, and cloud-generated incident command situation reports." },
      { property: "og:type", content: "website" },
      { name: "twitter:card", content: "summary_large_image" },
    ],
  }),
  component: RegionalModule,
});
