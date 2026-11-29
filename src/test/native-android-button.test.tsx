import { fireEvent, render, screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";

import androidApkAsset from "@/assets/triage-mobile-app.apk.asset.json";
import { NativeAndroidButton } from "@/components/aegis/NativeAndroidButton";

const LINK_NAME = "Download the native Android app APK";

describe("Native Android download", () => {
  it("downloads the uploaded APK instead of opening the previous website", () => {
    render(<NativeAndroidButton />);

    const link = screen.getByRole("link", { name: LINK_NAME });

    expect(link).toHaveAttribute("href", androidApkAsset.url);
    expect(link).toHaveAttribute("download", "Triage-Mobile-App.apk");
    expect(link).toHaveAttribute("type", "application/vnd.android.package-archive");
    expect(link).not.toHaveAttribute("href", "https://johnovyegodwin.com/");
  });

  it("stays fully expanded on screens that are not crowded", () => {
    render(<NativeAndroidButton />);

    expect(screen.getByRole("link", { name: LINK_NAME })).toHaveAttribute("data-collapsed", "false");
  });

  it("collapses to the icon on the bedside screen and expands before downloading", () => {
    render(<NativeAndroidButton compact />);

    const link = screen.getByRole("link", { name: LINK_NAME });
    expect(link).toHaveAttribute("data-collapsed", "true");

    fireEvent.click(link);
    expect(link).toHaveAttribute("data-collapsed", "false");

    fireEvent.click(link);
    expect(link).toHaveAttribute("data-collapsed", "false");
  });

  it("expands when the collapsed icon takes keyboard focus", () => {
    render(<NativeAndroidButton compact />);

    const link = screen.getByRole("link", { name: LINK_NAME });
    fireEvent.focus(link);

    expect(link).toHaveAttribute("data-collapsed", "false");
  });
});
