import { createFileRoute } from "@tanstack/react-router";
import { AegisApp } from "@/components/aegis/AegisApp";
import { useCloudSession } from "@/components/aegis/CloudSession";

export const Route = createFileRoute("/")({
  head: () => ({
    meta: [
      { title: "Aegis Triage — Mass Casualty Incident Command" },
      { name: "description", content: "Offline-first START/SALT triage with on-device Gemini Nano and Firebase AI Logic cloud escalation." },
      { property: "og:title", content: "Aegis Triage — Mass Casualty Incident Command" },
      { property: "og:description", content: "Offline-first START/SALT triage with on-device Gemini Nano and Firebase AI Logic cloud escalation." },
      { property: "og:type", content: "website" },
      { name: "twitter:card", content: "summary_large_image" },
    ],
  }),
  component: Index,
});

function Index() {
  const { user } = useCloudSession();
  return <AegisApp key={user?.id ?? "guest"} />;
}
