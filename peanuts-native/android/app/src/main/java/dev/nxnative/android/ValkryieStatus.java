package dev.nxnative.android;

import java.util.Locale;
import java.util.Map;

/**
 * VALKRYIE: what Home's dashboard (ValkryieDashboard) says, decided from facts read on the phone. Plain Java, so tests/valkryie can compile and check it
 * without Android. The status never claims more than its three checks:
 * - keys: files/keys/prod.keys is there;
 * - GPU: a readiness check has reported the GPU (gpu.name in Prefs.facts, after the first game start);
 * - space: the app's storage has LOW_SPACE free or more.
 */
final class ValkryieStatus {
    /** Below this much free space the card warns: a game's build and its shader library take several GB */
    static final long LOW_SPACE = 4L << 30;

    enum State { READY, NEEDS_KEYS, NOT_CHECKED, LOW_SPACE }

    final boolean keys;
    final Map<String, String> gpu;   // Prefs.facts on the system driver: gpu.name, vk.api, driver.name, driver.info, … (empty or GLES stand-ins until a check)
    final String glName;             // GLES's renderer (GpuGl): the GPU's name before any check, or null
    final long freeBytes;            // -1: not known
    final String android;            // "Android 17 (SDK 37)"
    final String customDriver;       // the custom driver chosen for all games, or null for the system's

    ValkryieStatus(boolean keys, Map<String, String> gpu, String glName, long freeBytes, String android, String customDriver) {
        this.keys = keys; this.gpu = gpu; this.glName = glName; this.freeBytes = freeBytes; this.android = android; this.customDriver = customDriver;
    }

    boolean gpuChecked() { return gpu.containsKey("gpu.name"); }

    State state() {
        if (!keys) return State.NEEDS_KEYS;
        if (!gpuChecked()) return State.NOT_CHECKED;
        if (freeBytes >= 0 && freeBytes < LOW_SPACE) return State.LOW_SPACE;
        return State.READY;
    }

    String title() {
        switch (state()) {
            case NEEDS_KEYS: return "Keys needed";
            case NOT_CHECKED: return "GPU not checked yet";
            case LOW_SPACE: return "Low on space";
            default: return "Ready to play";
        }
    }

    String line() {
        String space = freeBytes < 0 ? "free space not known" : gib(freeBytes) + " free";
        switch (state()) {
            case NEEDS_KEYS: return "Add your own prod.keys in Settings › Library › Keys. Valkryie Native ships no keys.";
            case NOT_CHECKED: return "Keys found. The GPU check runs when you start a game; " + space + ".";
            case LOW_SPACE: return "Keys found and GPU checked, but only " + space + ". A game build takes several GB.";
            default: return "Keys found, GPU checked, " + space + ".";
        }
    }

    String gpuValue() {
        String n = gpu.get("gpu.name");
        if (n == null) n = glName;
        return n == null || n.trim().isEmpty() ? "Not known yet" : n.trim();
    }

    String driverValue() {
        if (customDriver != null) return customDriver;
        String info = gpu.getOrDefault("driver.info", "").trim(), api = gpu.getOrDefault("vk.api", "").trim();
        if (!info.isEmpty()) return "System, " + info;
        if (!api.isEmpty()) return "System, Vulkan " + api;
        return "System, not checked yet";
    }

    static String gib(long b) { return String.format(Locale.ROOT, "%.1f GB", b / (double) (1L << 30)); }
}
