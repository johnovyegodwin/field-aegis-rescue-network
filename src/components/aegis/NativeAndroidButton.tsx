import { ArrowUpRight, Smartphone } from "lucide-react";

import androidApkAsset from "@/assets/triage-mobile-app.apk.asset.json";

const ANDROID_APP_URL = androidApkAsset.url;

export function NativeAndroidButton() {
  return (
    <a
      href={ANDROID_APP_URL}
      download="Triage-Mobile-App.apk"
      type="application/vnd.android.package-archive"
      aria-label="Download the native Android app APK"
      className="native-android-launch group"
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
