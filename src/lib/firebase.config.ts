// Firebase web app identifiers are public client configuration, not server credentials.
// Deployment-specific VITE_FIREBASE_* values take precedence over this registered app.
const env = import.meta.env;

export const firebaseConfig = {
  apiKey: env["VITE_FIREBASE_API_KEY"] || "AIzaSyAAAxOpEGmqtwNjzGWC4FtC7hdIWTOIkFE",
  projectId: env["VITE_FIREBASE_PROJECT_ID"] || "aegis-triage",
  appId: env["VITE_FIREBASE_APP_ID"] || "1:376044090502:web:31a2e7ef1cba3a3e9e0d07",
  authDomain: env["VITE_FIREBASE_AUTH_DOMAIN"] || "aegis-triage.firebaseapp.com",
};