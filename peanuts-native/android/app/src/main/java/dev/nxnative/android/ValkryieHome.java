package dev.nxnative.android;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.File;
import java.util.List;

/**
 * VALKRYIE: Home as in the user's second mockup (Phase 3): a welcome header with Search and Add Game; the game played last (its cover, Play, its page); its info
 * (title ID, last played, total play time, build); quick actions; the phone (GPU, Android, driver) and the game's graphics choices; the ready-to-play strip.
 * Every value is read: play time from dev.peanuts.launch.PlayTime, the cover the library extracted (files/icons/&lt;title ID&gt;.png), the build from the pack folder.
 * Nothing the app cannot know is shown (no frame-rate graph, no news feed). The games themselves are on the Library page (MainActivity.libraryPage)
 */
final class ValkryieHome {
    private ValkryieHome() {}

    static void build(MainActivity a, LinearLayout content, List<Game> games) {
        boolean wide = a.getResources().getConfiguration().screenWidthDp >= 600;
        content.addView(header(a, wide));
        Game g = featured(a, games);
        ValkryieStatus st = ValkryieDashboard.read(a);

        View hero = g == null ? empty(a) : featuredCard(a, g);
        if (wide && g != null) {
            LinearLayout row = band(a);
            row.addView(hero, cell(a, 1.7f, false));
            row.addView(infoCard(a, g), cell(a, 1f, true));
            row.addView(actionsCard(a, g), cell(a, 1f, true));
            Ui.add(content, row, 14);
        } else {
            Ui.add(content, hero, 14);
            if (g != null) { Ui.add(content, infoCard(a, g), 10); Ui.add(content, actionsCard(a, g), 10); }
        }

        View device = deviceCard(a, st), gfx = g == null ? null : graphicsCard(a, g);
        if (wide && gfx != null) {
            LinearLayout row = band(a);
            row.addView(device, cell(a, 1f, false));
            row.addView(gfx, cell(a, 1f, true));
            Ui.add(content, row, 12);
        } else {
            Ui.add(content, device, 12);
            if (gfx != null) Ui.add(content, gfx, 10);
        }
        Ui.add(content, statusStrip(a, st), 12);
    }

    /** The game on Home: the one played last, else the first in the list; null with none */
    static Game featured(android.content.Context c, List<Game> games) {
        Game best = null;
        for (Game g : games) if (best == null || g.used > best.used) best = g;
        return best;
    }

    // ---- The header ----

    private static View header(MainActivity a, boolean wide) {
        LinearLayout h = Ui.row(a);
        h.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout words = new LinearLayout(a);
        words.setOrientation(LinearLayout.VERTICAL);
        words.addView(Ui.text(a, "Welcome to", 16, R.color.bn_text_2, 500));
        TextView t = Ui.text(a, ValkryieDashboard.title(a), 30, R.color.bn_text, 800);
        t.setTypeface(android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, 800, true));
        t.setAccessibilityHeading(true);
        words.addView(t);
        words.addView(Ui.text(a, "Powering Mali. Natively.", 15, R.color.bn_text_2, 500));
        h.addView(words, Ui.weight());

        LinearLayout tools = Ui.row(a);
        tools.setGravity(Gravity.CENTER_VERTICAL);
        if (wide) {
            LinearLayout search = Ui.row(a);
            search.setGravity(Gravity.CENTER_VERTICAL);
            search.setPadding(Ui.dp(a, 14), 0, Ui.dp(a, 18), 0);
            search.setBackground(Ui.round(0x99071A40, Ui.dp(a, 22), Ui.col(a, R.color.bn_card_stroke), Ui.dp(a, 1)));
            search.addView(icon(a, "search", Ui.col(a, R.color.bn_text_2), 20));
            TextView q = Ui.text(a, "Search games…", 14, R.color.bn_text_2, 500);
            q.setPadding(Ui.dp(a, 10), 0, 0, 0);
            search.addView(q);
            search.setMinimumWidth(Ui.dp(a, 170));
            tappable(a, search, "Search games", v -> a.openLibrary());
            tools.addView(search, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(a, 44)));
        }
        TextView add = pillButton(a, "add", "Add Game", v -> a.addGameFromHome());
        LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(a, 44));
        ap.setMarginStart(Ui.dp(a, 10));
        tools.addView(add, ap);
        h.addView(tools);
        return h;
    }

    // ---- The game ----

    private static View featuredCard(MainActivity a, Game g) {
        LinearLayout card = panel(a);
        LinearLayout row = Ui.row(a);
        row.setBaselineAligned(false);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(cover(a, g, 104), new LinearLayout.LayoutParams(Ui.dp(a, 104), Ui.dp(a, 104)));

        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(Ui.dp(a, 14), 0, 0, 0);
        TextView kind = Ui.text(a, g.used > 0 ? "Continue" : "Your game", 11, R.color.bn_accent, 700);
        kind.setBackground(Ui.round(0x332F7BFF, Ui.dp(a, 8), 0, 0));
        kind.setPadding(Ui.dp(a, 8), Ui.dp(a, 2), Ui.dp(a, 8), Ui.dp(a, 2));
        col.addView(kind, Ui.wrap());
        TextView name = Ui.text(a, g.name, 19, R.color.bn_text, 800);
        name.setMaxLines(2);
        name.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams np = Ui.wrap();
        np.topMargin = Ui.dp(a, 4);
        col.addView(name, np);
        CharSequence played = dev.peanuts.launch.PlayTime.line(a, g.titleId);
        col.addView(Ui.text(a, played == null ? "Not played yet" : played, 12, R.color.bn_text_2, 500));

        LinearLayout buttons = Ui.row(a);
        buttons.setGravity(Gravity.CENTER_VERTICAL);
        TextView play = pillButton(a, "play", "Play", v -> a.playFromHome(g));
        buttons.addView(play, new LinearLayout.LayoutParams(0, Ui.dp(a, 42), 1));
        TextView more = Ui.text(a, "•••", 15, R.color.bn_text, 800);
        more.setGravity(Gravity.CENTER);
        more.setBackground(Ui.round(0xFF102C66, Ui.dp(a, 21), Ui.col(a, R.color.bn_card_stroke), Ui.dp(a, 1)));
        tappable(a, more, "The game's page", v -> a.gameSettings(g));
        LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(Ui.dp(a, 52), Ui.dp(a, 42));
        mp.setMarginStart(Ui.dp(a, 8));
        buttons.addView(more, mp);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bp.topMargin = Ui.dp(a, 10);
        col.addView(buttons, bp);
        row.addView(col, Ui.weight());
        card.addView(row);
        return card;
    }

    private static View empty(MainActivity a) {
        LinearLayout card = panel(a);
        card.addView(Ui.text(a, "No games yet", 19, R.color.bn_text, 800));
        card.addView(Ui.text(a, "Add the folder with your own game dumps. Valkryie Native ships no games or keys.", 13, R.color.bn_text_2, 400));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(a, 42));
        p.topMargin = Ui.dp(a, 12);
        card.addView(pillButton(a, "add", "Add Game", v -> a.addGameFromHome()), p);
        return card;
    }

    private static View infoCard(MainActivity a, Game g) {
        LinearLayout card = panel(a);
        card.addView(cardTitle(a, "info", "Game Info"));
        dev.peanuts.launch.PlayLedger.Entry e = dev.peanuts.launch.PlayTime.of(a, g.titleId);
        boolean built = g.packDir != null && !g.packDir.isEmpty() && new File(g.packDir, "pack.tsv").isFile();
        card.addView(kv(a, "Title ID", g.titleId));
        card.addView(kv(a, "Last played", e == null || e.last <= 0 ? "Never" : android.text.format.DateUtils.getRelativeTimeSpanString(e.last).toString()));
        card.addView(kv(a, "Playtime", e == null ? "None" : dev.peanuts.launch.PlayLedger.text(e.ms)));
        card.addView(kv(a, "Build", built ? "Ready" : "Not built yet"));
        return card;
    }

    private static View actionsCard(MainActivity a, Game g) {
        LinearLayout card = panel(a);
        card.addView(cardTitle(a, "fast_forward", "Quick Actions"));
        card.addView(action(a, "settings", "Configure", v -> a.gameSettings(g)), actionLp(a));
        card.addView(action(a, "library", "Library", v -> a.openLibrary()), actionLp(a));
        card.addView(action(a, "folder", "Settings", v -> a.openSettingsFromHome()), actionLp(a));
        return card;
    }

    private static View graphicsCard(MainActivity a, Game g) {
        LinearLayout card = panel(a);
        card.addView(cardTitle(a, "display", "Graphics"));
        card.addView(kv(a, "Mali backend", Prefs.MALI_BACKENDS[Prefs.maliBackend(a, g.titleId)]));
        GpuDriver.Info d = GpuDriver.selected(a, g.titleId);
        card.addView(kv(a, "GPU driver", d == null ? "System" : d.label()));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(a, 38));
        p.topMargin = Ui.dp(a, 8);
        card.addView(action(a, "settings", "Game settings", v -> a.gameSettings(g)), p);
        return card;
    }

    private static View deviceCard(MainActivity a, ValkryieStatus st) {
        LinearLayout card = panel(a);
        card.addView(cardTitle(a, "phone", "Your device"));
        LinearLayout row = Ui.row(a);
        row.setBaselineAligned(false);
        row.addView(fact(a, "gpu", "GPU", st.gpuValue()), cell(a, 1f, false));
        row.addView(fact(a, "phone", "Android", st.android.replace("Android ", "")), cell(a, 1f, true));
        row.addView(fact(a, "driver", "Driver", st.driverValue()), cell(a, 1.2f, true));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.topMargin = Ui.dp(a, 6);
        card.addView(row, p);
        return card;
    }

    /** The bottom strip: the status's mark, its title and its line (ValkryieStatus: never more than its checks) */
    private static View statusStrip(MainActivity a, ValkryieStatus st) {
        LinearLayout s = Ui.row(a);
        s.setGravity(Gravity.CENTER_VERTICAL);
        s.setPadding(Ui.dp(a, 14), Ui.dp(a, 10), Ui.dp(a, 14), Ui.dp(a, 10));
        s.setBackground(Ui.round(0xB3071A40, Ui.dp(a, 16), Ui.col(a, R.color.bn_card_stroke), Ui.dp(a, 1)));
        ValkryieStatus.State k = st.state();
        int color = k == ValkryieStatus.State.READY ? R.color.bn_leaf : k == ValkryieStatus.State.NOT_CHECKED ? R.color.bn_banana : R.color.bn_danger;
        FrameLayout dot = new FrameLayout(a);
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(Ui.col(a, color));
        dot.setBackground(d);
        dot.addView(icon(a, k == ValkryieStatus.State.READY ? "check" : k == ValkryieStatus.State.NOT_CHECKED ? "question" : "warning", 0xFFFFFFFF, 16),
                new FrameLayout.LayoutParams(Ui.dp(a, 16), Ui.dp(a, 16), Gravity.CENTER));
        s.addView(dot, new LinearLayout.LayoutParams(Ui.dp(a, 26), Ui.dp(a, 26)));
        TextView t = Ui.text(a, st.title(), 14, R.color.bn_text, 700);
        t.setPadding(Ui.dp(a, 10), 0, Ui.dp(a, 12), 0);
        s.addView(t);
        TextView l = Ui.text(a, st.line(), 12, R.color.bn_text_2, 400);
        l.setMaxLines(2);
        l.setEllipsize(TextUtils.TruncateAt.END);
        s.addView(l, Ui.weight());
        s.setContentDescription(st.title() + ". " + st.line());
        return s;
    }

    // ---- Parts ----

    /** The game's cover (the picture the library extracted), else its letter tile */
    static View cover(android.content.Context c, Game g, int sizeDp) {
        TextView t = Ui.tile(c, g.name, sizeDp);
        File f = new File(dev.peanuts.PeanutsPrefs.iconsDir(c), g.titleId + ".png");
        Bitmap b = f.isFile() && f.length() > 0 ? BitmapFactory.decodeFile(f.getPath()) : null;
        if (b != null) Ui.tileIcon(t, b);
        return t;
    }

    static LinearLayout panel(android.content.Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(c, 14);
        l.setPadding(p, p, p, p);
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{0xE60F2A63, 0xD9071A40});
        d.setCornerRadius(Ui.dp(c, 18));
        d.setStroke(Ui.dp(c, 1), Ui.col(c, R.color.bn_card_stroke));
        l.setBackground(d);
        return l;
    }

    private static LinearLayout band(android.content.Context c) {
        LinearLayout r = Ui.row(c);
        r.setBaselineAligned(false);
        return r;
    }

    private static LinearLayout.LayoutParams cell(android.content.Context c, float w, boolean gap) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, w);
        if (gap) p.setMarginStart(Ui.dp(c, 10));
        return p;
    }

    private static View cardTitle(android.content.Context c, String iconName, String title) {
        LinearLayout r = Ui.row(c);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.addView(icon(c, iconName, Ui.col(c, R.color.bn_accent), 20));
        TextView t = Ui.text(c, title, 15, R.color.bn_text, 700);
        t.setPadding(Ui.dp(c, 8), 0, 0, 0);
        r.addView(t);
        r.setPadding(0, 0, 0, Ui.dp(c, 6));
        return r;
    }

    private static View kv(android.content.Context c, String k, String v) {
        LinearLayout r = Ui.row(c);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(0, Ui.dp(c, 4), 0, Ui.dp(c, 4));
        r.addView(Ui.text(c, k, 12, R.color.bn_text_2, 500), Ui.weight());
        TextView t = Ui.text(c, v, 12, R.color.bn_text, 700);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setGravity(Gravity.END);
        r.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.3f));
        return r;
    }

    private static View fact(android.content.Context c, String iconName, String label, String value) {
        LinearLayout r = Ui.row(c);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.addView(icon(c, iconName, Ui.col(c, R.color.bn_accent), 22));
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

    private static LinearLayout.LayoutParams actionLp(android.content.Context c) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(c, 38));
        p.topMargin = Ui.dp(c, 6);
        return p;
    }

    /** A quick action: icon and words on a darker pill, the whole row a button */
    private static View action(android.content.Context c, String iconName, String label, View.OnClickListener l) {
        LinearLayout r = Ui.row(c);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(Ui.dp(c, 12), 0, Ui.dp(c, 12), 0);
        focusBg(c, r, 0xFF102C66, Ui.dp(c, 12));
        r.addView(icon(c, iconName, Ui.col(c, R.color.bn_text), 18));
        TextView t = Ui.text(c, label, 13, R.color.bn_text, 600);
        t.setPadding(Ui.dp(c, 10), 0, 0, 0);
        t.setSingleLine(true);
        r.addView(t, Ui.weight());
        tappable(c, r, label, l);
        return r;
    }

    /** The primary pill (Play, Add Game): the logo's blue, an icon and its word */
    private static TextView pillButton(android.content.Context c, String iconName, String label, View.OnClickListener l) {
        TextView t = Ui.text(c, label, 15, R.color.bn_on_banana, 700);
        t.setTextColor(0xFFFFFFFF);
        t.setGravity(Gravity.CENTER);
        t.setPadding(Ui.dp(c, 18), 0, Ui.dp(c, 18), 0);
        android.graphics.drawable.Drawable d = dev.peanuts.ui.Icons.get(c, iconName, dev.peanuts.ui.Icons.Ink.NORMAL);
        if (d != null) {
            d = d.mutate();
            d.setTint(0xFFFFFFFF);
            d.setBounds(0, 0, Ui.dp(c, 18), Ui.dp(c, 18));
            t.setCompoundDrawablesRelative(d, null, null, null);
            t.setCompoundDrawablePadding(Ui.dp(c, 8));
        }
        GradientDrawable on = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{0xFF1766FC, 0xFF0C55E2});
        on.setCornerRadius(Ui.dp(c, 22));
        android.graphics.drawable.StateListDrawable s = new android.graphics.drawable.StateListDrawable();
        GradientDrawable f = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{0xFF3D86FF, 0xFF1766FC});
        f.setCornerRadius(Ui.dp(c, 22));
        f.setStroke(Ui.dp(c, 2), 0xFFFFFFFF);
        s.addState(new int[]{android.R.attr.state_focused}, f);
        s.addState(new int[]{android.R.attr.state_pressed}, f);
        s.addState(new int[]{}, on);
        t.setBackground(s);
        tappable(c, t, label, l);
        return t;
    }

    private static void focusBg(android.content.Context c, View v, int fill, int radius) {
        android.graphics.drawable.StateListDrawable s = new android.graphics.drawable.StateListDrawable();
        s.addState(new int[]{android.R.attr.state_focused}, Ui.round(fill, radius, Ui.col(c, R.color.bn_accent), Ui.dp(c, 2)));
        s.addState(new int[]{android.R.attr.state_pressed}, Ui.round(0xFF1A3D80, radius, 0, 0));
        s.addState(new int[]{}, Ui.round(fill, radius, 0, 0));
        v.setBackground(s);
    }

    private static void tappable(android.content.Context c, View v, String description, View.OnClickListener l) {
        v.setFocusable(true);
        v.setClickable(true);
        v.setContentDescription(description);
        v.setOnClickListener(l);
    }

    private static View icon(android.content.Context c, String name, int color, int sizeDp) {
        ImageView v = new ImageView(c);
        android.graphics.drawable.Drawable d = dev.peanuts.ui.Icons.get(c, name, dev.peanuts.ui.Icons.Ink.NORMAL);
        if (d != null) { d = d.mutate(); d.setTint(color); v.setImageDrawable(d); }
        v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        v.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(c, sizeDp), Ui.dp(c, sizeDp)));
        return v;
    }
}
