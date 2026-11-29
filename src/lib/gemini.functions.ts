import { createServerFn } from "@tanstack/react-start";
import { z } from "zod";

// Online lane: Gemini Developer API with the project's GOOGLE_API_KEY secret (server-only).
// gemini-3-flash-preview is the model this key's tier can generate with; gemini-flash-lite-latest is the spare.
const MODELS = ["gemini-3-flash-preview", "gemini-flash-lite-latest"];
const endpoint = (model: string) =>
  `https://generativelanguage.googleapis.com/v1beta/models/${model}:generateContent`;

async function callGemini(key: string, prompt: string): Promise<{ text: string } | { error: string }> {
  let lastError = "Cloud AI unavailable";
  for (const model of MODELS) {
    try {
      const res = await fetch(endpoint(model), {
        method: "POST",
        headers: { "Content-Type": "application/json", "X-goog-api-key": key },
        body: JSON.stringify({ contents: [{ parts: [{ text: prompt }] }] }),
        signal: AbortSignal.timeout(20000),
      });
      if (!res.ok) {
        lastError = `Cloud AI unavailable (${model}: ${res.status})`;
        console.error("Gemini error", model, res.status, (await res.text()).slice(0, 200));
        continue;
      }
      const json = (await res.json()) as { candidates?: { content?: { parts?: { text?: string }[] } }[] };
      const text = (json.candidates?.[0]?.content?.parts ?? []).map((p) => p.text ?? "").join("").trim();
      if (text) return { text };
      lastError = `Cloud AI returned no text (${model})`;
    } catch (e) {
      lastError = `Cloud AI unavailable (${model})`;
      console.error("Gemini request failed", model, e instanceof Error ? `${e.name}: ${e.message}` : e);
    }
  }
  return { error: lastError };
}

export const generateCloudText = createServerFn({ method: "POST" })
  .inputValidator((input: unknown) => z.object({ prompt: z.string().min(1).max(8000) }).strict().parse(input))
  .handler(async ({ data }): Promise<{ text: string } | { error: string }> => {
    const key = process.env["GOOGLE_API_KEY"];
    if (!key) return { error: "Cloud AI key not configured" };
    return callGemini(key, data.prompt);
  });
