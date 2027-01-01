package dev.peanuts.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.File;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * VALKRYIE: the Mali Compatibility Center (Home's GPU button, Settings › Help): one page for what this phone and its GPU drivers report, kept apart from what has
 * been tested. Cards: the phone; the system Vulkan driver read now (Native.vkSystemInfo); the driver the games use and the drawing path its readiness facts give
 * (ReadinessActivity.probe, shared in this process); the devices this app was tested on (CompatReport.TESTED); every device extension. Buttons: the Readiness check,
 * the Graphics self-test, the GPU driver page, Share and Copy report, and Write a game report (README Phase 7: GameReport, format 1, for docs/compatibility/reports/). In the readiness process (the manifest): it loads a host and asks Vulkan, which the launcher's
 * process never does. Only reads: nothing here changes a driver or a setting.
 */
public final class CompatCenterActivity extends Activity {
    private final Handler ui = new Handler(Looper.getMainLooper());
    private LinearLayout list;
    private TextView state;
    private String report = "";
    private boolean running;
    private Data last;   // the facts the cards show, for a game report

    /** Opens the page (Home's header, Settings › Help) */
    public static void open(Activity a) { a.startActivity(new Intent(a, CompatCenterActivity.class)); }

    static final String EXTRA_EXPORT = "export";
    /** Settings › Help › Export diagnostics: this page, which asks to export once its facts are read */
    public static void openExport(Activity a) { a.startActivity(new Intent(a, CompatCenterActivity.class).putExtra(EXTRA_EXPORT, true)); }

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        FrameLayout frame = new FrameLayout(this);
        frame.setBackgroundColor(Ui.col(this, R.color.pn_bg));
        setContentView(frame);
        LinearLayout content = Ui.page(this, frame, 640);
        content.addView(Ui.header(this, Ui.back(this, v -> finish()), "Mali Compatibility Center", null));
        LinearLayout top = Ui.add(content, Ui.card(this), 16);
        top.addView(Ui.body(this, "What this phone and its GPU drivers report. Detected is not the same as tested: a game runs well only where a run says so (Tested, below)."));
        state = Ui.add(top, Ui.small(this, "Reading the GPU…"), 8);
        Button share = Ui.button(this, "Share report", Ui.Kind.TONAL, v -> share());
        Ui.add(top, Ui.pair(this, Ui.button(this, "Read again", Ui.Kind.TONAL, v -> run()), share), 14);
        Ui.add(top, Ui.pair(this, Ui.button(this, "Copy report", Ui.Kind.QUIET, v -> ReadinessActivity.copy(this, report)),
                Ui.button(this, "Export diagnostics", Ui.Kind.QUIET, v -> askExport())), 6);
        list = Ui.add(content, new LinearLayout(this), 0);
        list.setOrientation(LinearLayout.VERTICAL);
        ReadinessActivity.loadHost();
        run();
    }

    private static final class Data {
        CompatReport.SystemInfo sys;
        Map<String, String> picked;
        String pickedName;
        boolean stale;
    }

    /** The Vulkan questions off the UI thread (they load the drivers), then the cards */
    private void run() {
        if (running) return;
        running = true;
        state.setText("Reading the GPU…");
        Context app = getApplicationContext();
        new Thread(() -> {
            Data d = new Data();
            String sys;
            try { sys = Native.vkSystemInfo(); } catch (UnsatisfiedLinkError e) { sys = null; }   // no host loaded in this process (loadHost failed)
            d.sys = CompatReport.parse(sys);
            d.stale = ReadinessActivity.probe(app);
            String f = ReadinessActivity.facts();
            d.picked = Readiness.facts(f == null ? "" : f);
            GpuDriver.Info g = GpuDriver.selected(app);
            d.pickedName = g == null ? "System driver (the default)" : g.label() + " (a custom driver)";
            ui.post(() -> { running = false; show(d); });
        }, "vkcompat").start();
    }

    private void show(Data d) {
        if (isFinishing() || isDestroyed()) return;
        list.removeAllViews();
        CompatReport.SystemInfo s = d.sys;

        LinearLayout phone = card("This phone", "Detected");
        line(phone, "Model", Build.MANUFACTURER + " " + Build.MODEL);
        line(phone, "SoC", Build.SOC_MANUFACTURER + " " + Build.SOC_MODEL);
        line(phone, "Android", Build.VERSION.RELEASE + " (SDK " + Build.VERSION.SDK_INT + "), " + Build.SUPPORTED_ABIS[0]);
        line(phone, "Memory", String.format(Locale.ROOT, "%.1f GiB", ReadinessActivity.ramGib(this)));

        LinearLayout gpu = card("GPU: the system driver", "Detected now");
        if (!s.get("error").isEmpty()) line(gpu, "Not read", s.get("error"));
        else {
            line(gpu, "GPU", s.get("gpu.name") + (CompatReport.isMali(s.get("gpu.vendor")) ? " (Arm Mali)" : ""));
            line(gpu, "IDs", "vendor " + s.get("gpu.vendor") + ", device " + s.get("gpu.device"));
            line(gpu, "Vulkan", s.get("vk.api") + " (loader " + s.get("vk.instance") + ")");
            line(gpu, "Driver", (s.get("driver.name") + " " + s.get("driver.info")).trim());
            line(gpu, "Driver ID", CompatReport.driverLine(s.get("driver.id")));
            line(gpu, "Conformance", s.get("driver.conformance").isEmpty() ? "not reported" : s.get("driver.conformance"));
            line(gpu, "Version", s.get("driver.version"));
        }

        LinearLayout use = card("Driver the games use", d.stale ? "Changed: open this page again" : "Readiness facts");
        line(use, "Picked", d.pickedName);
        if (d.picked.containsKey("gpu.name")) line(use, "Reports", Readiness.gpu(d.picked));
        int path = CompatReport.drawPath(d.picked);
        line(use, "Drawing path", CompatReport.pathText(path));
        if (path == CompatReport.PATH_STAGING || path == CompatReport.PATH_NONE)
            Ui.add(use, Ui.small(this, "The readiness check before each game says the same, with what is missing. Placed memory maps: "
                    + ("1".equals(d.picked.get("memory.placedUsable")) ? "usable" : "not usable") + "; exported memory alias: " + ("1".equals(d.picked.get("memory.fdAlias")) ? "yes" : "no") + "."), 8);
        Ui.add(use, Ui.pair(this, Ui.button(this, "GPU driver…", Ui.Kind.TONAL, v -> startActivity(new Intent(this, dev.peanuts.ui.DriverActivity.class))),
                Ui.button(this, "Readiness check", Ui.Kind.TONAL, v -> startActivity(new Intent(this, ReadinessActivity.class)))), 12);
        Ui.add(use, Ui.button(this, "Graphics self-test", Ui.Kind.QUIET, v -> startActivity(new Intent(this, SelftestActivity.class))), 6, Ui.wrap());

        List<CompatReport.Tested> tested = CompatReport.testedFor(Build.MODEL);
        LinearLayout t = card("Tested with Valkryie Native", tested.isEmpty() ? "Not tested" : "Tested");
        if (tested.isEmpty()) t.addView(Ui.body(this, "This phone has not been tested. What is detected above does not mean a game runs, or runs well."));
        for (CompatReport.Tested x : tested) {
            line(t, "Game", x.game);
            line(t, "Result", x.result);
            line(t, "With", x.gpu + ", " + x.driver);
            line(t, "Source", x.source);
        }
        Ui.add(t, Ui.small(this, "Tested devices so far: " + CompatReport.TESTED.length + ". Every other device and game is untested."), 8);

        LinearLayout ex = card("Device extensions", s.extensions.size() + " on the system driver");
        TextView names = Ui.small(this, "");
        names.setTypeface(Typeface.MONOSPACE);
        names.setTextIsSelectable(true);
        StringBuilder all = new StringBuilder();
        for (String[] e : s.extensions) all.append(all.length() > 0 ? "\n" : "").append(e[0]).append(e[1].isEmpty() ? "" : "  v" + e[1]);
        names.setText(all);
        names.setVisibility(View.GONE);
        Button toggle = Ui.button(this, "Show all", Ui.Kind.QUIET, null);
        toggle.setOnClickListener(v -> {
            boolean open = names.getVisibility() != View.VISIBLE;
            names.setVisibility(open ? View.VISIBLE : View.GONE);
            toggle.setText(open ? "Hide" : "Show all");
        });
        if (!s.extensions.isEmpty()) { Ui.add(ex, toggle, 0, Ui.wrap()); Ui.add(ex, names, 8); }

        LinearLayout gr = card("Game reports", "Format 1");
        gr.addView(Ui.body(this, "Write down how one game ran here: its status, this phone, its driver and its settings, in the report format the project keeps "
                + "(docs/compatibility/REPORT_FORMAT.md). Your report is marked \"not reviewed\" until its log is checked, and a frame rate you type stays \"not confirmed\"."));
        Ui.add(gr, Ui.pair(this, Ui.button(this, "Write a game report…", Ui.Kind.TONAL, v -> pickGame()),
                Ui.button(this, "Check a pasted report", Ui.Kind.QUIET, v -> checkPasted())), 12);
        last = d;
        if (getIntent().getBooleanExtra(EXTRA_EXPORT, false)) { getIntent().removeExtra(EXTRA_EXPORT); ui.post(this::askExport); }

        report = CompatReport.report(ReadinessActivity.header(this, null), s, d.pickedName, d.picked, d.stale, Build.MODEL);
        state.setText(s.get("error").isEmpty() ? "Read just now. Share report sends all of it, every extension included." : "The system driver did not answer: " + s.get("error"));
    }

    /** A titled card under its section label, with a small tag (Detected, Tested) */
    private LinearLayout card(String title, String tag) {
        Ui.add(list, Ui.section(this, title), Ui.SECTION_GAP);
        LinearLayout c = Ui.add(list, Ui.card(this), 8);
        Ui.add(c, Ui.small(this, tag), 0, Ui.wrap());
        return c;
    }

    /** One fact: its label, and the value beside it */
    private void line(LinearLayout card, String label, String value) {
        LinearLayout r = Ui.row(this);
        r.setGravity(android.view.Gravity.TOP);
        TextView l = Ui.small(this, label);
        r.addView(l, new LinearLayout.LayoutParams(Ui.dp(this, 110), LinearLayout.LayoutParams.WRAP_CONTENT));
        TextView v = Ui.body(this, value == null || value.isEmpty() ? "—" : value);
        v.setTextIsSelectable(true);
        r.addView(v, Ui.weight());
        Ui.add(card, r, 8);
    }

    // ---- Export diagnostics (README Phase 8) ----

    private void askExport() {
        if (last == null) { android.widget.Toast.makeText(this, "Still reading the GPU: try again in a moment", android.widget.Toast.LENGTH_SHORT).show(); return; }
        List<File> runs = DiagnosticsBundle.runs(LogProvider.dir(this), DiagnosticsBundle.MAX_RUNS);
        String msg = "One .zip for a bug report: this page's report (the phone, its GPU drivers, the drawing path, the readiness facts) and the newest "
                + runs.size() + " run log" + (runs.size() == 1 ? "" : "s") + ", each with its digest and power trace.\n\nNo keys, games or saves go in. "
                + "Folder paths are hidden unless you keep them (they can name your own folders).";
        new dev.peanuts.ui.Sheet(this).setTitle("Export diagnostics").setMessage(msg)
                .setPositiveButton("Export", (x, w) -> export(true)).setNeutralButton("Keep paths", (x, w) -> export(false)).setNegativeButton("Cancel", null).show();
    }

    private void export(boolean hidePaths) {
        String readme = ReadinessActivity.header(this, null);
        String rep = report, facts = ReadinessActivity.facts();
        File dir = LogProvider.dir(this);
        new Thread(() -> {
            String stamp = new java.text.SimpleDateFormat("yyyyMMdd-HHmmss", Locale.ROOT).format(new java.util.Date());
            File zip = new File(dir, DiagnosticsBundle.name(stamp));
            File[] old = dir.listFiles((d, n) -> DiagnosticsBundle.NAME.matcher(n).matches());
            if (old != null) for (File o : old) if (!o.delete()) o.deleteOnExit();   // one bundle at a time: the newest
            List<File> files = new java.util.ArrayList<>();
            for (File r : DiagnosticsBundle.runs(dir, DiagnosticsBundle.MAX_RUNS)) { files.add(r); files.addAll(DiagnosticsBundle.companions(r)); }
            Map<String, String> texts = new java.util.LinkedHashMap<>();
            texts.put("device-and-gpu.txt", rep);
            if (facts != null) texts.put("readiness-facts.txt", facts);
            String err = null;
            try (java.io.FileOutputStream out = new java.io.FileOutputStream(zip)) {
                DiagnosticsBundle.write(out, "Valkryie Native diagnostics, " + stamp + "\n" + readme, texts, files, hidePaths);
            } catch (java.io.IOException e) { err = e.getMessage(); zip.delete(); }
            String fe = err;
            ui.post(() -> {
                if (isFinishing()) return;
                if (fe != null) { Ui.explain(this, "Not exported", "The zip could not be written: " + fe, null).setPositiveButton("OK", null).show(); return; }
                android.net.Uri uri = LogProvider.uri(zip);
                Intent send = new Intent(Intent.ACTION_SEND).setType("application/zip").putExtra(Intent.EXTRA_STREAM, uri).putExtra(Intent.EXTRA_SUBJECT, zip.getName());
                send.setClipData(android.content.ClipData.newRawUri(zip.getName(), uri));
                send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                startActivity(Intent.createChooser(send, "Share " + zip.getName() + " (" + (zip.length() / 1024) + " KB)"));
            });
        }, "diagnostics").start();
    }

    // ---- Game report (README Phase 7) ----

    private void pickGame() {
        if (last == null) return;
        List<Game> games = Game.load(this);
        if (games.isEmpty()) { Ui.explain(this, "No games yet", "Add a game on Home first, then write its report here.", null).setPositiveButton("OK", null).show(); return; }
        String[] names = new String[games.size()];
        for (int i = 0; i < names.length; i++) names[i] = games.get(i).name;
        new dev.peanuts.ui.Sheet(this).setTitle("Which game?").setItems(names, (x, w) -> pickStatus(games.get(w))).setNegativeButton("Cancel", null).show();
    }

    private void pickStatus(Game g) {
        String[] items = new String[GameReport.STATUSES.size()];
        for (int i = 0; i < items.length; i++) items[i] = GameReport.STATUSES.get(i) + ": " + GameReport.STATUS_HELP[i];
        new dev.peanuts.ui.Sheet(this).setTitle(g.name + ": how did it run?").setItems(items, (x, w) -> details(g, GameReport.STATUSES.get(w)))
                .setNegativeButton("Cancel", null).show();
    }

    /** The tester's own words: notes, and a frame rate they saw with how long (optional; never shown as confirmed) */
    private void details(Game g, String status) {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(Ui.small(this, "Status: " + status + ". Everything below is optional."));
        EditText notes = field(col, "What you saw (glitches, crashes, where)");
        EditText fps = field(col, "Frame rate you saw, for example \"about 20\"");
        EditText time = field(col, "For how long, for example \"10 min\"");
        Ui.sheet(this, "Report for " + g.name, col).setPositiveButton("Make report", (x, w) -> {
            String n = notes.getText().toString(), fp = fps.getText().toString(), tm = time.getText().toString();
            new Thread(() -> {   // the log is read off the UI thread
                File log = LogProvider.newest(this, g.titleId.toUpperCase(Locale.ROOT));
                String text = log == null ? null : ExitWatch.tail(log, (int) LogDigest.TAIL_BYTES);
                GameReport r = build(g, status, n, fp, tm, log, text);
                String excerpt = log == null ? null : LogExcerpt.excerpt(log.getName(), text);
                ui.post(() -> { if (!isFinishing()) made(r, log, excerpt); });
            }, "gamereport").start();
        }).setNegativeButton("Cancel", null).show();
    }

    private EditText field(LinearLayout col, String hint) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setSingleLine(true);
        Ui.add(col, e, 10);
        return e;
    }

    /** The report from what this page read: the phone, the system driver, the driver the games use and its path, the game's settings, the tester's words */
    private GameReport build(Game g, String status, String notes, String fps, String time, File log, String logText) {
        CompatReport.SystemInfo s = last.sys;
        boolean custom = GpuDriver.selected(getApplicationContext()) != null;
        boolean tested = !"Not Tested".equals(status);
        int cap = Prefs.of(this).getInt(Prefs.gameKey("fps_cap", g.titleId), Integer.MIN_VALUE);
        GameReport r = new GameReport().put("format", GameReport.FORMAT).put("date", java.time.LocalDate.now().toString())
                .put("game.title", g.name).put("game.id", g.titleId.toUpperCase(Locale.ROOT)).put("status", status).put("evidence", tested ? "unreviewed" : "none")
                .put("device.model", Build.MODEL).put("device.name", Build.MANUFACTURER + " " + Build.MODEL).put("device.soc", Build.SOC_MANUFACTURER + " " + Build.SOC_MODEL)
                .put("device.gpu", s.get("gpu.name").isEmpty() ? "not read" : s.get("gpu.name"))
                .put("device.android", Build.VERSION.RELEASE + " (SDK " + Build.VERSION.SDK_INT + ")")
                .put("runtime.app", "Valkryie Native " + BuildConfig.VERSION_NAME + " (" + BuildConfig.NX_COMMIT + ")").put("runtime.host", "MaliPeanutGPT base (ADR 0003)")
                .put("driver.name", last.pickedName).put("driver.version", custom ? "" : (s.get("driver.name") + " " + s.get("driver.info")).trim())
                .put("driver.id", last.picked.getOrDefault("driver.id", "")).put("driver.custom", custom ? "yes" : "no")
                .put("driver.path", CompatReport.drawPath(last.picked) == CompatReport.PATH_UNKNOWN ? "" : CompatReport.pathText(CompatReport.drawPath(last.picked)))
                .put("config.console_mode", ScreenMode.SHORT[ScreenMode.mode(this, g.titleId)])
                .put("config.frame_cap", cap == Integer.MIN_VALUE ? "the game's default" : Prefs.paceLabel(cap))
                .put("notes", notes);
        LogExcerpt.Fps measured = tested && logText != null ? LogExcerpt.fps(logText) : null;
        if (log != null) r.put("evidence.log", log.getName());
        if (measured != null) {   // from the game's newest log: still the tester's, not confirmed, until the log is checked (GameReport.perfLine)
            long sec = LogExcerpt.seconds(log.getName(), log.lastModified(), java.util.TimeZone.getDefault());
            r.put("perf.fps", measured.toString()).put("perf.source", "the game log's [vk] fps: lines (" + log.getName() + ")")
                    .put("perf.duration", sec > 0 ? sec + " s" : "the whole log");
            if (!fps.trim().isEmpty()) r.put("notes", (notes.trim().isEmpty() ? "" : notes.trim() + " ") + "The tester saw about " + fps.trim() + " fps"
                    + (time.trim().isEmpty() ? "." : " for " + time.trim() + "."));
        } else if (tested && !fps.trim().isEmpty()) r.put("perf.fps", fps).put("perf.source", "the tester's own observation").put("perf.duration", time);
        return r;
    }

    /** The report, its level and frame-rate line, and Share or Copy; a report that breaks a rule says why and is not offered */
    private void made(GameReport r, File log, String excerpt) {
        List<String> p = r.problems();
        if (!p.isEmpty()) {
            Ui.explain(this, "This report is not complete", String.join("\n", p), null).setPositiveButton("OK", null).show();
            return;
        }
        String text = r.text();
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(Ui.body(this, "Level: " + r.levelLine()));
        if (!r.perfLine().isEmpty()) Ui.add(col, Ui.small(this, r.perfLine()), 6);
        TextView t = Ui.small(this, text);
        t.setTypeface(Typeface.MONOSPACE);
        t.setTextIsSelectable(true);
        Ui.add(col, t, 10);
        Ui.add(col, Ui.small(this, log == null ? "No log of this game yet: the report goes alone." : "Log: " + log.getName() + ". Copy report + log adds a short excerpt "
                + "with folder paths hidden; Share full log sends the whole file (paths not hidden)."), 10);
        Button shareReport = Ui.button(this, "Share report", Ui.Kind.TONAL, v -> {
            Intent send = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_SUBJECT, GameReport.FIRST_LINE + ": " + r.get("game.title"))
                    .putExtra(Intent.EXTRA_TEXT, excerpt == null ? text : text + "\n" + excerpt);
            startActivity(Intent.createChooser(send, "Share the game report"));
        });
        Ui.add(col, log == null ? shareReport : Ui.pair(this, shareReport, Ui.button(this, "Share full log", Ui.Kind.QUIET, v -> shareLog(log))), 10);
        AlertDialog.Builder b = Ui.sheet(this, "Game report", col).setNegativeButton("Close", null);
        if (excerpt != null) b.setPositiveButton("Copy report + log", (x, w) -> copy("Game report and log", text + "\n" + excerpt))
                .setNeutralButton("Copy report", (x, w) -> copy("Game report", text));
        else b.setPositiveButton("Copy report", (x, w) -> copy("Game report", text));
        b.show();
    }

    private void copy(String what, String text) {
        android.content.ClipboardManager cm = getSystemService(android.content.ClipboardManager.class);
        if (cm != null) cm.setPrimaryClip(android.content.ClipData.newPlainText(what, text));
        android.widget.Toast.makeText(this, what + " copied", android.widget.Toast.LENGTH_SHORT).show();
    }

    /** The whole log file, as Home's Share log sends it (LogProvider: read-only) */
    private void shareLog(File log) {
        android.net.Uri uri = LogProvider.uri(log);
        Intent send = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_STREAM, uri).putExtra(Intent.EXTRA_SUBJECT, "Valkryie Native log " + log.getName());
        send.setClipData(android.content.ClipData.newRawUri(log.getName(), uri));
        send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivity(Intent.createChooser(send, "Share " + log.getName()));
    }

    /** A report from the clipboard (its log excerpt, if any, left out): its level and frame-rate line, or what breaks the format's rules */
    private void checkPasted() {
        android.content.ClipboardManager cm = getSystemService(android.content.ClipboardManager.class);
        android.content.ClipData clip = cm == null ? null : cm.getPrimaryClip();
        CharSequence cs = clip == null || clip.getItemCount() == 0 ? null : clip.getItemAt(0).coerceToText(this);
        String text = cs == null ? "" : cs.toString();
        int cut = text.indexOf("\n--- log excerpt:");
        GameReport r = GameReport.parse(cut >= 0 ? text.substring(0, cut) : text);
        List<String> p = text.trim().isEmpty() ? java.util.Collections.singletonList("the clipboard is empty: copy a report first") : r.problems();
        String msg = p.isEmpty() ? r.get("game.title") + ": " + r.get("status") + " on " + r.get("device.model") + "\nLevel: " + r.levelLine()
                + (r.perfLine().isEmpty() ? "" : "\n" + r.perfLine()) + (cut >= 0 ? "\nA log excerpt follows it." : "")
                : "This is not a whole report in format 1:\n• " + String.join("\n• ", p);
        Ui.explain(this, p.isEmpty() ? "The pasted report keeps the rules" : "The pasted report has problems", msg, null).setPositiveButton("OK", null).show();
    }

    private void share() {
        Intent send = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_SUBJECT, "Valkryie Native compatibility report").putExtra(Intent.EXTRA_TEXT, report);
        startActivity(Intent.createChooser(send, "Share the compatibility report"));
    }
}
