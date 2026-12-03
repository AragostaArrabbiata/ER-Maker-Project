package com.ermaker.update;

import java.util.List;

/** Una Release di GitHub: versione, note di rilascio e file allegati. */
public record ReleaseInfo(String tag, Version version, String name, String notes, String pageUrl, List<Asset> assets) {

    /**
     * @param size   byte, oppure -1 se non noto
     * @param sha256 impronta SHA-256 in esadecimale minuscolo, oppure null se non nota
     */
    public record Asset(String name, String url, long size, String sha256) {}

    public Asset find(String assetName) {
        if (assetName == null) return null;
        for (Asset a : assets) if (a.name().equals(assetName)) return a;
        return null;
    }
}
