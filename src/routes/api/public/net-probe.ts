import { createFileRoute } from "@tanstack/react-router";

// Temporary diagnostic: reports what the app server's own runtime can reach.
const TARGETS = [
  "https://www.google.com",
  "https://generativelanguage.googleapis.com/v1beta/models/gemini-flash-latest:generateContent",
];

export const Route = createFileRoute("/api/public/net-probe")({
  server: {
    handlers: {
      GET: async () => {
        const out: Record<string, string> = {};
        for (const url of TARGETS) {
          const t0 = Date.now();
          const post = url.includes("generativelanguage");
          try {
            const res = await fetch(url, {
              method: post ? "POST" : "GET",
              headers: { "Content-Type": "application/json" },
              body: post ? JSON.stringify({ contents: [{ parts: [{ text: "ping" }] }] }) : undefined,
              signal: AbortSignal.timeout(8000),
            });
            out[url] = `${res.status} in ${Date.now() - t0}ms`;
          } catch (e) {
            out[url] = `${e instanceof Error ? `${e.name}: ${e.message}` : String(e)} after ${Date.now() - t0}ms`;
          }
        }
        return Response.json(out);
      },
    },
  },
});
