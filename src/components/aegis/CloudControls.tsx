import { useEffect, useState } from "react";
import { useQueryClient } from "@tanstack/react-query";
import { Cloud, LogOut, RefreshCw, Upload, ShieldCheck } from "lucide-react";
import { LovableMark } from "@lovable.dev/cloud-auth-js/react";
import { lovable } from "@/integrations/lovable/index";
import { supabase } from "@/integrations/supabase/client";
import { Button } from "@/components/ui/button";
import { Dialog, DialogContent, DialogHeader, DialogTitle, DialogDescription } from "@/components/ui/dialog";
import { useCloudSession } from "./CloudSession";

interface Props { status: string; syncing: boolean; canSync: boolean; guestCount: number; onSync: () => Promise<void>; onImport: () => Promise<void> }
export function CloudControls({ status, syncing, canSync, guestCount, onSync, onImport }: Props) {
  const { user } = useCloudSession();
  const queryClient = useQueryClient();
  const [open, setOpen] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  useEffect(() => { if (user) { setOpen(false); setBusy(false); } }, [user]);
  async function signIn(provider: "google" | "lovable") {
    setBusy(true); setError(null);
    try {
      const result = await lovable.auth.signInWithOAuth(provider, { redirect_uri: window.location.origin });
      if (result.error) setError("Sign-in could not be completed. Please try again.");
    } catch { setError("Sign-in is unavailable. Your field records remain on this device."); }
    finally { setBusy(false); }
  }
  async function signOut() {
    setBusy(true); setError(null);
    await queryClient.cancelQueries(); queryClient.clear();
    const { error: signOutError } = await supabase.auth.signOut();
    if (signOutError) setError("Sign-out failed. Please try again.");
    setBusy(false);
  }
  return (
    <div className="border-b border-border bg-surface px-5 py-2.5">
      <div className="mx-auto flex max-w-[1520px] flex-wrap items-center justify-between gap-2">
        <div role="status" className="flex min-w-0 items-center gap-2 text-xs text-muted-foreground"><Cloud className="size-4 shrink-0 text-cloud" /><span>{status}</span></div>
        <div className="flex flex-wrap items-center gap-2">
          {user ? <>
            <span className="max-w-48 truncate text-xs text-muted-foreground" data-testid="cloud-account">{user.email ?? "Responder account"}</span>
            {guestCount > 0 && <Button size="sm" variant="outline" disabled={busy || syncing} onClick={async () => { setBusy(true); try { await onImport(); } catch { setError("Field records could not be imported. Please retry."); } finally { setBusy(false); } }}><Upload />Save {guestCount} local records to my account</Button>}
            <Button size="icon" variant="ghost" aria-label="Sync patient records" title="Sync patient records" disabled={!canSync || syncing} onClick={() => { void onSync(); }}><RefreshCw className={syncing ? "animate-spin" : ""} /></Button>
            <Button size="icon" variant="ghost" aria-label="Sign out" title="Sign out" disabled={busy || syncing} onClick={() => { void signOut(); }}><LogOut /></Button>
          </> : <Button size="sm" variant="outline" onClick={() => setOpen(true)}><ShieldCheck />Sign in to save to Cloud</Button>}
        </div>
      </div>
      {error && !open && <p role="alert" className="mx-auto mt-2 max-w-[1520px] text-xs text-destructive">{error}</p>}
      <Dialog open={open} onOpenChange={setOpen}>
        <DialogContent className="w-[calc(100%-2rem)] max-w-sm rounded-lg">
          <DialogHeader><DialogTitle className="font-display">Aegis Triage · Secure sign-in</DialogTitle><DialogDescription>Patient records are private to your account.</DialogDescription></DialogHeader>
          <Button variant="outline" className="google-sign-in h-11" disabled={busy} onClick={() => { void signIn("google"); }}>
            <svg aria-hidden="true" viewBox="0 0 24 24" className="size-[18px]"><path fill="#4285F4" d="M23.49 12.27c0-.79-.07-1.54-.19-2.27H12v4.51h6.47c-.29 1.48-1.14 2.73-2.4 3.58v3h3.86c2.26-2.09 3.56-5.17 3.56-8.82z"/><path fill="#34A853" d="M12 24c3.24 0 5.95-1.08 7.93-2.91l-3.86-3c-1.08.72-2.45 1.16-4.07 1.16-3.13 0-5.78-2.11-6.73-4.96H1.29v3.09C3.26 21.3 7.31 24 12 24z"/><path fill="#FBBC05" d="M5.27 14.29c-.25-.72-.38-1.49-.38-2.29s.14-1.57.38-2.29V6.62H1.29C.47 8.24 0 10.06 0 12s.47 3.76 1.29 5.38l3.98-3.09z"/><path fill="#EA4335" d="M12 4.75c1.77 0 3.35.61 4.6 1.8l3.42-3.42C17.95 1.19 15.24 0 12 0 7.31 0 3.26 2.7 1.29 6.62l3.98 3.09c.95-2.85 3.6-4.96 6.73-4.96z"/></svg>
            Continue with Google
          </Button>
          <Button variant="outline" className="h-11" disabled={busy} onClick={() => { void signIn("lovable"); }}><LovableMark />Continue with Lovable</Button>
          {error && <p role="alert" className="text-sm text-destructive">{error}</p>}
        </DialogContent>
      </Dialog>
    </div>
  );
}