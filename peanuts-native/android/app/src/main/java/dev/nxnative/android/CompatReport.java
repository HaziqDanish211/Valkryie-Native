package dev.nxnative.android;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * VALKRYIE: what the Mali Compatibility Center (CompatCenterActivity) shows, as plain Java: the system driver's facts (Native.vkSystemInfo) parsed, a Vulkan driver
 * ID's name, the drawing path the replay takes on the picked driver's readiness facts, the devices this app has been tested on, and the shareable report. Detected
 * facts and tested results are kept apart: a device is "tested" only when it is in {@link #TESTED}, which records a real run. Checked on the JVM (CompatReportJvmTest).
 */
final class CompatReport {
    private CompatReport() {}

    /** The system driver's facts: the "key=value" lines, and the device extensions ("x=" lines) as name and spec version, in the driver's order */
    static final class SystemInfo {
        final Map<String, String> facts = new LinkedHashMap<>();
        final List<String[]> extensions = new ArrayList<>();
        String get(String k) { return facts.getOrDefault(k, ""); }
    }

    static SystemInfo parse(String text) {
        SystemInfo s = new SystemInfo();
        if (text == null) { s.facts.put("error", "no host in this process"); return s; }
        for (String line : text.split("\n")) {
            int eq = line.indexOf('=');
            if (eq <= 0) continue;
            String k = line.substring(0, eq), v = line.substring(eq + 1).trim();
            if (k.equals("x")) {
                int sp = v.lastIndexOf(' ');
                s.extensions.add(sp > 0 ? new String[] {v.substring(0, sp), v.substring(sp + 1)} : new String[] {v, ""});
            } else s.facts.put(k, v);
        }
        return s;
    }

    /** VkDriverId's names (Vulkan 1.2, vulkan_core.h); null for one this table does not know */
    private static final String[] DRIVER_IDS = {null, "AMD proprietary", "AMD open-source (AMDVLK)", "Mesa RADV", "NVIDIA proprietary", "Intel proprietary (Windows)",
            "Intel open-source (Mesa)", "Imagination proprietary", "Qualcomm proprietary", "Arm proprietary", "Google SwiftShader", "GGP proprietary", "Broadcom proprietary",
            "Mesa llvmpipe", "MoltenVK", "Core Avionics & Industrial", "Juice", "VeriSilicon proprietary", "Mesa Turnip", "Mesa V3DV", "Mesa PanVK",
            "Samsung proprietary", "Mesa Venus", "Mesa Dozen", "Mesa NVK", "Imagination open-source (Mesa)", "Mesa Honeykrisp"};

    static String driverIdName(String id) {
        try {
            int i = Integer.parseInt(id.trim());
            if (i > 0 && i < DRIVER_IDS.length) return DRIVER_IDS[i];
        } catch (RuntimeException ignored) { }
        return null;
    }

    /** Arm's PCI vendor ID (Mali) */
    static boolean isMali(String vendor) { return "0x13b5".equalsIgnoreCase(vendor == null ? "" : vendor.trim()); }

    static final int PATH_UNKNOWN = -1, PATH_PLACED = 0, PATH_ALIAS = 1, PATH_STAGING = 2, PATH_NONE = 3;

    /**
     * The guest memory path the replay takes on these readiness facts, as vka_dev.c decides it: placed memory maps when they work; else the exported memory alias;
     * else, on Arm's driver (9) or PanVK (20), the Mali shadow/staging buffers; else none. Unknown without the facts
     */
    static int drawPath(Map<String, String> f) {
        if (f == null || !f.containsKey("driver.id")) return PATH_UNKNOWN;
        if ("1".equals(f.get("memory.placedUsable"))) return PATH_PLACED;
        if ("1".equals(f.get("memory.fdAlias"))) return PATH_ALIAS;
        String id = f.get("driver.id");
        return "9".equals(id) || "20".equals(id) ? PATH_STAGING : PATH_NONE;
    }

    static String pathText(int path) {
        switch (path) {
            case PATH_PLACED: return "Placed memory maps: the standard path";
            case PATH_ALIAS: return "Exported memory alias";
            case PATH_STAGING: return "Mali shadow/staging buffers: experimental, slower than placed maps";
            case PATH_NONE: return "None: this driver has neither placed maps nor an alias, so games cannot draw in this build";
            default: return "Not checked yet: run the Readiness check";
        }
    }

    /** One tested result: a real run on a real device, with its source. Model as Build.MODEL reports it */
    static final class Tested {
        final String model, device, gpu, driver, game, result, source;
        Tested(String model, String device, String gpu, String driver, String game, String result, String source) {
            this.model = model; this.device = device; this.gpu = gpu; this.driver = driver; this.game = game; this.result = result; this.source = source;
        }
        @Override public String toString() { return device + " (" + gpu + ", " + driver + "): " + game + ", " + result + " (" + source + ")"; }
    }

    /** Every device Valkryie Native has been run on (docs/compatibility/). Add a row only for a run that happened */
    static final Tested[] TESTED = {
            new Tested("SM-A076B", "Samsung SM-A076B", "Mali-G57 MC2", "system driver, Arm r56p0", "EA SPORTS FC 27", "Playable, no visual glitch",
                    "user report, 2026-12-20; docs/compatibility/SM-A076B.md"),
    };

    /** The tested rows for this model (Build.MODEL); empty when it was never tested */
    static List<Tested> testedFor(String model) {
        List<Tested> out = new ArrayList<>();
        for (Tested t : TESTED) if (t.model.equalsIgnoreCase(model == null ? "" : model.trim())) out.add(t);
        return out;
    }

    /** "Arm proprietary (9)", or the bare number for an ID the table does not know, "" without one */
    static String driverLine(String id) {
        if (id == null || id.isEmpty()) return "";
        String n = driverIdName(id);
        return n == null ? "ID " + id : n + " (" + id + ")";
    }

    /** The shareable report: the phone, the system driver, the picked driver and its path, the tested results, then every extension */
    static String report(String header, SystemInfo sys, String picked, Map<String, String> pickedFacts, boolean stale, String model) {
        StringBuilder r = new StringBuilder(header).append("\n\n== System Vulkan driver (detected now) ==\n");
        if (!sys.get("error").isEmpty()) r.append("Not read: ").append(sys.get("error")).append('\n');
        else {
            r.append("GPU: ").append(sys.get("gpu.name")).append(" (vendor ").append(sys.get("gpu.vendor")).append(isMali(sys.get("gpu.vendor")) ? ", Arm Mali" : "")
                    .append(", device ").append(sys.get("gpu.device")).append(")\n");
            r.append("Vulkan: ").append(sys.get("vk.api")).append(" (loader ").append(sys.get("vk.instance")).append(")\n");
            r.append(String.format(Locale.ROOT, "Driver: %s %s, %s, conformance %s, version %s%n", sys.get("driver.name"), sys.get("driver.info"),
                    driverLine(sys.get("driver.id")), sys.get("driver.conformance"), sys.get("driver.version")));
        }
        r.append("\n== Driver the games use ==\n").append(picked).append('\n');
        r.append("Drawing path: ").append(pathText(drawPath(pickedFacts))).append(stale ? " (from the driver picked before: open this page again)" : "").append('\n');
        r.append("\n== Tested with Valkryie Native ==\n");
        List<Tested> t = testedFor(model);
        if (t.isEmpty()) r.append("This phone: not tested. Detected support does not mean a game runs well.\n");
        for (Tested x : t) r.append("This phone: ").append(x).append('\n');
        r.append("\n== Device extensions (").append(sys.extensions.size()).append(") ==\n");
        for (String[] e : sys.extensions) r.append(e[0]).append(e[1].isEmpty() ? "" : " v" + e[1]).append('\n');
        return r.toString();
    }
}
