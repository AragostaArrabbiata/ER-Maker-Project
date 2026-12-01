package com.ermaker.update;

import java.util.Locale;

/** Sistema operativo / processore in uso e nome dello zip da scaricare per aggiornarsi. */
public final class PlatformInfo {
    private PlatformInfo() {}

    public enum Os { WINDOWS, MAC, LINUX, OTHER }

    /** Nomi dei file allegati a ogni Release (devono coincidere con quelli creati dal workflow). */
    public static final String ASSET_WINDOWS = "ER-Maker-Windows.zip";
    public static final String ASSET_LINUX = "ER-Maker-Linux.zip";
    public static final String ASSET_MAC_INTEL = "ER-Maker-macOS.zip";
    public static final String ASSET_MAC_ARM = "ER-Maker-macOS-AppleSilicon.zip";
    public static final String ASSET_ANDROID_APK = "ER-Maker-Android.apk";
    public static final String ASSET_CHECKSUMS = "SHA256SUMS.txt";

    public static Os os() { return os(System.getProperty("os.name", "")); }

    public static Os os(String osName) {
        String n = osName.toLowerCase(Locale.ROOT);
        if (n.contains("win")) return Os.WINDOWS;
        if (n.contains("mac") || n.contains("darwin")) return Os.MAC;
        if (n.contains("linux") || n.contains("nux")) return Os.LINUX;
        return Os.OTHER;
    }

    public static boolean isArm() { return isArm(System.getProperty("os.arch", "")); }

    public static boolean isArm(String arch) {
        String a = arch.toLowerCase(Locale.ROOT);
        return a.contains("aarch64") || a.contains("arm64");
    }

    /**
     * Zip da scaricare per questo computer, null se non ne esiste uno. La scelta segue il processore della JVM in uso:
     * chi usa la versione Intel su un Mac Apple Silicon (Rosetta) resta sulla versione Intel, quella che sa gia' funzionare.
     */
    public static String desktopAssetName() { return desktopAssetName(os(), System.getProperty("os.arch", "")); }

    public static String desktopAssetName(Os os, String arch) {
        switch (os) {
            case WINDOWS: return isArm(arch) ? null : ASSET_WINDOWS;
            case LINUX:   return isArm(arch) ? null : ASSET_LINUX;     // il workflow costruisce solo Linux x64
            case MAC:     return isArm(arch) ? ASSET_MAC_ARM : ASSET_MAC_INTEL;
            default:      return null;
        }
    }
}
