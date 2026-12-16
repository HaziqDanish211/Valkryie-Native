package dev.nxnative.android;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * VALKRYIE: Home, laid out as the user's second mockup: the welcome header with Search and Add Game; the game played last (cover, chips, Play, its page), its
 * Game Info and Quick Actions; Performance (the last session's frame rate, from the game's log), Graphics Settings and Project Updates; the status strip.
 * Every value is the app's own: play time (PlayTime), version and publisher (the game's control data, GameMeta), size, the last session's "[vk] fps:" lines,
 * the game's Mali backend, resolution and frame cap (Prefs), the phone's facts (ValkryieStatus), the project's real milestones (UPDATES)
 */
final class ValkryieHome {
    private ValkryieHome() {}

    static final String REPO = "https://github.com/HaziqDanish211/Valkryie-Native";

    /** Project Updates: the project's own milestones, newest first (title, line, date); View All opens the repository's history */
    static final String[][] UPDATES = {
            {"New Home and Library", "The redesigned main screens.", "Dec 16, 2026"},
            {"MaliPeanutGPT base", "Mali graphics from MaliPeanutGPT.", "Dec 16, 2026"},
    };

    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    static void build(MainActivity a, LinearLayout content, List<Game> games) {
        boolean wide = a.getResources().getConfiguration().screenWidthDp >= 600;
        content.addView(header(a, wide));
        Game g = featured(games);
        ValkryieStatus st = ValkryieDashboard.read(a);

        if (g == null) {
            Ui.add(content, empty(a), 12);
            Ui.add(content, performanceCard(a, null, st), 12);
            Ui.add(content, statusStrip(a, st), 12);
            return;
        }
        Meta m = new Meta();
        View feat = featuredCard(a, g, m), info = infoCard(a, g, m), quick = actionsCard(a, g);
        View perf = performanceCard(a, g, st), gfx = graphicsCard(a, g), upd = updatesCard(a);
        if (wide) {
            LinearLayout r1 = band(a);
            r1.addView(feat, cell(a, 2.05f, false));
            r1.addView(info, cell(a, 0.98f, true));
            r1.addView(quick, cell(a, 1.05f, true));
            Ui.add(content, r1, 12);
            LinearLayout r2 = band(a);
            r2.addView(perf, cell(a, 1.45f, false));
            r2.addView(gfx, cell(a, 1f, true));
            r2.addView(upd, cell(a, 1.33f, true));
            Ui.add(content, r2, 12);
        } else {
            for (View v : new View[]{feat, info, quick, perf, gfx, upd}) Ui.add(content, v, 10);
        }
        Ui.add(content, statusStrip(a, st), 12);
        m.load(a, g);
    }

    /** The game on Home: the one played last, else the first in the list; null with none */
    static Game featured(List<Game> games) {
        Game best = null;
        for (Game g : games) if (best == null || g.used > best.used) best = g;
        return best;
    }

    /** The parts read off the main thread (version, publisher, size), put into their views when they come */
    static final class Meta {
        final List<TextView> version = new ArrayList<>(), publisher = new ArrayList<>(), size = new ArrayList<>();
        void load(Context c, Game g) {
            File dump = new File(g.gameDir);
            GameMeta.load(dump, m -> {
                if (m.version != null) for (TextView t : version) t.setText(t.getTag() != null ? "v" + m.version : m.version);
                if (m.publisher != null) for (TextView t : publisher) { t.setText(m.publisher); t.setVisibility(View.VISIBLE); }
            });
            new Thread(() -> {
                long b = StorageScan.size(dump);
                String s = b <= 0 ? "Unknown" : b >= (1L << 30) ? String.format(Locale.ROOT, "%.1f GB", b / (double) (1L << 30)) : String.format(Locale.ROOT, "%d MB", b >> 20);
                MAIN.post(() -> { for (TextView t : size) t.setText(s); });
            }, "valkryie-size").start();
        }
    }

    // ---- The header ----

    private static View header(MainActivity a, boolean wide) {
        LinearLayout h = Ui.row(a);
        h.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout words = new LinearLayout(a);
        words.setOrientation(LinearLayout.VERTICAL);
        words.addView(Ui.text(a, "Welcome to", 17, R.color.bn_text_2, 500));
        android.text.SpannableStringBuilder name = new android.text.SpannableStringBuilder("Valkryie Native");
        name.setSpan(new android.text.style.ForegroundColorSpan(0xFF2F7BFF), 9, 15, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        TextView t = Ui.text(a, name, 34, R.color.bn_text, 800);
        t.setTypeface(android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, 800, true));
        t.setIncludeFontPadding(false);
        t.setAccessibilityHeading(true);
        words.addView(t);
        words.addView(Ui.text(a, "Powering Mali. Natively.", 15, R.color.bn_text_2, 500));
        h.addView(words, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.15f));

        if (wide) {
            View search = searchBox(a, "Search games...", v -> a.openLibrary(true));
            LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(0, Ui.dp(a, 46), 1f);
            sp.setMarginStart(Ui.dp(a, 12));
            h.addView(search, sp);
        }
        TextView add = pillButton(a, "controller", "Add Game", v -> a.addGameFromHome());
        LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(a, 46));
        ap.setMarginStart(Ui.dp(a, 12));
        h.addView(add, ap);
        return h;
    }

    /** The mockups' search field: a dark rounded box, its glass and its hint; a tap opens what searches */
    static View searchBox(Context c, String hint, View.OnClickListener l) {
        LinearLayout s = Ui.row(c);
        s.setGravity(Gravity.CENTER_VERTICAL);
        s.setPadding(Ui.dp(c, 16), 0, Ui.dp(c, 16), 0);
        focusBg(c, s, 0xB3061537, Ui.dp(c, 23), 0xFF22427F);
        s.addView(icon(c, "search", 0xFFC7D3EE, 22));
        TextView q = Ui.text(c, hint, 15, R.color.bn_text_2, 500);
        q.setPadding(Ui.dp(c, 12), 0, 0, 0);
        q.setSingleLine(true);
        s.addView(q);
        tappable(s, hint, l);
        return s;
    }

    // ---- Row one: the game, its info, quick actions ----

    private static View featuredCard(MainActivity a, Game g, Meta m) {
        LinearLayout card = panel(a);
        LinearLayout row = Ui.row(a);
        row.setBaselineAligned(false);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(cover(a, g, 112), new LinearLayout.LayoutParams(Ui.dp(a, 112), Ui.dp(a, 112)));

        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(Ui.dp(a, 14), 0, 0, 0);
        col.addView(chip(a, "controller", "Game", 0xFF5AA0FF), Ui.wrap());
        TextView name = Ui.text(a, g.name, 20, R.color.bn_text, 800);
        name.setMaxLines(1);
        name.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams np = Ui.wrap();
        np.topMargin = Ui.dp(a, 5);
        col.addView(name, np);
        TextView pub = Ui.text(a, "", 12, R.color.bn_text_2, 500);
        pub.setVisibility(View.GONE);
        m.publisher.add(pub);
        col.addView(pub);

        LinearLayout chips = Ui.row(a);
        TextView size = chip(a, "folder", "…", 0xFF9DB4D6);
        m.size.add(size);
        chips.addView(size);
        chips.addView(chip(a, "phone", "Android", 0xFF3DDC84), chipLp(a));
        chips.addView(chip(a, "layers", "Vulkan", 0xFF5AA0FF), chipLp(a));
        LinearLayout.LayoutParams cp = Ui.wrap();
        cp.topMargin = Ui.dp(a, 6);
        col.addView(chips, cp);

        CharSequence played = dev.peanuts.launch.PlayTime.line(a, g.titleId);
        TextView line = Ui.text(a, played == null ? "Not played yet. Play starts it with your settings." : "Played " + played + ".", 12, R.color.bn_text_2, 400);
        line.setMaxLines(2);
        LinearLayout.LayoutParams lp = Ui.wrap();
        lp.topMargin = Ui.dp(a, 6);
        col.addView(line, lp);

        LinearLayout buttons = Ui.row(a);
        buttons.setGravity(Gravity.CENTER_VERTICAL);
        buttons.addView(pillButton(a, "play", "Play", v -> a.playFromHome(g)), new LinearLayout.LayoutParams(Ui.dp(a, 150), Ui.dp(a, 40)));
        TextView more = Ui.text(a, "•••", 14, R.color.bn_text, 800);
        more.setGravity(Gravity.CENTER);
        focusBg(a, more, 0xFF13306B, Ui.dp(a, 20), 0xFF22427F);
        tappable(more, "The game's page", v -> a.gameSettings(g));
        LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(Ui.dp(a, 52), Ui.dp(a, 40));
        mp.setMarginStart(Ui.dp(a, 12));
        buttons.addView(more, mp);
        LinearLayout.LayoutParams bp = Ui.wrap();
        bp.topMargin = Ui.dp(a, 8);
        col.addView(buttons, bp);
        row.addView(col, Ui.weight());
        card.addView(row);
        return card;
    }

    private static View empty(MainActivity a) {
        LinearLayout card = panel(a);
        card.addView(Ui.text(a, "No games yet", 20, R.color.bn_text, 800));
        card.addView(Ui.text(a, "Add the folder with your own game dumps. Valkryie Native ships no games or keys.", 13, R.color.bn_text_2, 400));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(a, 42));
        p.topMargin = Ui.dp(a, 12);
        card.addView(pillButton(a, "controller", "Add Game", v -> a.addGameFromHome()), p);
        return card;
    }

    private static View infoCard(MainActivity a, Game g, Meta m) {
        LinearLayout card = panel(a);
        card.addView(cardTitle(a, roundMark(a, "info", 0xFF1766FC, 28), "Game Info", null));
        dev.peanuts.launch.PlayLedger.Entry e = dev.peanuts.launch.PlayTime.of(a, g.titleId);
        TextView ver = kv(card, a, "Version", "…", true);
        m.version.add(ver);
        kv(card, a, "Last Played", e == null || e.last <= 0 ? "Never" : android.text.format.DateUtils.getRelativeTimeSpanString(e.last).toString(), true);
        kv(card, a, "Total Playtime", e == null ? "None" : dev.peanuts.launch.PlayLedger.text(e.ms), true);
        m.size.add(kv(card, a, "Size", "…", false));
        return card;
    }

    private static View actionsCard(MainActivity a, Game g) {
        LinearLayout card = panel(a);
        card.addView(cardTitle(a, tinted(a, a.getDrawable(R.drawable.vk_bolt), 0xFF2F7BFF, 26), "Quick Actions", null));
        card.addView(action(a, "settings", "Configure", v -> a.gameSettings(g)), actionLp(a, 4));
        card.addView(action(a, "folder", "Open Folder", v -> { dev.peanuts.ui.GamePage.openAt(dev.peanuts.ui.GameAreas.FILES); a.gameSettings(g); }), actionLp(a, 8));
        card.addView(action(a, "trash", "Remove", v -> a.manageFromHome(g)), actionLp(a, 8));
        return card;
    }

    // ---- Row two: performance, graphics, updates ----

    private static View performanceCard(MainActivity a, Game g, ValkryieStatus st) {
        LinearLayout card = panel(a);
        card.addView(cardTitle(a, tinted(a, a.getDrawable(R.drawable.vk_bars), 0xFF2F7BFF, 24), "Performance", null));
        LinearLayout row = Ui.row(a);
        row.setGravity(Gravity.CENTER_VERTICAL);
        FpsGraph graph = new FpsGraph(a);
        graph.setBackground(Ui.round(0x66020A22, Ui.dp(a, 12), 0, 0));
        row.addView(graph, new LinearLayout.LayoutParams(0, Ui.dp(a, 64), 1));
        LinearLayout num = new LinearLayout(a);
        num.setOrientation(LinearLayout.VERTICAL);
        num.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView fps = Ui.text(a, "–", 30, R.color.bn_text, 800);
        fps.setIncludeFontPadding(false);
        num.addView(fps);
        num.addView(Ui.text(a, "FPS", 13, R.color.bn_text_2, 600));
        TextView when = Ui.text(a, g == null ? "no session" : "last session", 10, R.color.bn_text_2, 400);
        num.addView(when);
        LinearLayout.LayoutParams nl = new LinearLayout.LayoutParams(Ui.dp(a, 84), ViewGroup.LayoutParams.WRAP_CONTENT);
        row.addView(num, nl);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rp.topMargin = Ui.dp(a, 4);
        card.addView(row, rp);

        LinearLayout facts = Ui.row(a);
        facts.setBaselineAligned(false);
        facts.setGravity(Gravity.CENTER_VERTICAL);
        facts.addView(fact(a, "gpu", "GPU", st.gpuValue()), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        facts.addView(divider(a), new LinearLayout.LayoutParams(Ui.dp(a, 1), Ui.dp(a, 28)));
        facts.addView(fact(a, "phone", "Android", st.android.replace("Android ", "")), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        facts.addView(divider(a), new LinearLayout.LayoutParams(Ui.dp(a, 1), Ui.dp(a, 28)));
        facts.addView(fact(a, "layers", "Driver", st.driverValue()), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.25f));
        LinearLayout.LayoutParams fp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        fp.topMargin = Ui.dp(a, 8);
        card.addView(facts, fp);

        if (g != null) new Thread(() -> {
            List<Float> s = lastSession(a, g.titleId);
            MAIN.post(() -> {
                if (s.isEmpty()) { when.setText("no session yet"); return; }
                float sum = 0;
                for (float v : s) sum += v;
                fps.setText(String.valueOf(Math.round(sum / s.size())));
                when.setText("avg, last session");
                graph.set(s);
            });
        }, "valkryie-fps").start();
        return card;
    }

    /** The frame rates of the game's last session: its newest log's "[vk] fps: N game frames a second" lines (about one each 15 s, vka_fps.c) */
    static List<Float> lastSession(Context c, String titleId) {
        List<Float> out = new ArrayList<>();
        File dir = LogProvider.dir(c);
        File[] logs = dir == null ? null : dir.listFiles((d, n) -> n.startsWith(titleId) && n.endsWith(".log"));
        if (logs == null || logs.length == 0) return out;
        File newest = logs[0];
        for (File f : logs) if (f.getName().compareTo(newest.getName()) > 0) newest = f;
        try (BufferedReader r = new BufferedReader(new FileReader(newest))) {
            String l;
            while ((l = r.readLine()) != null) {
                int i = l.indexOf("[vk] fps: ");
                if (i < 0) continue;
                String rest = l.substring(i + 10);
                int sp = rest.indexOf(' ');
                try { out.add(Float.parseFloat(sp < 0 ? rest : rest.substring(0, sp))); } catch (NumberFormatException ignored) { }
            }
        } catch (java.io.IOException ignored) { }
        return out;
    }

    private static View graphicsCard(MainActivity a, Game g) {
        LinearLayout card = panel(a);
        card.addView(cardTitle(a, icon(a, "display", 0xFF2F7BFF, 26), "Graphics Settings", null));
        TextView backend = dropdown(card, a, "Backend", Prefs.MALI_BACKENDS[Prefs.maliBackend(a, g.titleId)], null);
        backend.setOnClickListener(v -> {
            android.widget.PopupMenu p = new android.widget.PopupMenu(a, v);
            for (int i = 0; i < Prefs.MALI_BACKENDS.length; i++) p.getMenu().add(0, i, i, Prefs.MALI_BACKENDS[i]);
            p.setOnMenuItemClickListener(it -> { Prefs.maliBackend(a, g.titleId, it.getItemId()); backend.setText(Prefs.MALI_BACKENDS[it.getItemId()]); return true; });
            p.show();
        });
        String res = Prefs.resolutionChoice(a, g.titleId);
        dropdown(card, a, "Resolution", res.isEmpty() ? "Default" : res, v -> { dev.peanuts.ui.GamePage.openAt(dev.peanuts.ui.GameAreas.GRAPHICS); a.gameSettings(g); });
        int cap = Prefs.fpsCap(a, g.titleId);
        dropdown(card, a, "FPS Limit", cap == 0 ? "Off" : cap < 0 ? "Game's own" : String.valueOf(cap), v -> { dev.peanuts.ui.GamePage.openAt(dev.peanuts.ui.GameAreas.GRAPHICS); a.gameSettings(g); });
        View adv = action(a, "settings", "Advanced Settings", v -> a.openAdvanced(g.titleId, g.name));
        card.addView(adv, actionLp(a, 8));
        return card;
    }

    private static View updatesCard(MainActivity a) {
        LinearLayout card = panel(a);
        TextView all = Ui.text(a, "View All  →", 13, R.color.bn_accent, 700);
        tappable(all, "View all updates", v -> open(a, REPO + "/commits/main"));
        card.addView(cardTitle(a, tinted(a, a.getDrawable(R.drawable.vk_megaphone), 0xFF2F7BFF, 24), "Project Updates", all));
        for (int i = 0; i < UPDATES.length; i++) {
            LinearLayout r = Ui.row(a);
            r.setBaselineAligned(false);
            FrameLayout rail = new FrameLayout(a);
            View line = new View(a);
            line.setBackgroundColor(0x662F7BFF);
            if (i < UPDATES.length - 1) rail.addView(line, new FrameLayout.LayoutParams(Ui.dp(a, 2), ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER_HORIZONTAL));
            View dot = new View(a);
            GradientDrawable d = new GradientDrawable();
            d.setShape(GradientDrawable.OVAL);
            d.setColor(0xFF1766FC);
            d.setStroke(Ui.dp(a, 2), 0xFF5AA0FF);
            dot.setBackground(d);
            FrameLayout.LayoutParams dp = new FrameLayout.LayoutParams(Ui.dp(a, 12), Ui.dp(a, 12), Gravity.CENTER_HORIZONTAL);
            dp.topMargin = Ui.dp(a, 4);
            rail.addView(dot, dp);
            r.addView(rail, new LinearLayout.LayoutParams(Ui.dp(a, 14), ViewGroup.LayoutParams.MATCH_PARENT));
            LinearLayout w = new LinearLayout(a);
            w.setOrientation(LinearLayout.VERTICAL);
            w.setPadding(Ui.dp(a, 12), 0, 0, Ui.dp(a, 8));
            w.addView(Ui.text(a, UPDATES[i][0], 14, R.color.bn_text, 700));
            w.addView(Ui.text(a, UPDATES[i][1], 12, R.color.bn_text_2, 400));
            w.addView(Ui.text(a, UPDATES[i][2], 11, R.color.bn_text_2, 400));
            r.addView(w, Ui.weight());
            card.addView(r);
        }
        return card;
    }

    /** The bottom strip: the status's mark and title | its line, and the project's page on the right */
    private static View statusStrip(MainActivity a, ValkryieStatus st) {
        LinearLayout s = Ui.row(a);
        s.setGravity(Gravity.CENTER_VERTICAL);
        s.setPadding(Ui.dp(a, 16), Ui.dp(a, 10), Ui.dp(a, 16), Ui.dp(a, 10));
        s.setBackground(panelBg(a, 22));
        ValkryieStatus.State k = st.state();
        boolean ready = k == ValkryieStatus.State.READY;
        int color = ready ? 0xFF30CF96 : k == ValkryieStatus.State.NOT_CHECKED ? 0xFF1766FC : 0xFFFF9670;
        s.addView(roundMark(a, ready ? "check" : k == ValkryieStatus.State.NOT_CHECKED ? "question" : "warning", color, 24));
        TextView t = Ui.text(a, ready ? "Ready to play!" : st.title(), 14, R.color.bn_text, 700);
        t.setPadding(Ui.dp(a, 10), 0, Ui.dp(a, 12), 0);
        s.addView(t);
        s.addView(divider(a), new LinearLayout.LayoutParams(Ui.dp(a, 1), Ui.dp(a, 18)));
        TextView l = Ui.text(a, st.line(), 12, R.color.bn_text_2, 400);
        l.setPadding(Ui.dp(a, 12), 0, Ui.dp(a, 8), 0);
        l.setSingleLine(true);
        l.setEllipsize(TextUtils.TruncateAt.END);
        s.addView(l, Ui.weight());
        LinearLayout link = Ui.row(a);
        link.setGravity(Gravity.CENTER_VERTICAL);
        link.addView(icon(a, "link", 0xFF5AA0FF, 20));
        TextView lt = Ui.text(a, "GitHub  →", 13, R.color.bn_text, 600);
        lt.setPadding(Ui.dp(a, 8), 0, 0, 0);
        link.addView(lt);
        tappable(link, "The project on GitHub", v -> open(a, REPO));
        s.addView(link);
        s.setContentDescription(st.title() + ". " + st.line());
        return s;
    }

    // ---- Parts (the Library page uses them too) ----

    static void open(Context c, String url) {
        try { c.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); }
        catch (android.content.ActivityNotFoundException e) { android.widget.Toast.makeText(c, url, android.widget.Toast.LENGTH_LONG).show(); }
    }

    /** The game's cover (the picture the library extracted), else its letter tile */
    static View cover(Context c, Game g, int sizeDp) {
        TextView t = Ui.tile(c, g.name, sizeDp);
        Bitmap b = coverBitmap(c, g);
        if (b != null) Ui.tileIcon(t, b);
        return t;
    }

    static Bitmap coverBitmap(Context c, Game g) {
        File f = new File(dev.peanuts.PeanutsPrefs.iconsDir(c), g.titleId + ".png");
        return f.isFile() && f.length() > 0 ? BitmapFactory.decodeFile(f.getPath()) : null;
    }

    static Drawable panelBg(Context c, int radiusDp) {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{0xE6102A62, 0xE6061537});
        d.setCornerRadius(Ui.dp(c, radiusDp));
        d.setStroke(Ui.dp(c, 1), 0xFF1E3D78);
        return d;
    }

    static LinearLayout panel(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(c, 14);
        l.setPadding(p, Ui.dp(c, 12), p, Ui.dp(c, 12));
        l.setBackground(panelBg(c, 20));
        return l;
    }

    private static LinearLayout band(Context c) {
        LinearLayout r = Ui.row(c);
        r.setBaselineAligned(false);
        return r;
    }

    private static LinearLayout.LayoutParams cell(Context c, float w, boolean gap) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, w);
        if (gap) p.setMarginStart(Ui.dp(c, 12));
        return p;
    }

    /** A card's title line: its mark, its words, and an optional view at the end (View All) */
    private static View cardTitle(Context c, View mark, String title, View end) {
        LinearLayout r = Ui.row(c);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.addView(mark);
        TextView t = Ui.text(c, title, 16, R.color.bn_text, 700);
        t.setPadding(Ui.dp(c, 10), 0, 0, 0);
        t.setSingleLine(true);
        r.addView(t, Ui.weight());
        if (end != null) r.addView(end);
        r.setPadding(0, 0, 0, Ui.dp(c, 6));
        return r;
    }

    /** A filled round mark with a white icon (Game Info's i, the status's check) */
    static View roundMark(Context c, String iconName, int color, int sizeDp) {
        FrameLayout f = new FrameLayout(c);
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(color);
        f.setBackground(d);
        int in = Math.round(sizeDp * 0.62f);
        f.addView(icon(c, iconName, 0xFFFFFFFF, in), new FrameLayout.LayoutParams(Ui.dp(c, in), Ui.dp(c, in), Gravity.CENTER));
        f.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(c, sizeDp), Ui.dp(c, sizeDp)));
        return f;
    }

    /** A row of Game Info: its name left, its value right, a hairline under it */
    private static TextView kv(LinearLayout card, Context c, String k, String v, boolean rule) {
        LinearLayout r = Ui.row(c);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(0, Ui.dp(c, 6), 0, Ui.dp(c, 6));
        r.addView(Ui.text(c, k, 13, R.color.bn_text_2, 500), Ui.weight());
        TextView t = Ui.text(c, v, 13, R.color.bn_text, 700);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setGravity(Gravity.END);
        r.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.1f));
        if (rule) r.setBackground(new RuleDrawable());
        card.addView(r);
        return t;
    }

    /** A hairline along the bottom edge */
    private static final class RuleDrawable extends Drawable {
        private final Paint p = new Paint();
        RuleDrawable() { p.setColor(0x402F7BFF); }
        @Override public void draw(Canvas c) { android.graphics.Rect b = getBounds(); c.drawRect(b.left, b.bottom - 2, b.right, b.bottom, p); }
        @Override public void setAlpha(int a) { }
        @Override public void setColorFilter(android.graphics.ColorFilter f) { }
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
    }

    /** A row of Graphics Settings: its name left, its value in a dark box with a chevron right; l opens its choice */
    private static TextView dropdown(LinearLayout card, Context c, String k, String v, View.OnClickListener l) {
        LinearLayout r = Ui.row(c);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(0, Ui.dp(c, 3), 0, Ui.dp(c, 3));
        r.addView(Ui.text(c, k, 13, R.color.bn_text_2, 500), Ui.weight());
        TextView t = Ui.text(c, v, 13, R.color.bn_text, 700);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setPadding(Ui.dp(c, 12), 0, Ui.dp(c, 10), 0);
        Drawable chev = tintedDrawable(c, c.getDrawable(R.drawable.ic_chevron_down_vk), 0xFFC7D3EE, 16);
        t.setCompoundDrawablesRelative(null, null, chev, null);
        t.setCompoundDrawablePadding(Ui.dp(c, 6));
        focusBg(c, t, 0xFF0A1F4D, Ui.dp(c, 10), 0x00000000);
        tappable(t, k + ": " + v, l);
        r.addView(t, new LinearLayout.LayoutParams(0, Ui.dp(c, 30), 1.1f));
        card.addView(r);
        return t;
    }

    private static View fact(Context c, String iconName, String label, String value) {
        LinearLayout r = Ui.row(c);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(Ui.dp(c, 6), 0, Ui.dp(c, 6), 0);
        r.addView(icon(c, iconName, 0xFFC7D3EE, 22));
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(Ui.dp(c, 8), 0, 0, 0);
        col.addView(Ui.text(c, label, 11, R.color.bn_text_2, 600));
        TextView v = Ui.text(c, value, 12, R.color.bn_text, 700);
        v.setMaxLines(2);
        v.setEllipsize(TextUtils.TruncateAt.END);
        col.addView(v);
        r.addView(col, Ui.weight());
        r.setContentDescription(label + ": " + value);
        return r;
    }

    static View divider(Context c) {
        View v = new View(c);
        v.setBackgroundColor(0x552F7BFF);
        return v;
    }

    /** A chip: a small dark pill with a coloured icon and its words */
    static TextView chip(Context c, String iconName, String label, int iconColor) {
        TextView t = Ui.text(c, label, 12, R.color.bn_text, 600);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setPadding(Ui.dp(c, 8), Ui.dp(c, 4), Ui.dp(c, 10), Ui.dp(c, 4));
        t.setCompoundDrawablesRelative(tintedDrawable(c, dev.peanuts.ui.Icons.get(c, iconName, dev.peanuts.ui.Icons.Ink.NORMAL), iconColor, 16), null, null, null);
        t.setCompoundDrawablePadding(Ui.dp(c, 6));
        t.setBackground(Ui.round(0xCC0A1F4D, Ui.dp(c, 10), 0xFF1E3D78, Ui.dp(c, 1)));
        return t;
    }

    private static LinearLayout.LayoutParams chipLp(Context c) {
        LinearLayout.LayoutParams p = Ui.wrap();
        p.setMarginStart(Ui.dp(c, 8));
        return p;
    }

    private static LinearLayout.LayoutParams actionLp(Context c, int top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(c, 40));
        p.topMargin = Ui.dp(c, top);
        return p;
    }

    /** A Quick Actions button: an icon at its left and its words in the middle, on a lighter rounded box */
    static View action(Context c, String iconName, String label, View.OnClickListener l) {
        FrameLayout f = new FrameLayout(c);
        focusBg(c, f, 0xFF13306B, Ui.dp(c, 14), 0xFF22427F);
        View i = icon(c, iconName, 0xFFE3EAFA, 20);
        FrameLayout.LayoutParams ip = new FrameLayout.LayoutParams(Ui.dp(c, 20), Ui.dp(c, 20), Gravity.CENTER_VERTICAL | Gravity.START);
        ip.setMarginStart(Ui.dp(c, 16));
        f.addView(i, ip);
        TextView t = Ui.text(c, label, 14, R.color.bn_text, 600);
        t.setSingleLine(true);
        FrameLayout.LayoutParams tp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        f.addView(t, tp);
        tappable(f, label, l);
        return f;
    }

    /** The primary pill (Play, Add Game): the logo's blue, an icon and its word */
    static TextView pillButton(Context c, String iconName, String label, View.OnClickListener l) {
        TextView t = Ui.text(c, label, 15, R.color.bn_text, 700);
        t.setTextColor(0xFFFFFFFF);
        t.setGravity(Gravity.CENTER);
        t.setPadding(Ui.dp(c, 18), 0, Ui.dp(c, 18), 0);
        t.setCompoundDrawablesRelative(tintedDrawable(c, dev.peanuts.ui.Icons.get(c, iconName, dev.peanuts.ui.Icons.Ink.NORMAL), 0xFFFFFFFF, 20), null, null, null);
        t.setCompoundDrawablePadding(Ui.dp(c, 10));
        GradientDrawable on = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{0xFF1E6BFF, 0xFF0C55E2});
        on.setCornerRadius(Ui.dp(c, 23));
        GradientDrawable f = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{0xFF4A8DFF, 0xFF1766FC});
        f.setCornerRadius(Ui.dp(c, 23));
        f.setStroke(Ui.dp(c, 2), 0xFFFFFFFF);
        android.graphics.drawable.StateListDrawable s = new android.graphics.drawable.StateListDrawable();
        s.addState(new int[]{android.R.attr.state_focused}, f);
        s.addState(new int[]{android.R.attr.state_pressed}, f);
        s.addState(new int[]{}, on);
        t.setBackground(s);
        tappable(t, label, l);
        return t;
    }

    static void focusBg(Context c, View v, int fill, int radius, int stroke) {
        android.graphics.drawable.StateListDrawable s = new android.graphics.drawable.StateListDrawable();
        s.addState(new int[]{android.R.attr.state_focused}, Ui.round(fill, radius, 0xFFFFFFFF, Ui.dp(c, 2)));
        s.addState(new int[]{android.R.attr.state_pressed}, Ui.round(0xFF1A3D80, radius, stroke, Ui.dp(c, 1)));
        s.addState(new int[]{}, Ui.round(fill, radius, stroke, Ui.dp(c, 1)));
        v.setBackground(s);
    }

    static void tappable(View v, String description, View.OnClickListener l) {
        v.setFocusable(true);
        v.setClickable(true);
        v.setContentDescription(description);
        v.setOnClickListener(l);
    }

    static Drawable tintedDrawable(Context c, Drawable d, int color, int sizeDp) {
        if (d == null) return null;
        d = d.mutate();
        d.setTint(color);
        d.setBounds(0, 0, Ui.dp(c, sizeDp), Ui.dp(c, sizeDp));
        return d;
    }

    static View tinted(Context c, Drawable d, int color, int sizeDp) {
        ImageView v = new ImageView(c);
        if (d != null) { d = d.mutate(); d.setTint(color); v.setImageDrawable(d); }
        v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        v.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(c, sizeDp), Ui.dp(c, sizeDp)));
        return v;
    }

    static View icon(Context c, String name, int color, int sizeDp) {
        return tinted(c, dev.peanuts.ui.Icons.get(c, name, dev.peanuts.ui.Icons.Ink.NORMAL), color, sizeDp);
    }

    /** Performance's graph: the session's frame rates as a line with a blue fill under it, on a faint grid */
    static final class FpsGraph extends View {
        private List<Float> s = new ArrayList<>();
        private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG), fill = new Paint(Paint.ANTI_ALIAS_FLAG), grid = new Paint(), empty = new Paint(Paint.ANTI_ALIAS_FLAG);
        FpsGraph(Context c) {
            super(c);
            line.setStyle(Paint.Style.STROKE);
            line.setStrokeWidth(Ui.dp(c, 2.5f));
            line.setStrokeJoin(Paint.Join.ROUND);
            line.setColor(0xFF3D86FF);
            grid.setColor(0x221E5BFF);
            empty.setColor(0xFF94A8D6);
            empty.setTextSize(Ui.dp(c, 11));
            empty.setTextAlign(Paint.Align.CENTER);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }
        void set(List<Float> v) { s = v; invalidate(); }
        @Override protected void onDraw(Canvas c) {
            int w = getWidth(), h = getHeight(), pad = Ui.dp(getContext(), 6);
            for (int k = 1; k < 4; k++) c.drawLine(pad, h * k / 4f, w - pad, h * k / 4f, grid);
            if (s.size() < 2) { c.drawText("No session yet", w / 2f, h / 2f + Ui.dp(getContext(), 4), empty); return; }
            float max = 0;
            for (float v : s) max = Math.max(max, v);
            max = Math.max(30, max) * 1.1f;
            Path p = new Path();
            for (int i = 0; i < s.size(); i++) {
                float x = pad + (w - 2f * pad) * i / (s.size() - 1), y = h - pad - (h - 2f * pad) * s.get(i) / max;
                if (i == 0) p.moveTo(x, y); else p.lineTo(x, y);
            }
            Path f = new Path(p);
            f.lineTo(w - pad, h - pad);
            f.lineTo(pad, h - pad);
            f.close();
            fill.setShader(new LinearGradient(0, 0, 0, h, 0x993D86FF, 0x003D86FF, Shader.TileMode.CLAMP));
            c.drawPath(f, fill);
            c.drawPath(p, line);
        }
    }
}
