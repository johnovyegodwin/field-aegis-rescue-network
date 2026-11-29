import { render, screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";

import androidApkAsset from "@/assets/triage-mobile-app.apk.asset.json";
import { NativeAndroidButton } from "@/components/aegis/NativeAndroidButton";

describe("Native Android download", () => {
  it("downloads the uploaded APK instead of opening the previous website", () => {
    render(<NativeAndroidButton />);

    const link = screen.getByRole("link", { name: "Download the native Android app APK" });

    expect(link).toHaveAttribute("href", androidApkAsset.url);
    expect(link).toHaveAttribute("download", "Triage-Mobile-App.apk");
    expect(link).toHaveAttribute("type", "application/vnd.android.package-archive");
    expect(link).not.toHaveAttribute("href", "https://johnovyegodwin.com/");
  });
});
