import { createServerFn } from "@tanstack/react-start";
import { z } from "zod";

// Online lane: Gemini Developer API with the project's GOOGLE_API_KEY secret (server-only).
export const generateCloudText = createServerFn({ method: "POST" })
  .inputValidator((input: unknown) => z.object({ prompt: z.string().min(1).max(8000) }).strict().parse(input))
  .handler(async ({ data }): Promise<{ text: string } | { error: string }> => {
    const key = process.env["GOOGLE_API_KEY"];
    if (!key) return { error: "Cloud AI key not configured" };
    const res = await fetch("https://generativelanguage.googleapis.com/v1beta/models/gemini-flash-latest:generateContent", {
      method: "POST",
      headers: { "Content-Type": "application/json", "X-goog-api-key": key },
      body: JSON.stringify({ contents: [{ parts: [{ text: data.prompt }] }] }),
    });
    if (!res.ok) { console.error("Gemini error", res.status, (await res.text()).slice(0, 300)); return { error: "Cloud AI unavailable" }; }
    const json = (await res.json()) as { candidates?: { content?: { parts?: { text?: string }[] } }[] };
    const text = (json.candidates?.[0]?.content?.parts ?? []).map((p) => p.text ?? "").join("").trim();
    return text ? { text } : { error: "Cloud AI returned no text" };
  });
