// Firebase AI Logic hybrid inference. Browser-only: imported dynamically from event handlers.
// Offline mode -> on-device only (Chrome Gemini Nano), never a network request.
// Online mode -> cloud only (server-side Gemini, with Firebase AI Logic as the browser fallback).
import { firebaseConfig } from "./firebase.config";
import { generateCloudText } from "./gemini.functions";

export type NetMode = "offline" | "online";
export interface AIResult { text: string; source: "nano" | "cloud" | "rules"; ms: number; note?: string }

export const firebaseConfigured = Boolean(firebaseConfig.apiKey && firebaseConfig.projectId && firebaseConfig.appId);

async function model(mode: NetMode) {
  const { initializeApp, getApps } = await import("firebase/app");
  const { getAI, getGenerativeModel, GoogleAIBackend, InferenceMode } = await import("firebase/ai");
  const app = getApps()[0] ?? initializeApp(firebaseConfig);
  const ai = getAI(app, { backend: new GoogleAIBackend() });
  return getGenerativeModel(ai, {
    mode: mode === "offline" ? InferenceMode.ONLY_ON_DEVICE : InferenceMode.ONLY_IN_CLOUD,
    inCloudParams: { model: "gemini-2.5-flash" },
  });
}

async function chromeNano(prompt: string): Promise<string | null> {
  const LM = (globalThis as unknown as { LanguageModel?: { availability: () => Promise<string>; create: () => Promise<{ prompt: (p: string) => Promise<string> }> } }).LanguageModel;
  if (!LM || (await LM.availability()) !== "available") return null;
  return (await (await LM.create()).prompt(prompt));
}

/** Runs an AI prompt in the requested lane; falls back to the deterministic rules text. */
export async function runHybrid(mode: NetMode, prompt: string, fallback: string): Promise<AIResult> {
  const t0 = performance.now();
  const rules = (note: string): AIResult => ({
    text: fallback,
    source: "rules",
    ms: Math.round(performance.now() - t0),
    note,
  });

  if (mode === "offline") {
    // Air-gapped lane: never open a network request, so bedside triage works with zero connectivity.
    try {
      const t = await chromeNano(prompt);
      if (t) return { text: t, source: "nano", ms: Math.round(performance.now() - t0) };
    } catch (e) {
      return rules(e instanceof Error ? e.message : "On-device model unavailable");
    }
    return rules("On-device model unavailable on this device — protocol engine used");
  }

  try {
    const r = await generateCloudText({ data: { prompt: prompt.slice(0, 8000) } });
    if ("text" in r) return { text: r.text, source: "cloud", ms: Math.round(performance.now() - t0) };
  } catch (e) {
    return rules(e instanceof Error ? e.message : "Cloud AI unavailable");
  }

  try {
    if (firebaseConfigured) {
      const m = await model("online");
      const r = await m.generateContent(prompt);
      return { text: r.response.text(), source: "cloud", ms: Math.round(performance.now() - t0) };
    }
  } catch (e) {
    return rules(e instanceof Error ? e.message : "Cloud AI unavailable");
  }

  return rules("Cloud AI unavailable — protocol engine used");
}
