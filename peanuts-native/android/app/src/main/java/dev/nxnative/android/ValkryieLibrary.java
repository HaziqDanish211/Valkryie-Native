package dev.nxnative.android;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.drawable.GradientDrawable;
import android.os.StatFs;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import java.io.File;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * VALKRYIE: the Library page, laid out as the user's second mockup: the title with its blue bar, Search, the Grid / List switch and Sort by; the filter chips
 * and Add Folder; the games as cover cards (cover, name, version, state) in a grid of four (two on a narrow window) or as rows; the storage strip with the
 * game counts, Clear Cache and Back to top. Every value is the app's own: the extracted covers, the version (GameMeta), the state (built: the pack folder's
 * pack.tsv; building: Ondevice; no profile: Profile.missing), play times (PlayTime) for sorting, the storage (StatFs). A card opens its game's page; its
 * handle opens its Manage sheet
 */
final class ValkryieLibrary {
    private ValkryieLibrary() {}

    static final String[] SORTS = {"Name A-Z", "Name Z-A", "Last played", "Playtime"};
    static final String[] FILTERS = {"All", "Ready", "Not built", "Played"};
    private static String query = "";
    private static boolean focusSearch;

    private static SharedPreferences prefs(Context c) { return Prefs.of(c); }
    private static boolean list(Context c) { return prefs(c).getBoolean("valkryie_lib_list", false); }
    private static int sort(Context c) { return prefs(c).getInt("valkryie_lib_sort", 0); }
    private static int filter(Context c) { return prefs(c).getInt("valkryie_lib_filter", 0); }
    private static void put(Context c, String k, Object v) {
        SharedPreferences.Editor e = prefs(c).edit();
        if (v instanceof Boolean) e.putBoolean(k, (Boolean) v); else e.putInt(k, (Integer) v);
        e.apply();
    }

    /** Home's Search: the Library opens with its search field focused */
    static void focusSearchNext() { focusSearch = true; }

    static void build(MainActivity a, LinearLayout content, List<Game> games) {
        boolean wide = a.getResources().getConfiguration().screenWidthDp >= 600;
        LinearLayout grid = new LinearLayout(a);
        grid.setOrientation(LinearLayout.VERTICAL);
        Runnable[] redraw = new Runnable[1];
        redraw[0] = () -> fill(a, grid, games, wide);

        // The header: | Library, its line; Search, Grid / List, Sort by
        LinearLayout h = Ui.row(a);
        h.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout words = new LinearLayout(a);
        words.setOrientation(LinearLayout.VERTICAL);
        LinearLayout titleRow = Ui.row(a);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        View bar = new View(a);
        bar.setBackground(Ui.round(0xFF1766FC, Ui.dp(a, 3), 0, 0));
        titleRow.addView(bar, new LinearLayout.LayoutParams(Ui.dp(a, 5), Ui.dp(a, 30)));
        TextView t = Ui.text(a, "Library", 32, R.color.bn_text, 800);
        t.setAccessibilityHeading(true);
        t.setIncludeFontPadding(false);
        t.setPadding(Ui.dp(a, 12), 0, 0, 0);
        titleRow.addView(t);
        words.addView(titleRow);
        words.addView(Ui.text(a, "Manage your games, their builds and more.", 14, R.color.bn_text_2, 500));
        h.addView(words, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        EditText search = searchField(a, redraw[0]);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(0, Ui.dp(a, 46), wide ? 1.05f : 1f);
        sp.setMarginStart(Ui.dp(a, 12));
        h.addView(searchWrap(a, search), sp);
        h.addView(viewSwitch(a, redraw), marginStart(a, 12, ViewGroup.LayoutParams.WRAP_CONTENT, 46));
        if (wide) {
            TextView sortBy = Ui.text(a, "Sort by:", 14, R.color.bn_text_2, 500);
            sortBy.setPadding(Ui.dp(a, 14), 0, Ui.dp(a, 8), 0);
            h.addView(sortBy);
        }
        TextView sortBox = sortBox(a, redraw);
        h.addView(sortBox, marginStart(a, wide ? 0 : 8, ViewGroup.LayoutParams.WRAP_CONTENT, 46));
        content.addView(h);

        // The chips and Add Folder
        LinearLayout chips = Ui.row(a);
        chips.setGravity(Gravity.CENTER_VERTICAL);
        android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(a);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout chipRow = Ui.row(a);
        String[] icons = {"view_covers", "check", "build", "history"};
        for (int i = 0; i < FILTERS.length; i++) {
            int k = i;
            TextView c = filterChip(a, icons[i], FILTERS[i], filter(a) == i);
            c.setOnClickListener(v -> { put(a, "valkryie_lib_filter", k); for (int j = 0; j < chipRow.getChildCount(); j++) chipLook(a, (TextView) chipRow.getChildAt(j), j == k); redraw[0].run(); });
            chipRow.addView(c, marginStart(a, i == 0 ? 0 : 10, ViewGroup.LayoutParams.WRAP_CONTENT, 44));
        }
        hs.addView(chipRow);
        chips.addView(hs, Ui.weight());
        TextView addFolder = Ui.text(a, "Add Folder", 14, R.color.bn_text, 600);
        addFolder.setGravity(Gravity.CENTER_VERTICAL);
        addFolder.setPadding(Ui.dp(a, 14), 0, Ui.dp(a, 16), 0);
        addFolder.setCompoundDrawablesRelative(ValkryieHome.tintedDrawable(a, dev.peanuts.ui.Icons.get(a, "folder", dev.peanuts.ui.Icons.Ink.NORMAL), 0xFF5AA0FF, 20), null, null, null);
        addFolder.setCompoundDrawablePadding(Ui.dp(a, 10));
        ValkryieHome.focusBg(a, addFolder, 0xB3061537, Ui.dp(a, 14), 0xFF22427F);
        ValkryieHome.tappable(addFolder, "Add Folder", v -> a.addGameFromHome());
        chips.addView(addFolder, marginStart(a, 10, ViewGroup.LayoutParams.WRAP_CONTENT, 44));
        Ui.add(content, chips, 14);

        Ui.add(content, grid, 14);
        fill(a, grid, games, wide);
        Ui.add(content, storageBar(a, games), 14);

        if (focusSearch) {
            focusSearch = false;
            search.post(() -> {
                search.requestFocus();
                InputMethodManager im = a.getSystemService(InputMethodManager.class);
                if (im != null) im.showSoftInput(search, InputMethodManager.SHOW_IMPLICIT);
            });
        }
    }

    // ---- The games ----

    private static void fill(MainActivity a, LinearLayout grid, List<Game> all, boolean wide) {
        grid.removeAllViews();
        List<Game> games = shown(a, all);
        if (games.isEmpty()) {
            TextView none = Ui.text(a, all.isEmpty() ? "No games yet. Add Folder adds the folder with your own game dumps." : "No game matches.", 14, R.color.bn_text_2, 500);
            none.setPadding(Ui.dp(a, 4), Ui.dp(a, 12), 0, Ui.dp(a, 12));
            grid.addView(none);
            return;
        }
        boolean rows = list(a);
        int cols = rows ? 1 : wide ? 4 : 2;
        LinearLayout line = null;
        for (int i = 0; i < games.size(); i++) {
            if (i % cols == 0) {
                line = Ui.row(a);
                line.setBaselineAligned(false);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                if (i > 0) lp.topMargin = Ui.dp(a, 12);
                grid.addView(line, lp);
            }
            View card = rows ? row(a, games.get(i)) : card(a, games.get(i), i == 0);
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            if (i % cols != 0) cp.setMarginStart(Ui.dp(a, 12));
            line.addView(card, cp);
        }
        for (int k = games.size() % cols; k != 0 && k < cols; k++) {   // the last line's empty cells keep the cards their width
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, 1, 1);
            cp.setMarginStart(Ui.dp(a, 12));
            line.addView(new View(a), cp);
        }
    }

    private static List<Game> shown(Context c, List<Game> all) {
        Map<String, dev.peanuts.launch.PlayLedger.Entry> played = dev.peanuts.launch.PlayTime.all(c);
        String q = query.trim().toLowerCase(Locale.ROOT);
        int f = filter(c);
        List<Game> out = new ArrayList<>();
        for (Game g : all) {
            if (!q.isEmpty() && !g.name.toLowerCase(Locale.ROOT).contains(q) && !g.titleId.toLowerCase(Locale.ROOT).contains(q)) continue;
            boolean built = built(g), wasPlayed = played.containsKey(g.titleId.toUpperCase(Locale.ROOT));
            if (f == 1 && !built || f == 2 && built || f == 3 && !wasPlayed) continue;
            out.add(g);
        }
        Comparator<Game> byName = (x, y) -> x.name.compareToIgnoreCase(y.name);
        switch (sort(c)) {
            case 1: out.sort(byName.reversed()); break;
            case 2: out.sort((x, y) -> Long.compare(y.used, x.used)); break;
            case 3: out.sort((x, y) -> Long.compare(ms(played, y), ms(played, x))); break;
            default: out.sort(byName);
        }
        return out;
    }

    private static long ms(Map<String, dev.peanuts.launch.PlayLedger.Entry> m, Game g) {
        dev.peanuts.launch.PlayLedger.Entry e = m.get(g.titleId.toUpperCase(Locale.ROOT));
        return e == null ? 0 : e.ms;
    }

    static boolean built(Game g) { return g.packDir != null && !g.packDir.isEmpty() && new File(g.packDir, "pack.tsv").isFile(); }

    /** The game's state as the card's pill: its words and its dot's colour */
    private static String[] state(Game g) {
        if (Ondevice.shows(g)) return new String[]{"Building", "#FF5AA0FF"};
        if (Profile.missing(g.titleId, g.name) != null) return new String[]{"Not supported", "#FFFF9670"};
        return built(g) ? new String[]{"Ready", "#FF30CF96"} : new String[]{"Not built", "#FFF5C451"};
    }

    /** A cover card: the cover filling it, the name over a dark fade at its foot, the version and the state; the handle at its top right */
    private static View card(MainActivity a, Game g, boolean first) {
        FrameLayout f = new FrameLayout(a);
        int r = Ui.dp(a, 18);
        f.setOutlineProvider(new android.view.ViewOutlineProvider() {
            @Override public void getOutline(View v, android.graphics.Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), r); }
        });
        f.setClipToOutline(true);
        f.setBackground(Ui.round(0xFF0B2152, r, 0, 0));
        ImageView img = new ImageView(a);
        img.setScaleType(ImageView.ScaleType.CENTER_CROP);
        Bitmap b = ValkryieHome.coverBitmap(a, g);
        if (b != null) img.setImageBitmap(b);
        else {
            TextView letter = Ui.text(a, g.name.isEmpty() ? "?" : g.name.substring(0, 1).toUpperCase(Locale.ROOT), 44, R.color.bn_text, 800);
            letter.setGravity(Gravity.CENTER);
            f.addView(letter, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }
        f.addView(img, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        View fade = new View(a);
        fade.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0x00061537, 0x99061537, 0xF2061537}));
        FrameLayout.LayoutParams fp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        f.addView(fade, fp);

        LinearLayout foot = new LinearLayout(a);
        foot.setOrientation(LinearLayout.VERTICAL);
        foot.setPadding(Ui.dp(a, 12), 0, Ui.dp(a, 10), Ui.dp(a, 10));
        TextView name = Ui.text(a, g.name, 16, R.color.bn_text, 800);
        name.setMaxLines(2);
        name.setEllipsize(TextUtils.TruncateAt.END);
        name.setShadowLayer(Ui.dp(a, 3), 0, 0, 0xCC000000);
        foot.addView(name);
        LinearLayout meta = Ui.row(a);
        meta.setGravity(Gravity.CENTER_VERTICAL);
        meta.addView(ValkryieHome.icon(a, "controller", 0xFFC7D3EE, 18));
        TextView ver = Ui.text(a, "", 13, R.color.bn_text_2, 600);
        ver.setPadding(Ui.dp(a, 8), 0, Ui.dp(a, 6), 0);
        ver.setSingleLine(true);
        meta.addView(ver, Ui.weight());
        meta.addView(statePill(a, state(g)));
        LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mp.topMargin = Ui.dp(a, 4);
        foot.addView(meta, mp);
        f.addView(foot, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM));
        GameMeta.load(new File(g.gameDir), m -> { if (m.version != null) ver.setText("v" + m.version); });

        ImageView handle = (ImageView) ValkryieHome.icon(a, "menu", 0xFFE3EAFA, 18);
        handle.setPadding(Ui.dp(a, 6), Ui.dp(a, 6), Ui.dp(a, 6), Ui.dp(a, 6));
        handle.setBackground(Ui.round(0x66061537, Ui.dp(a, 15), 0, 0));
        ValkryieHome.tappable(handle, g.name + ": manage", v -> a.manageFromHome(g));
        FrameLayout.LayoutParams hp = new FrameLayout.LayoutParams(Ui.dp(a, 30), Ui.dp(a, 30), Gravity.TOP | Gravity.END);
        hp.topMargin = Ui.dp(a, 8);
        hp.setMarginEnd(Ui.dp(a, 8));
        f.addView(handle, hp);

        View ring = new View(a);   // the blue edge: on the game played last, and on any card a controller is on
        android.graphics.drawable.StateListDrawable s = new android.graphics.drawable.StateListDrawable();
        s.addState(new int[]{android.R.attr.state_focused}, Ui.round(0x00000000, r, 0xFFFFFFFF, Ui.dp(a, 2)));
        s.addState(new int[]{}, Ui.round(0x00000000, r, first ? 0xFF2F7BFF : 0x332F7BFF, Ui.dp(a, first ? 2 : 1)));
        ring.setBackground(s);
        ring.setDuplicateParentStateEnabled(true);
        f.addView(ring, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        ValkryieHome.tappable(f, g.name, v -> a.gameSettings(g));
        f.setOnLongClickListener(v -> { a.manageFromHome(g); return true; });
        f.addOnLayoutChangeListener((v, l, t, rr, bb, ol, ot, or, ob) -> {   // the mockup's card: a little wider than tall
            int want = Math.round((rr - l) * 0.76f);
            if (v.getLayoutParams().height != want) { v.getLayoutParams().height = want; v.post(v::requestLayout); }
        });
        return f;
    }

    /** List view: one row per game: its small cover, name, version and state */
    private static View row(MainActivity a, Game g) {
        LinearLayout r = ValkryieHome.panel(a);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.addView(ValkryieHome.cover(a, g, 52), new LinearLayout.LayoutParams(Ui.dp(a, 52), Ui.dp(a, 52)));
        LinearLayout w = new LinearLayout(a);
        w.setOrientation(LinearLayout.VERTICAL);
        w.setPadding(Ui.dp(a, 14), 0, Ui.dp(a, 10), 0);
        TextView name = Ui.text(a, g.name, 16, R.color.bn_text, 800);
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.END);
        w.addView(name);
        TextView ver = Ui.text(a, g.titleId, 13, R.color.bn_text_2, 500);
        w.addView(ver);
        GameMeta.load(new File(g.gameDir), m -> { if (m.version != null) ver.setText("v" + m.version + "  ·  " + g.titleId); });
        r.addView(w, Ui.weight());
        r.addView(statePill(a, state(g)));
        ImageView handle = (ImageView) ValkryieHome.icon(a, "menu", 0xFFE3EAFA, 20);
        ValkryieHome.tappable(handle, g.name + ": manage", v -> a.manageFromHome(g));
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(Ui.dp(a, 20), Ui.dp(a, 20));
        hp.setMarginStart(Ui.dp(a, 14));
        r.addView(handle, hp);
        ValkryieHome.tappable(r, g.name, v -> a.gameSettings(g));
        return r;
    }

    private static TextView statePill(Context c, String[] st) {
        android.text.SpannableStringBuilder s = new android.text.SpannableStringBuilder("●  " + st[0]);
        s.setSpan(new android.text.style.ForegroundColorSpan(android.graphics.Color.parseColor(st[1])), 0, 1, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        TextView t = Ui.text(c, s, 12, R.color.bn_text, 600);
        t.setTextColor(android.graphics.Color.parseColor(st[1]));
        t.setText(s);
        t.setSingleLine(true);
        t.setPadding(Ui.dp(c, 10), Ui.dp(c, 4), Ui.dp(c, 10), Ui.dp(c, 4));
        t.setBackground(Ui.round(0xCC061537, Ui.dp(c, 12), 0xFF1E3D78, Ui.dp(c, 1)));
        return t;
    }

    // ---- The header's parts ----

    private static EditText searchField(MainActivity a, Runnable redraw) {
        EditText e = new EditText(a);
        e.setHint("Search games...");
        e.setText(query);
        e.setSingleLine(true);
        e.setTextSize(15);
        e.setTextColor(Ui.col(a, R.color.bn_text));
        e.setHintTextColor(Ui.col(a, R.color.bn_text_2));
        e.setBackground(null);
        e.setPadding(Ui.dp(a, 12), 0, 0, 0);
        e.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        e.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int af) { }
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) { }
            @Override public void afterTextChanged(Editable s) { query = s.toString(); redraw.run(); }
        });
        return e;
    }

    private static View searchWrap(Context c, EditText e) {
        LinearLayout s = Ui.row(c);
        s.setGravity(Gravity.CENTER_VERTICAL);
        s.setPadding(Ui.dp(c, 16), 0, Ui.dp(c, 12), 0);
        s.setBackground(Ui.round(0xB3061537, Ui.dp(c, 23), 0xFF22427F, Ui.dp(c, 1)));
        s.addView(ValkryieHome.icon(c, "search", 0xFFC7D3EE, 22));
        s.addView(e, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1));
        return s;
    }

    /** Grid / List: two icons in one rounded box, the chosen one on the logo's blue */
    private static View viewSwitch(MainActivity a, Runnable[] redraw) {
        LinearLayout box = Ui.row(a);
        box.setPadding(Ui.dp(a, 4), Ui.dp(a, 4), Ui.dp(a, 4), Ui.dp(a, 4));
        box.setBackground(Ui.round(0xB3061537, Ui.dp(a, 23), 0xFF22427F, Ui.dp(a, 1)));
        ImageView grid = (ImageView) ValkryieHome.icon(a, "view_covers", 0xFFFFFFFF, 22), rows = (ImageView) ValkryieHome.icon(a, "list", 0xFFFFFFFF, 22);
        for (ImageView v : new ImageView[]{grid, rows}) v.setPadding(Ui.dp(a, 12), Ui.dp(a, 8), Ui.dp(a, 12), Ui.dp(a, 8));
        Runnable look = () -> {
            boolean l = list(a);
            grid.setBackground(l ? null : Ui.round(0xFF1766FC, Ui.dp(a, 19), 0, 0));
            rows.setBackground(l ? Ui.round(0xFF1766FC, Ui.dp(a, 19), 0, 0) : null);
        };
        look.run();
        ValkryieHome.tappable(grid, "Grid", v -> { put(a, "valkryie_lib_list", false); look.run(); redraw[0].run(); });
        ValkryieHome.tappable(rows, "List", v -> { put(a, "valkryie_lib_list", true); look.run(); redraw[0].run(); });
        box.addView(grid, new LinearLayout.LayoutParams(Ui.dp(a, 48), ViewGroup.LayoutParams.MATCH_PARENT));
        box.addView(rows, new LinearLayout.LayoutParams(Ui.dp(a, 48), ViewGroup.LayoutParams.MATCH_PARENT));
        return box;
    }

    private static TextView sortBox(MainActivity a, Runnable[] redraw) {
        TextView t = Ui.text(a, SORTS[sort(a)], 15, R.color.bn_text, 600);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setPadding(Ui.dp(a, 16), 0, Ui.dp(a, 14), 0);
        t.setCompoundDrawablesRelative(null, null, ValkryieHome.tintedDrawable(a, a.getDrawable(R.drawable.ic_chevron_down_vk), 0xFFC7D3EE, 18), null);
        t.setCompoundDrawablePadding(Ui.dp(a, 12));
        ValkryieHome.focusBg(a, t, 0xB3061537, Ui.dp(a, 23), 0xFF22427F);
        ValkryieHome.tappable(t, "Sort by", v -> {
            android.widget.PopupMenu p = new android.widget.PopupMenu(a, v);
            for (int i = 0; i < SORTS.length; i++) p.getMenu().add(0, i, i, SORTS[i]);
            p.setOnMenuItemClickListener(it -> { put(a, "valkryie_lib_sort", it.getItemId()); t.setText(SORTS[it.getItemId()]); redraw[0].run(); return true; });
            p.show();
        });
        return t;
    }

    private static TextView filterChip(Context c, String iconName, String label, boolean on) {
        TextView t = Ui.text(c, label, 15, R.color.bn_text, 600);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setPadding(Ui.dp(c, 16), 0, Ui.dp(c, 20), 0);
        t.setTag(iconName);
        t.setFocusable(true);
        t.setClickable(true);
        chipLook(c, t, on);
        return t;
    }

    private static void chipLook(Context c, TextView t, boolean on) {
        t.setCompoundDrawablesRelative(ValkryieHome.tintedDrawable(c, dev.peanuts.ui.Icons.get(c, (String) t.getTag(), dev.peanuts.ui.Icons.Ink.NORMAL), 0xFFFFFFFF, 20), null, null, null);
        t.setCompoundDrawablePadding(Ui.dp(c, 10));
        if (on) {
            GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{0xFF1E6BFF, 0xFF0C55E2});
            g.setCornerRadius(Ui.dp(c, 22));
            t.setBackground(g);
        } else ValkryieHome.focusBg(c, t, 0xB3061537, Ui.dp(c, 22), 0xFF22427F);
        t.setSelected(on);
    }

    private static LinearLayout.LayoutParams marginStart(Context c, int dp, int w, int hDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, Ui.dp(c, hDp));
        p.setMarginStart(Ui.dp(c, dp));
        return p;
    }

    // ---- The storage strip ----

    static View storageBar(MainActivity a, List<Game> games) {
        LinearLayout bar = Ui.row(a);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(Ui.dp(a, 18), Ui.dp(a, 10), Ui.dp(a, 12), Ui.dp(a, 10));
        bar.setBackground(ValkryieHome.panelBg(a, 20));
        long total = -1, free = -1;
        try { StatFs s = new StatFs(a.getFilesDir().getPath()); total = s.getTotalBytes(); free = s.getAvailableBytes(); } catch (IllegalArgumentException e) { /* not known */ }
        bar.addView(ValkryieHome.icon(a, "storage", 0xFFC7D3EE, 28));
        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(Ui.dp(a, 14), 0, Ui.dp(a, 14), 0);
        LinearLayout top = Ui.row(a);
        top.addView(Ui.text(a, "Storage", 15, R.color.bn_text, 600));
        TextView used = Ui.text(a, total <= 0 ? "not known" : ValkryieStatus.gib(total - free) + " / " + ValkryieStatus.gib(total), 15, R.color.bn_text, 600);
        used.setPadding(Ui.dp(a, 24), 0, 0, 0);
        top.addView(used);
        col.addView(top);
        if (total > 0) {
            ProgressBar p = new ProgressBar(a, null, android.R.attr.progressBarStyleHorizontal);
            p.setMax(1000);
            p.setProgress((int) ((total - free) * 1000 / total));
            p.setProgressTintList(android.content.res.ColorStateList.valueOf(0xFF1E6BFF));
            p.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF13306B));
            LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(a, 6));
            pp.topMargin = Ui.dp(a, 6);
            col.addView(p, pp);
        }
        bar.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.2f));
        bar.addView(ValkryieHome.divider(a), new LinearLayout.LayoutParams(Ui.dp(a, 1), Ui.dp(a, 30)));
        int ready = 0;
        for (Game g : games) if (built(g)) ready++;
        LinearLayout counts = Ui.row(a);
        counts.setGravity(Gravity.CENTER_VERTICAL);
        counts.setPadding(Ui.dp(a, 18), 0, 0, 0);
        counts.addView(ValkryieHome.icon(a, "gauge", 0xFF5AA0FF, 22));
        TextView n = Ui.text(a, "Games: " + games.size(), 15, R.color.bn_text, 600);
        n.setPadding(Ui.dp(a, 10), 0, Ui.dp(a, 24), 0);
        counts.addView(n);
        counts.addView(Ui.text(a, "Built: " + ready, 15, R.color.bn_text, 600));
        bar.addView(counts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView clear = Ui.text(a, "Clear Cache", 14, R.color.bn_text, 600);
        clear.setGravity(Gravity.CENTER_VERTICAL);
        clear.setPadding(Ui.dp(a, 14), 0, Ui.dp(a, 16), 0);
        clear.setCompoundDrawablesRelative(ValkryieHome.tintedDrawable(a, dev.peanuts.ui.Icons.get(a, "trash", dev.peanuts.ui.Icons.Ink.NORMAL), 0xFFE3EAFA, 18), null, null, null);
        clear.setCompoundDrawablePadding(Ui.dp(a, 8));
        ValkryieHome.focusBg(a, clear, 0xFF13306B, Ui.dp(a, 14), 0xFF22427F);
        ValkryieHome.tappable(clear, "Clear Cache", v -> clearCache(a));
        bar.addView(clear, marginStart(a, 10, ViewGroup.LayoutParams.WRAP_CONTENT, 40));
        ImageView up = (ImageView) ValkryieHome.icon(a, "save_up", 0xFFE3EAFA, 20);
        up.setPadding(Ui.dp(a, 10), Ui.dp(a, 10), Ui.dp(a, 10), Ui.dp(a, 10));
        ValkryieHome.focusBg(a, up, 0xFF13306B, Ui.dp(a, 14), 0xFF22427F);
        ValkryieHome.tappable(up, "Back to top", v -> {
            View p = bar;
            while (p.getParent() instanceof View && !(p instanceof android.widget.ScrollView)) p = (View) p.getParent();
            if (p instanceof android.widget.ScrollView) ((android.widget.ScrollView) p).smoothScrollTo(0, 0);
        });
        bar.addView(up, marginStart(a, 8, Ui.dp(a, 40), 40));
        return bar;
    }

    /** Clear Cache: the app's cache folder only (temporary files Android may also clear), after saying how much; games, builds, shaders and saves are not in it */
    private static void clearCache(MainActivity a) {
        File dir = a.getCacheDir();
        long size = StorageScan.size(dir);
        String s = size >= (1L << 20) ? (size >> 20) + " MB" : (size >> 10) + " KB";
        new android.app.AlertDialog.Builder(a)
                .setTitle("Clear cache?")
                .setMessage("Deletes " + s + " of temporary files in the app's cache folder. Your games, builds, shaders and saves are kept.")
                .setPositiveButton("Clear", (d, w) -> {
                    File[] fs = dir.listFiles();
                    if (fs != null) for (File f : fs) delete(f);
                    android.widget.Toast.makeText(a, "Cache cleared", android.widget.Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private static void delete(File f) {
        if (f.isDirectory() && !java.nio.file.Files.isSymbolicLink(f.toPath())) { File[] k = f.listFiles(); if (k != null) for (File x : k) delete(x); }
        //noinspection ResultOfMethodCallIgnored
        f.delete();
    }
}
