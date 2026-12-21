package dev.nxnative.android;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * VALKRYIE (README Phase 7): a game log made short enough to copy and paste beside a game report (Mali Compatibility Center › Write a game report). It keeps the
 * build lines, every line that names an error, a crash or how the run ended, a count of the long frames, and the last lines; it hides the phone's folder paths
 * (the game's folder names among them) and cuts the whole to MAX_CHARS. It also reads the run's frame rate from the log's "[vk] fps:" lines, which a report may carry
 * with the log's name as its source. Plain Java (LogExcerptJvmTest).
 */
final class LogExcerpt {
    private LogExcerpt() {}

    static final int LINE_CHARS = 300, TAIL_LINES = 40, MAX_PROBLEM_LINES = 60, MAX_CHARS = 24_000, MIN_FPS_SAMPLES = 3;

    private static final Pattern FPS = Pattern.compile("\\[vk\\] fps: ([0-9]+(?:\\.[0-9]+)?) game frames");
    private static final Pattern PROBLEM = Pattern.compile("(?i)\\b(error|fatal|abort(ed)?|crash(ed)?|sigsegv|sigbus|sigabrt|panic|exception|failed|stopped|exit(ed)?)\\b");
    private static final Pattern PATH = Pattern.compile("(/storage/emulated/[0-9]+|/storage/[0-9A-F]{4}-[0-9A-F]{4}|/sdcard|/data/user/[0-9]+|/data/data)(/[^\\s:,;'\")]*(?:(?: [^\\s/:,;'\")]+)* [^\\s/:,;'\")]*/[^\\s:,;'\")]*)*)?");   // a folder name with spaces: the words up to one with a slash (over-hiding is fine)

    /** The run's frame rates from its "[vk] fps:" lines: their count, median and 10th percentile */
    static final class Fps {
        final int samples;
        final double median, p10;
        Fps(int samples, double median, double p10) { this.samples = samples; this.median = median; this.p10 = p10; }
        /** "median 20.8, p10 12.8 (14 samples)" */
        @Override public String toString() { return String.format(Locale.ROOT, "median %.1f, p10 %.1f (%d samples)", median, p10, samples); }
    }

    /** The frame rate of a log; null with fewer than MIN_FPS_SAMPLES lines (too few to say anything) */
    static Fps fps(String log) {
        List<Double> v = new ArrayList<>();
        Matcher m = FPS.matcher(log == null ? "" : log);
        while (m.find()) v.add(Double.parseDouble(m.group(1)));
        if (v.size() < MIN_FPS_SAMPLES) return null;
        double[] a = v.stream().mapToDouble(Double::doubleValue).toArray();
        Arrays.sort(a);
        return new Fps(a.length, quantile(a, 0.5), quantile(a, 0.1));
    }

    /** The q quantile of sorted values, by linear interpolation */
    static double quantile(double[] sorted, double q) {
        double pos = q * (sorted.length - 1);
        int lo = (int) Math.floor(pos), hi = (int) Math.ceil(pos);
        return sorted[lo] + (sorted[hi] - sorted[lo]) * (pos - lo);
    }

    /** A line as the excerpt shows it: folder paths hidden, cut to LINE_CHARS */
    static String show(String line) {
        String r = redact(line);
        return r.length() <= LINE_CHARS ? r : r.substring(0, LINE_CHARS) + " …";
    }

    /** A line with the phone's folder paths hidden: "/storage/emulated/0/Roms/x.nup" becomes "<storage>/…" */
    static String redact(String line) {
        Matcher m = PATH.matcher(line);
        StringBuffer b = new StringBuffer();
        while (m.find()) {
            String root = m.group(1);
            String name = root.startsWith("/data") ? "<app data>" : "<storage>";
            m.appendReplacement(b, Matcher.quoteReplacement(m.group(2) == null ? name : name + "/…"));
        }
        m.appendTail(b);
        return b.toString();
    }

    /**
     * The excerpt: a heading with the log's name, the build lines ([nxlaunch] build, DM_BUILD_COMMIT), the lines that name a problem or the end (at most
     * MAX_PROBLEM_LINES, then how many more), the count of long frames, the last TAIL_LINES lines; folder paths hidden, cut to MAX_CHARS
     */
    static String excerpt(String name, String log) {
        String[] lines = (log == null ? "" : log).split("\n", -1);
        StringBuilder b = new StringBuilder("--- log excerpt: ").append(name).append(" (").append(lines.length).append(" lines; folder paths hidden) ---\n");
        int longFrames = 0, problems = 0;
        List<String> build = new ArrayList<>(), found = new ArrayList<>();
        for (String l : lines) {
            if (l.contains("[longframe]")) { longFrames++; continue; }
            if (l.startsWith("[nxlaunch] build ") || l.contains("DM_BUILD_COMMIT=") || l.contains("NX_BUILD_TAG=")) { build.add(l); continue; }
            if (l.startsWith("[nxlaunch] env ")) continue;   // the environment: paths, not findings
            if (PROBLEM.matcher(l.replaceAll("\\b0 (failed|errors?)\\b", "")).find()) {   // "(0 failed" is a count, not a problem
                problems++; if (found.size() < MAX_PROBLEM_LINES) found.add(l); }
        }
        for (String l : build) b.append(show(l)).append('\n');
        Fps f = fps(log);
        b.append("frame rate: ").append(f == null ? "fewer than " + MIN_FPS_SAMPLES + " [vk] fps: lines" : f.toString()).append('\n');
        b.append("long frames ([longframe] lines): ").append(longFrames).append('\n');
        b.append("\n-- lines naming an error, a crash or the end (").append(problems).append(") --\n");
        for (String l : found) b.append(show(l)).append('\n');
        if (problems > found.size()) b.append("… ").append(problems - found.size()).append(" more\n");
        b.append("\n-- last lines --\n");
        int end = lines.length;
        while (end > 0 && lines[end - 1].isEmpty()) end--;
        for (int i = Math.max(0, end - TAIL_LINES); i < end; i++) b.append(show(lines[i])).append('\n');
        if (b.length() > MAX_CHARS) {
            b.setLength(MAX_CHARS);
            b.append("\n… cut at ").append(MAX_CHARS).append(" characters: share the whole log for the rest\n");
        }
        return b.toString();
    }

    /** The run's length from the log's name (<title ID>-YYYYMMDD-HHMMSS.log) to when it was last written, in seconds; -1 when the name has no time */
    static long seconds(String name, long lastModifiedMs, java.util.TimeZone zone) {
        Matcher m = Pattern.compile("-(\\d{8})-(\\d{6})\\.log$").matcher(name == null ? "" : name);
        if (!m.find()) return -1;
        java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("yyyyMMddHHmmss", Locale.ROOT);
        f.setTimeZone(zone);
        try {
            long start = f.parse(m.group(1) + m.group(2)).getTime();
            return lastModifiedMs >= start ? (lastModifiedMs - start) / 1000 : -1;
        } catch (java.text.ParseException e) { return -1; }
    }
}
