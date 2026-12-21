package dev.nxnative.android;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * VALKRYIE (README Phase 7): one game's compatibility report in the repository's report format 1 (docs/compatibility/REPORT_FORMAT.md): "key: value" lines under a
 * first line that names the format. The same rules as scripts/compat_db.py, which checks the reports kept in docs/compatibility/reports/:
 * - the status is one of the seven labels ({@link #STATUSES});
 * - the level is worked out, never typed: Untested for Not Tested; Verified only for a run whose evidence was checked ("evidence: verified") on no experimental part;
 *   otherwise Experimental, with the reasons ({@link #experimentalReasons});
 * - a frame rate needs its source and how long it was measured, and reads as measured only in a verified report: otherwise it is the tester's figure, not
 *   confirmed ({@link #perfLine}).
 * Plain Java (GameReportJvmTest).
 */
final class GameReport {
    static final String FIRST_LINE = "Valkryie Native compatibility report";
    static final String FORMAT = "1";

    /** The seven status labels, best last but one: Not Compatible means it cannot run on this runtime at all */
    static final List<String> STATUSES = Collections.unmodifiableList(Arrays.asList(
            "Not Tested", "Boots", "In-Game", "Playable", "Graphical Issues", "Crashes", "Not Compatible"));
    static final String[] STATUS_HELP = {
            "No run yet",
            "Starts (logo, title screen), does not reach play",
            "Reaches play, but with problems that stop a normal game",
            "Can be played through as normal",
            "Plays, with wrong or missing graphics",
            "Crashes or closes during play",
            "Cannot run on this runtime"};

    /** How far the evidence was checked: verified (a maintainer read the log or the run's record), unreviewed (the tester's word), none (Not Tested) */
    static final List<String> EVIDENCE = Collections.unmodifiableList(Arrays.asList("verified", "unreviewed", "none"));

    static final String VERIFIED = "Verified", EXPERIMENTAL = "Experimental", UNTESTED = "Untested";

    /** Every key in the order a report is written; those in {@link #REQUIRED} must be there */
    static final List<String> KEYS = Collections.unmodifiableList(Arrays.asList(
            "format", "date", "game.title", "game.id", "game.version", "status", "evidence", "evidence.source", "evidence.log",
            "device.model", "device.name", "device.soc", "device.gpu", "device.android",
            "runtime.app", "runtime.host", "driver.name", "driver.version", "driver.id", "driver.custom", "driver.path",
            "config.console_mode", "config.frame_cap", "config.other",
            "perf.fps", "perf.source", "perf.duration", "issues", "notes"));
    static final List<String> REQUIRED = Collections.unmodifiableList(Arrays.asList(
            "format", "date", "game.title", "game.id", "status", "evidence", "device.model", "device.gpu", "device.android", "runtime.app", "driver.name"));

    final Map<String, String> f = new LinkedHashMap<>();

    String get(String k) { String v = f.get(k); return v == null ? "" : v; }

    /** Sets a key (a value's line breaks become spaces: one line a key); an empty value removes it */
    GameReport put(String k, String v) {
        if (!KEYS.contains(k)) throw new IllegalArgumentException("unknown key " + k);
        String s = v == null ? "" : v.replace('\r', ' ').replace('\n', ' ').trim();
        if (s.isEmpty()) f.remove(k); else f.put(k, s);
        return this;
    }

    /** The report's text: the first line, then each key present, in KEYS' order */
    String text() {
        StringBuilder b = new StringBuilder(FIRST_LINE).append('\n');
        for (String k : KEYS) if (f.containsKey(k)) b.append(k).append(": ").append(f.get(k)).append('\n');
        return b.toString();
    }

    /** A report from its text; problems() says what is wrong with it (an unknown key, a line without a key, a missing first line) */
    static GameReport parse(String text) {
        GameReport r = new GameReport();
        r.parseProblems.clear();
        String[] lines = (text == null ? "" : text).split("\n");
        int i = 0;
        while (i < lines.length && lines[i].trim().isEmpty()) i++;
        if (i >= lines.length || !lines[i].trim().equals(FIRST_LINE)) r.parseProblems.add("the first line is not \"" + FIRST_LINE + "\"");
        else i++;
        for (; i < lines.length; i++) {
            String l = lines[i].trim();
            if (l.isEmpty() || l.startsWith("#")) continue;
            int c = l.indexOf(": ");
            String k = c > 0 ? l.substring(0, c).trim() : l.endsWith(":") ? l.substring(0, l.length() - 1) : null;
            if (k == null) { r.parseProblems.add("line " + (i + 1) + " has no \"key: value\""); continue; }
            if (!KEYS.contains(k)) { r.parseProblems.add("unknown key " + k); continue; }
            if (r.f.containsKey(k)) r.parseProblems.add("key " + k + " twice");
            r.f.put(k, c > 0 ? l.substring(c + 2).trim() : "");
        }
        return r;
    }

    private final List<String> parseProblems = new ArrayList<>();

    /** What is wrong with this report; empty when it keeps every rule */
    List<String> problems() {
        List<String> p = new ArrayList<>(parseProblems);
        for (String k : REQUIRED) if (get(k).isEmpty()) p.add("missing " + k);
        if (!get("format").isEmpty() && !FORMAT.equals(get("format"))) p.add("format " + get("format") + " is not " + FORMAT);
        if (!get("date").isEmpty() && !get("date").matches("\\d{4}-\\d{2}-\\d{2}")) p.add("date is not YYYY-MM-DD");
        if (!get("game.id").isEmpty() && !get("game.id").matches("[0-9A-Fa-f]{16}")) p.add("game.id is not a 16-digit title ID");
        String st = get("status"), ev = get("evidence");
        if (!st.isEmpty() && !STATUSES.contains(st)) p.add("status \"" + st + "\" is not one of " + STATUSES);
        if (!ev.isEmpty() && !EVIDENCE.contains(ev)) p.add("evidence \"" + ev + "\" is not one of " + EVIDENCE);
        boolean notTested = "Not Tested".equals(st);
        if (notTested && !ev.isEmpty() && !"none".equals(ev)) p.add("a Not Tested report has evidence: none");
        if (!notTested && "none".equals(ev)) p.add("evidence: none is only for Not Tested");
        if ("verified".equals(ev) && get("evidence.source").isEmpty()) p.add("a verified report names its evidence.source");
        boolean fps = !get("perf.fps").isEmpty();
        if (fps && notTested) p.add("a Not Tested report has no frame rate");
        if (fps && get("perf.source").isEmpty()) p.add("perf.fps without perf.source");
        if (fps && get("perf.duration").isEmpty()) p.add("perf.fps without perf.duration");
        if (!fps && (!get("perf.source").isEmpty() || !get("perf.duration").isEmpty())) p.add("perf.source or perf.duration without perf.fps");
        if (!get("issues").isEmpty()) for (String id : issues()) if (!id.matches("KI-\\d+")) p.add("issue \"" + id + "\" is not KI-<number>");
        return p;
    }

    List<String> issues() {
        List<String> out = new ArrayList<>();
        for (String s : get("issues").split(",")) if (!s.trim().isEmpty()) out.add(s.trim());
        return out;
    }

    /** Why a report that is not Untested is Experimental: not reviewed, a custom driver, the Mali staging path. Empty: nothing experimental */
    List<String> experimentalReasons() {
        List<String> out = new ArrayList<>();
        if (!"verified".equals(get("evidence"))) out.add("not reviewed");
        if ("yes".equalsIgnoreCase(get("driver.custom"))) out.add("custom driver");
        if (get("driver.path").toLowerCase(Locale.ROOT).contains("staging")) out.add("Mali staging path");
        return out;
    }

    /** Verified, Experimental or Untested: worked out from the status, the evidence and the parts, never typed */
    String level() {
        if ("Not Tested".equals(get("status")) || get("status").isEmpty()) return UNTESTED;
        return experimentalReasons().isEmpty() ? VERIFIED : EXPERIMENTAL;
    }

    /** The level with its reasons: "Experimental (not reviewed, Mali staging path)" */
    String levelLine() {
        String l = level();
        return EXPERIMENTAL.equals(l) ? l + " (" + String.join(", ", experimentalReasons()) + ")" : l;
    }

    /** The frame rate as it may be shown: measured only in a report whose evidence was checked; otherwise the tester's figure, not confirmed. "" without one */
    String perfLine() {
        if (get("perf.fps").isEmpty()) return "";
        String m = get("perf.fps") + " (" + get("perf.source") + ", " + get("perf.duration") + ")";
        return "verified".equals(get("evidence")) ? "Measured: " + m : "Not confirmed, the tester's figure: " + m;
    }
}
