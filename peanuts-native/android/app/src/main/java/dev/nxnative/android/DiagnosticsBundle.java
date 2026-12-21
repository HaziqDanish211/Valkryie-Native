package dev.nxnative.android;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * VALKRYIE (README Phase 8, "Improve diagnostic log export"): one .zip for a bug report, made by the Mali Compatibility Center's Export diagnostics. It holds a
 * README naming what is inside, the texts the page gives (the phone, its GPU drivers, the drawing path, the readiness facts), and the newest MAX_RUNS run logs with
 * what belongs to each (its digest, its power trace). By default every line has the phone's folder paths hidden (LogExcerpt.redact). It never takes keys, games,
 * saves or anything outside the logs folder. Plain Java (DiagnosticsBundleJvmTest); LogProvider serves the file it writes.
 */
final class DiagnosticsBundle {
    private DiagnosticsBundle() {}

    static final int MAX_RUNS = 5;
    static final String PREFIX = "valkryie-diagnostics-";
    static final Pattern NAME = Pattern.compile("valkryie-diagnostics-\\d{8}-\\d{6}\\.zip");
    private static final Pattern RUN_STAMP = Pattern.compile("^(.+)-(\\d{8}-\\d{6})\\.log$");

    /** The bundle's file name for a time stamp "YYYYMMDD-HHMMSS" */
    static String name(String stamp) { return PREFIX + stamp + ".zip"; }

    /** The newest run logs (*.log) of the folder, newest first, at most max */
    static List<File> runs(File dir, int max) {
        File[] f = dir == null ? null : dir.listFiles((d, n) -> n.endsWith(".log"));
        if (f == null) return new ArrayList<>();
        Arrays.sort(f, Comparator.comparingLong(File::lastModified).reversed().thenComparing(File::getName));
        return new ArrayList<>(Arrays.asList(f).subList(0, Math.min(max, f.length)));
    }

    /** What belongs to a run log: its digest (<name>.digest.txt) and its power trace (<title ID>-power-<same time>.csv), those that exist */
    static List<File> companions(File log) {
        List<File> out = new ArrayList<>();
        String n = log.getName();
        File digest = new File(log.getParentFile(), n.substring(0, n.length() - ".log".length()) + LogProviderNames.DIGEST);
        if (digest.isFile()) out.add(digest);
        java.util.regex.Matcher m = RUN_STAMP.matcher(n);
        if (m.find()) {
            File power = new File(log.getParentFile(), m.group(1) + "-power-" + m.group(2) + ".csv");
            if (power.isFile()) out.add(power);
        }
        return out;
    }

    /** Holder of the digest's suffix, so this class needs no Android (LogProvider.DIGEST is the same text) */
    static final class LogProviderNames { static final String DIGEST = ".digest.txt"; private LogProviderNames() {} }

    /**
     * Writes the zip: README.txt (readme, then the list of what is inside), each text of texts (name → content), then each file under logs/, every line through
     * LogExcerpt.redact when hidePaths. Returns the entry names, in order
     */
    static List<String> write(OutputStream os, String readme, Map<String, String> texts, List<File> files, boolean hidePaths) throws IOException {
        List<String> names = new ArrayList<>();
        Map<String, String> all = new LinkedHashMap<>(texts);
        StringBuilder r = new StringBuilder(readme.endsWith("\n") ? readme : readme + "\n");
        r.append("\nInside:\n");
        for (String k : all.keySet()) r.append("  ").append(k).append('\n');
        for (File f : files) r.append("  logs/").append(f.getName()).append(" (").append(f.length()).append(" bytes)\n");
        r.append(hidePaths ? "\nFolder paths are hidden in every file: <storage>/… and <app data>/….\n"
                : "\nFolder paths are NOT hidden: the logs name the folders on this phone.\n");
        try (ZipOutputStream z = new ZipOutputStream(os)) {
            put(z, "README.txt", r.toString(), names);
            for (Map.Entry<String, String> e : all.entrySet()) put(z, e.getKey(), hidePaths ? redactAll(e.getValue()) : e.getValue(), names);
            for (File f : files) {
                String n = "logs/" + f.getName();
                z.putNextEntry(new ZipEntry(n));
                names.add(n);
                if (hidePaths) copyRedacted(f, z); else copy(f, z);
                z.closeEntry();
            }
        }
        return names;
    }

    private static void put(ZipOutputStream z, String name, String text, List<String> names) throws IOException {
        z.putNextEntry(new ZipEntry(name));
        z.write(text.getBytes(StandardCharsets.UTF_8));
        z.closeEntry();
        names.add(name);
    }

    static String redactAll(String text) {
        StringBuilder b = new StringBuilder(text.length());
        for (String l : text.split("\n", -1)) b.append(LogExcerpt.redact(l)).append('\n');
        b.setLength(b.length() - 1);
        return b.toString();
    }

    private static void copyRedacted(File f, OutputStream out) throws IOException {
        Writer w = new OutputStreamWriter(out, StandardCharsets.UTF_8);   // not closed: that would close the zip
        try (BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(f), StandardCharsets.UTF_8))) {
            for (String l; (l = r.readLine()) != null; ) w.write(LogExcerpt.redact(l) + "\n");
        }
        w.flush();
    }

    private static void copy(File f, OutputStream out) throws IOException {
        try (InputStream in = new FileInputStream(f)) {
            byte[] b = new byte[65536];
            for (int n; (n = in.read(b)) > 0; ) out.write(b, 0, n);
        }
    }
}
