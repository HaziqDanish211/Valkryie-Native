package dev.nxnative.android;

import java.util.TimeZone;

/** VALKRYIE: LogExcerpt on the JVM (tests/valkryie runs it): the frame rate from "[vk] fps:" lines, the paths hidden, what the excerpt keeps, the run's length */
public final class LogExcerptJvmTest {
    private static void check(boolean ok, String what) { if (!ok) throw new AssertionError(what); }

    public static void main(String[] a) {
        String fps = "[dm] [vk] fps: 10.0 game frames a second (100.0 ms), 10.0 presented\n[dm] [vk] fps: 20.0 game frames a second (50.0 ms), 20.0 presented\n"
                + "[dm] [vk] fps: 30.0 game frames a second (33.3 ms), 30.0 presented\n";
        LogExcerpt.Fps f = LogExcerpt.fps(fps);
        check(f != null && f.samples == 3 && Math.abs(f.median - 20) < 1e-9 && Math.abs(f.p10 - 12) < 1e-9, "median and p10: " + f);
        check("median 20.0, p10 12.0 (3 samples)".equals(f.toString()), "its line");
        check(LogExcerpt.fps("[dm] [vk] fps: 10.0 game frames a second\n") == null, "too few samples");

        // paths hidden
        check(LogExcerpt.redact("DM_ROMFS=/storage/emulated/0/Roms/nsp/games/EA SPORTS FC 27/x.nup:update").equals("DM_ROMFS=<storage>/…:update"), "a folder name with spaces");
        check(LogExcerpt.redact("load /storage/emulated/0/My Games/a.nup done").equals("load <storage>/… done"), "spaces, then a word after");
        check(LogExcerpt.redact("open /storage/emulated/0/Roms/a.nup failed").equals("open <storage>/… failed"), "a path in a line");
        check(LogExcerpt.redact("at /data/user/0/dev.x/files/a.bin").equals("at <app data>/…"), "app data");
        check(LogExcerpt.redact("/sdcard").equals("<storage>"), "a bare root");
        check(LogExcerpt.redact("[vk] GPU 48.9 ms").equals("[vk] GPU 48.9 ms"), "a line without a path stays");

        // the excerpt
        StringBuilder log = new StringBuilder("[nxlaunch] build Valkryie-Native-0.1.0-dev · signer x\n[nxlaunch] env DM_ROMFS=/storage/emulated/0/Roms/Secret Game/a.nup\n"
                + "[nxlaunch] env DM_BUILD_COMMIT=8aab87d8407d\n").append(fps);
        for (int i = 0; i < 5; i++) log.append("[dm] [longframe] frame ").append(i).append(" whole frame 300 ms\n");
        log.append("[dm] vkQueueSubmit failed: VK_ERROR_DEVICE_LOST\n");
        for (int i = 0; i < 50; i++) log.append("[dm] line ").append(i).append('\n');
        log.append("[nxlaunch] stopped by the user\n");
        String e = LogExcerpt.excerpt("0100C49025D3E000-20261221-142249.log", log.toString());
        check(e.startsWith("--- log excerpt: 0100C49025D3E000-20261221-142249.log ("), "heading");
        check(e.contains("[nxlaunch] build Valkryie-Native-0.1.0-dev") && e.contains("DM_BUILD_COMMIT=8aab87d8407d"), "build lines");
        check(!e.contains("Secret Game") && !e.contains("/storage/"), "no folder names");
        check(!LogExcerpt.excerpt("x.log", "[nvn] pipelines: 678 graphics (0 failed)\n").contains("(0 failed)\n\n-- last"), "a zero count is no problem");
        check(LogExcerpt.show(new String(new char[400]).replace('\0', 'x')).length() == LogExcerpt.LINE_CHARS + 2, "a long line is cut");
        check(e.contains("long frames ([longframe] lines): 5"), "long frames counted, not listed");
        check(e.contains("vkQueueSubmit failed: VK_ERROR_DEVICE_LOST") && e.contains("frame rate: median 20.0"), "problems and the frame rate");
        check(e.contains("[dm] line 49\n[nxlaunch] stopped by the user\n") && !e.contains("[dm] line 5\n"), "the last lines only");
        StringBuilder big = new StringBuilder();
        for (int i = 0; i < 2000; i++) big.append("[dm] error number ").append(i).append(" with a long text to fill the excerpt beyond its limit\n");
        String cut = LogExcerpt.excerpt("x.log", big.toString());
        check(cut.length() < LogExcerpt.MAX_CHARS + 200 && cut.contains("more\n"), "capped");

        // the run's length from the name
        TimeZone utc = TimeZone.getTimeZone("UTC");
        check(LogExcerpt.seconds("0100C49025D3E000-20261221-142249.log", 1797862969000L + 266_000L, utc) == 266, "266 s: " + LogExcerpt.seconds("0100C49025D3E000-20261221-142249.log", 1797862969000L + 266_000L, utc));
        check(LogExcerpt.seconds("selftest.log", 0, utc) == -1, "no time in the name");
        System.out.println("ok");
    }
}
