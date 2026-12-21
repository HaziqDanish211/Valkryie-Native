package dev.nxnative.android;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** VALKRYIE: DiagnosticsBundle on the JVM (tests/valkryie runs it): which logs go in, what comes with each, the paths hidden, the README's list */
public final class DiagnosticsBundleJvmTest {
    private static void check(boolean ok, String what) { if (!ok) throw new AssertionError(what); }

    private static File file(File dir, String name, String text, long time) throws Exception {
        File f = new File(dir, name);
        Files.write(f.toPath(), text.getBytes(StandardCharsets.UTF_8));
        check(f.setLastModified(time), "set time");
        return f;
    }

    public static void main(String[] a) throws Exception {
        File dir = Files.createTempDirectory("diag").toFile();
        try {
            for (int i = 0; i < 7; i++) file(dir, "0100C49025D3E000-2026122" + i + "-100000.log", "[dm] run " + i + " open /storage/emulated/0/Roms/My Game/x.nup failed\n", 1_000_000L * (i + 1));
            file(dir, "0100C49025D3E000-20261226-100000.digest.txt", "digest of 6\n", 1);
            file(dir, "0100C49025D3E000-power-20261226-100000.csv", "t,mw\n", 1);
            file(dir, "0100C49025D3E000-power-20261225-090000.csv", "other run\n", 1);
            file(dir, "fslog-fc27.tsv", "not a run log\n", 9_000_000L);

            List<File> runs = DiagnosticsBundle.runs(dir, DiagnosticsBundle.MAX_RUNS);
            check(runs.size() == 5 && runs.get(0).getName().equals("0100C49025D3E000-20261226-100000.log"), "the five newest, newest first: " + runs);
            List<File> comp = DiagnosticsBundle.companions(runs.get(0));
            check(comp.size() == 2 && comp.get(0).getName().endsWith(".digest.txt") && comp.get(1).getName().equals("0100C49025D3E000-power-20261226-100000.csv"), "digest and power trace: " + comp);
            check(DiagnosticsBundle.companions(runs.get(1)).isEmpty(), "a run with neither");
            check(DiagnosticsBundle.runs(new File(dir, "none"), 5).isEmpty(), "no folder");

            List<File> files = new ArrayList<>();
            for (File r : runs) { files.add(r); files.addAll(DiagnosticsBundle.companions(r)); }
            Map<String, String> texts = new LinkedHashMap<>();
            texts.put("device-and-gpu.txt", "GPU: Mali\nsaves at /data/user/0/dev.x/files/saves\n");
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            List<String> names = DiagnosticsBundle.write(out, "Valkryie Native diagnostics", texts, files, true);
            check(names.get(0).equals("README.txt") && names.get(1).equals("device-and-gpu.txt") && names.size() == 2 + 7, "entries: " + names);

            Map<String, String> zip = new LinkedHashMap<>();
            try (ZipInputStream z = new ZipInputStream(new ByteArrayInputStream(out.toByteArray()))) {
                for (ZipEntry e; (e = z.getNextEntry()) != null; ) zip.put(e.getName(), new String(z.readAllBytes(), StandardCharsets.UTF_8));
            }
            check(zip.keySet().equals(new java.util.LinkedHashSet<>(names)), "the zip holds what write says");
            String readme = zip.get("README.txt");
            check(readme.contains("logs/0100C49025D3E000-20261226-100000.log") && readme.contains("device-and-gpu.txt") && readme.contains("Folder paths are hidden"), "README lists");
            for (Map.Entry<String, String> e : zip.entrySet()) check(!e.getValue().contains("/storage/") && !e.getValue().contains("My Game") && !e.getValue().contains("/data/user"), "hidden in " + e.getKey());
            check(zip.get("logs/0100C49025D3E000-20261226-100000.log").equals("[dm] run 6 open <storage>/… failed\n"), "a log line, hidden");

            ByteArrayOutputStream raw = new ByteArrayOutputStream();
            DiagnosticsBundle.write(raw, "x", texts, files.subList(0, 1), false);
            try (ZipInputStream z = new ZipInputStream(new ByteArrayInputStream(raw.toByteArray()))) {
                String all = "";
                for (ZipEntry e; (e = z.getNextEntry()) != null; ) all += new String(z.readAllBytes(), StandardCharsets.UTF_8);
                check(all.contains("/storage/emulated/0/Roms/My Game") && all.contains("NOT hidden"), "paths kept when asked, and said so");
            }
            check(DiagnosticsBundle.NAME.matcher(DiagnosticsBundle.name("20261221-163000")).matches() && !DiagnosticsBundle.NAME.matcher("../x.zip").matches(), "the name rule");
        } finally {
            File[] f = dir.listFiles();
            if (f != null) for (File x : f) x.delete();
            dir.delete();
        }
        System.out.println("ok");
    }
}
