package dev.nxnative.android;

import java.util.List;

/** VALKRYIE: GameReport's rules on the JVM (tests/valkryie runs it): the format round trip, the status labels, the worked-out level, the frame rate's wording */
public final class GameReportJvmTest {
    private static void check(boolean ok, String what) { if (!ok) throw new AssertionError(what); }

    private static GameReport base() {
        return new GameReport().put("format", "1").put("date", "2026-12-20").put("game.title", "A game").put("game.id", "0100C49025D3E000")
                .put("status", "Playable").put("evidence", "verified").put("evidence.source", "game log").put("device.model", "SM-A076B")
                .put("device.gpu", "Mali-G57 MC2").put("device.android", "17 (SDK 37)").put("runtime.app", "0.1").put("driver.name", "System");
    }

    public static void main(String[] a) {
        check(GameReport.STATUSES.size() == 7 && GameReport.STATUS_HELP.length == 7, "seven labels, each explained");
        check(GameReport.STATUSES.containsAll(List.of("Not Tested", "Boots", "In-Game", "Playable", "Graphical Issues", "Crashes", "Not Compatible")), "the README's labels");

        GameReport r = base();
        check(r.problems().isEmpty(), "a whole report keeps the rules: " + r.problems());
        check(GameReport.VERIFIED.equals(r.level()), "checked evidence, nothing experimental: Verified");

        // round trip, order, one line a key
        r.put("notes", "two\nlines");
        GameReport back = GameReport.parse(r.text());
        check(back.problems().isEmpty() && back.text().equals(r.text()), "text and parse agree");
        check(r.text().startsWith(GameReport.FIRST_LINE + "\nformat: 1\ndate: "), "first line, then KEYS' order");
        check("two lines".equals(r.get("notes")), "a value is one line");

        // the level is worked out
        check(GameReport.EXPERIMENTAL.equals(base().put("evidence", "unreviewed").level()), "the tester's word: Experimental");
        check(base().put("evidence", "unreviewed").levelLine().equals("Experimental (not reviewed)"), "with its reason");
        check(base().put("driver.path", "Mali staging buffers").levelLine().equals("Experimental (Mali staging path)"), "a verified run on the staging path");
        check(base().put("driver.custom", "yes").experimentalReasons().contains("custom driver"), "a custom driver");
        GameReport nt = base().put("status", "Not Tested").put("evidence", "none").put("evidence.source", "");
        check(GameReport.UNTESTED.equals(nt.level()) && nt.problems().isEmpty(), "Not Tested: Untested");

        // rules
        check(!base().put("status", "Perfect").problems().isEmpty(), "a label not in the list");
        check(!base().put("evidence.source", "").problems().isEmpty(), "verified needs its source");
        check(!base().put("evidence", "none").problems().isEmpty(), "evidence none only for Not Tested");
        check(!base().put("status", "Not Tested").problems().isEmpty(), "Not Tested with evidence");
        check(!base().put("game.id", "FC27").problems().isEmpty(), "a title ID is 16 hex digits");
        check(!base().put("date", "20/12/2026").problems().isEmpty(), "ISO date");
        check(!base().put("issues", "thermal").problems().isEmpty() && base().put("issues", "KI-1, KI-3").problems().isEmpty(), "issue IDs");
        check(!GameReport.parse("format: 1").problems().isEmpty(), "no first line");
        check(!GameReport.parse(GameReport.FIRST_LINE + "\nspeed: fast\n").problems().isEmpty(), "unknown key");

        // a frame rate: needs its source and duration; measured only when verified
        check(!base().put("perf.fps", "median 20").problems().isEmpty(), "fps alone");
        GameReport p = base().put("perf.fps", "median 20.8").put("perf.source", "[vk] fps: lines").put("perf.duration", "266 s");
        check(p.problems().isEmpty() && p.perfLine().startsWith("Measured: median 20.8"), "verified: measured");
        check(p.put("evidence", "unreviewed").perfLine().startsWith("Not confirmed, the tester's figure: "), "unreviewed: not confirmed");
        check(base().perfLine().isEmpty(), "none: nothing shown");
        check(!nt.put("perf.fps", "60").put("perf.source", "x").put("perf.duration", "1 s").problems().isEmpty(), "Not Tested has no frame rate");
        System.out.println("ok");
    }
}
