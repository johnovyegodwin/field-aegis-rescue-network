import { useEffect, useRef, useState } from "react";
import { ArrowUpRight, Smartphone } from "lucide-react";

import androidApkAsset from "@/assets/triage-mobile-app.apk.asset.json";

const ANDROID_APP_URL = androidApkAsset.url;

type NativeAndroidButtonProps = {
  /** Collapse to the phone icon only, expanding on hover, focus or tap. */
  compact?: boolean;
};

export function NativeAndroidButton({ compact = false }: NativeAndroidButtonProps) {
  const [expanded, setExpanded] = useState(false);
  const hovering = useRef(false);
  const pressedInside = useRef(false);

  useEffect(() => {
    setExpanded(false);
    hovering.current = false;
    pressedInside.current = false;
  }, [compact]);

  useEffect(() => {
    if (!compact || !expanded) return;
    pressedInside.current = false;
    const onPointerDown = () => {
      if (pressedInside.current) {
        pressedInside.current = false;
        return;
      }
      setExpanded(false);
    };
    document.addEventListener("pointerdown", onPointerDown);
    return () => document.removeEventListener("pointerdown", onPointerDown);
  }, [compact, expanded]);

  const collapsed = compact && !expanded;

  return (
    <a
      href={ANDROID_APP_URL}
      download="Triage-Mobile-App.apk"
      type="application/vnd.android.package-archive"
      aria-label="Download the native Android app APK"
      data-collapsed={collapsed ? "true" : "false"}
      className="native-android-launch group"
      onPointerDown={() => {
        pressedInside.current = true;
      }}
      onPointerEnter={(event) => {
        if (event.pointerType !== "mouse") return;
        hovering.current = true;
        setExpanded(true);
      }}
      onPointerLeave={(event) => {
        if (event.pointerType !== "mouse") return;
        hovering.current = false;
        setExpanded(false);
      }}
      onFocus={() => setExpanded(true)}
      onBlur={() => {
        if (!hovering.current) setExpanded(false);
      }}
      onClick={(event) => {
        if (!collapsed) return;
        event.preventDefault();
        setExpanded(true);
      }}
    >
      <span className="native-android-launch__halo" aria-hidden="true" />
      <span className="native-android-launch__icon" aria-hidden="true">
        <Smartphone className="size-5" strokeWidth={2.2} />
        <span className="native-android-launch__status" />
      </span>
      <span className="native-android-launch__copy">
        <span className="native-android-launch__eyebrow">Native field experience</span>
        <span className="native-android-launch__label">Try Native Android App</span>
      </span>
      <span className="native-android-launch__arrow" aria-hidden="true">
        <ArrowUpRight className="size-4" strokeWidth={2.4} />
      </span>
    </a>
  );
}
