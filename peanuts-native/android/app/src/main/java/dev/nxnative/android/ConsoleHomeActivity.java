package dev.nxnative.android;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.BatteryManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextClock;
import android.widget.TextView;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * VALKRYIE: Console Home (Settings › App › Console Home): a full-screen, landscape Home for a controller. Its layout follows a console UI concept the user picked
 * (a fan design by Matthew Rancatore, seen on Pinterest): a soft gradient behind a frosted glass panel that holds a header (All games or Favourites, the count),
 * a row of rounded covers with the chosen one framed in white and the last played marked "Playing", the chosen game's name, and the button hints; under it a pill
 * of round coloured buttons. Valkryie's own colours (the logo's blues into violet) and icons drawn for this app; no picture or asset of the concept is used.
 * The D-pad moves, A plays, X opens the game's page, Y marks a favourite, Select shows the favourites only, Start opens Settings, B leaves (ConsoleNav.action);
 * touch works too (a tap chooses, a tap on the chosen cover plays).
 * It starts nothing itself: it hands its choice back to MainActivity (RESULT_OK with EXTRA_ACTION and EXTRA_KEY), which plays through its own launch, with every
 * check Home's Play has. It reads the same library (Game.load), covers and favourites as Home.
 */
public final class ConsoleHomeActivity extends Activity {
    static final int REQUEST = 0x7c01;
    static final String EXTRA_ACTION = "console_action", EXTRA_KEY = "console_game";
    static final String PLAY = "play", PAGE = "page", SETTINGS = "settings", EXIT = "exit";
    private static final String START_KEY = "console_start";

    /** Settings › App › Start in Console Home: Home opens Console Home at the start and after a game */
    static boolean atStart(Context c) { return Prefs.of(c).getBoolean(START_KEY, false); }
    static void atStart(Context c, boolean on) { Prefs.of(c).edit().putBoolean(START_KEY, on).apply(); }

    // The look: a gradient of the logo's blues into violet and a warm corner, white glass over it
    private static final int[] GRADIENT = {0xFF1E3A8A, 0xFF4F46E5, 0xFF8B5CF6, 0xFFDB7AA8};
    private static final int GLASS = 0x33FFFFFF, GLASS_EDGE = 0x55FFFFFF, TEXT = 0xFFFFFFFF, TEXT2 = 0xCCFFFFFF, SHADE = 0x33000000;
    private static final int[] DOCK = {0xFF34C77B, 0xFFEF5A5A, 0xFFF2B630, 0xFF3BA3F5, 0xFFB9C2D0, 0xFFF08A4B};   // Miis, Mali Center, Favourites, Settings, (spare), Leave

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final List<Game> all = new ArrayList<>();
    private final List<Game> games = new ArrayList<>();
    private final List<FrameLayout> tiles = new ArrayList<>();
    private final Map<String, String> states = new HashMap<>();
    private final Map<String, Bitmap> covers = new HashMap<>();
    private HorizontalScrollView scroller;
    private LinearLayout row;
    private TextView title, line, battery, header, count;
    private ImageView favButton;
    private boolean favouritesOnly;
    private String lastPlayed;
    private int at, tileSize;

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        FrameLayout root = new FrameLayout(this);
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TL_BR, GRADIENT);
        root.setBackground(bg);
        setContentView(root);
        int hDp = Math.round(getResources().getDisplayMetrics().heightPixels / getResources().getDisplayMetrics().density);
        hDp = Math.min(hDp, Math.round(getResources().getDisplayMetrics().widthPixels / getResources().getDisplayMetrics().density));   // landscape: the short side
        tileSize = Ui.dp(this, Math.max(92, Math.min(150, hDp - 230)));   // the covers take what the bars leave

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setGravity(Gravity.CENTER_HORIZONTAL);
        int side = Ui.dp(this, 26);
        page.setPadding(side, Ui.dp(this, 12), side, Ui.dp(this, 12));
        root.addView(page, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // the status line: the app's mark left; the clock and the battery right
        LinearLayout top = Ui.row(this);
        ImageView mark = new ImageView(this);
        mark.setImageDrawable(getApplicationInfo().loadIcon(getPackageManager()));
        top.addView(mark, new LinearLayout.LayoutParams(Ui.dp(this, 22), Ui.dp(this, 22)));
        top.addView(new View(this), Ui.weight());
        TextClock clock = new TextClock(this);
        clock.setFormat12Hour("h:mm a");
        clock.setFormat24Hour("HH:mm");
        clock.setTextColor(TEXT);
        clock.setTextSize(13);
        top.addView(clock);
        battery = text("", 13, TEXT, false);
        battery.setPadding(Ui.dp(this, 12), 0, 0, 0);
        top.addView(battery);
        page.addView(top, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // the glass panel
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackground(glass(Ui.dp(this, 22)));
        int pp = Ui.dp(this, 14);
        panel.setPadding(pp, Ui.dp(this, 10), pp, Ui.dp(this, 10));
        LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        pl.topMargin = Ui.dp(this, 8);
        page.addView(panel, pl);

        LinearLayout head = Ui.row(this);
        header = text("▦  All games", 14, TEXT, true);
        header.setOnClickListener(v -> act(ConsoleNav.FILTER));
        head.addView(header, Ui.weight());
        count = text("", 13, TEXT2, false);
        head.addView(count);
        panel.addView(head);

        scroller = new HorizontalScrollView(this);
        scroller.setHorizontalScrollBarEnabled(false);
        scroller.setClipToPadding(false);
        scroller.setClipChildren(false);
        scroller.setFocusable(false);
        row = Ui.row(this);
        row.setClipChildren(false);
        int rp = Math.round(tileSize * 0.06f) + Ui.dp(this, 2);   // room for the chosen cover's growth
        row.setPadding(rp, rp, rp, rp);
        scroller.addView(row);
        panel.addView(scroller, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        title = text("", 19, TEXT, true);
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.END);
        panel.addView(title);
        line = text("", 12, TEXT2, false);
        line.setSingleLine(true);
        line.setEllipsize(TextUtils.TruncateAt.END);
        panel.addView(line);

        View rule = new View(this);   // the hairline over the hints
        rule.setBackgroundColor(GLASS_EDGE);
        LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 1));
        rl.topMargin = Ui.dp(this, 6);
        rl.bottomMargin = Ui.dp(this, 5);
        panel.addView(rule, rl);
        LinearLayout hints = Ui.row(this);
        hints.addView(text("Ⓧ Game page   Ⓨ Favourite", 11, TEXT2, false), Ui.weight());
        hints.addView(text("Ⓐ Play   Ⓑ Leave", 11, TEXT2, false));
        panel.addView(hints);

        // the dock: a glass pill of round buttons
        LinearLayout dock = Ui.row(this);
        dock.setBackground(glass(Ui.dp(this, 999)));
        int dp = Ui.dp(this, 7);
        dock.setPadding(Ui.dp(this, 10), dp, Ui.dp(this, 10), dp);
        dock.addView(round(R.drawable.ic_person, DOCK[0], "Miis", v -> startActivity(new Intent().setClassName(getPackageName(), "dev.peanuts.mii.MiiActivity"))));
        dock.addView(round(R.drawable.ic_gpu, DOCK[1], "Mali Compatibility Center", v -> CompatCenterActivity.open(this)));
        favButton = round(R.drawable.ic_star, DOCK[2], "Favourites only", v -> act(ConsoleNav.FILTER));
        dock.addView(favButton);
        dock.addView(round(R.drawable.ic_settings, DOCK[3], "Settings", v -> done(SETTINGS, null)));
        dock.addView(round(R.drawable.ic_power, DOCK[5], "Leave", v -> done(EXIT, null)));
        LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dl.topMargin = Ui.dp(this, 10);
        page.addView(dock, dl);

        load();
    }

    @Override protected void onResume() {
        super.onResume();
        immersive();
        battery();
        ui.postDelayed(batteryTick, 30_000);
    }

    @Override protected void onPause() {
        super.onPause();
        ui.removeCallbacks(batteryTick);
    }

    private final Runnable batteryTick = new Runnable() {
        @Override public void run() { battery(); ui.postDelayed(this, 30_000); }
    };

    /** The library as Home has it, in Console Home's order; the states (Ready or not) are read off the UI thread */
    private void load() {
        all.clear();
        all.addAll(Game.load(this));
        long newest = 0;
        for (Game g : all) if (g.used > newest) { newest = g.used; lastPlayed = Game.key(g); }
        fill();
        if (all.isEmpty()) return;
        new Thread(() -> {   // Ready or not: Game.ready reads the pack
            for (Game g : new ArrayList<>(all)) {
                String s = Profile.of(g.titleId) == null ? getString(R.string.not_supported_yet) : Game.ready(g) ? "Ready" : "Needs preparing: Ⓧ opens its page";
                synchronized (states) { states.put(Game.key(g), s); }
            }
            ui.post(() -> { if (!isFinishing()) select(at); });
        }, "console-states").start();
    }

    /** The row for the filter now: all games or the favourites (ConsoleNav.filtered), each a cover tile */
    private void fill() {
        List<ConsoleNav.Item> items = new ArrayList<>();
        Map<String, Game> byKey = new HashMap<>();
        for (Game g : all) {
            String k = Game.key(g);
            byKey.put(k, g);
            items.add(new ConsoleNav.Item(k, g.name, g.used, dev.peanuts.PeanutsPrefs.favourite(this, g.titleId)));
        }
        List<ConsoleNav.Item> ordered = ConsoleNav.ordered(items), shown = ConsoleNav.filtered(ordered, favouritesOnly);
        boolean favs = favouritesOnly && shown != ordered;
        games.clear();
        for (ConsoleNav.Item i : shown) games.add(byKey.get(i.titleId));
        header.setText(favs ? "★  Favourites" : "▦  All games");
        count.setText(all.isEmpty() ? "" : games.size() + (games.size() == 1 ? " game" : " games"));
        favButton.setAlpha(favs ? 1f : 0.75f);
        row.removeAllViews();
        tiles.clear();
        for (int i = 0; i < games.size(); i++) row.addView(tile(games.get(i), i));
        if (games.isEmpty()) {
            title.setText("No games yet");
            line.setText("Add a game on Home first: Ⓑ Leave, then Add game.");
            return;
        }
        select(0);
    }

    private View tile(Game g, int index) {
        FrameLayout t = new FrameLayout(this);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(SHADE);
        bg.setCornerRadius(Ui.dp(this, 14));
        t.setBackground(bg);
        t.setClipToOutline(true);
        t.setElevation(Ui.dp(this, 3));
        ImageView cover = new ImageView(this);
        cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
        t.addView(cover, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        TextView initial = text(g.name.isEmpty() ? "?" : g.name.substring(0, 1), 40, TEXT2, true);   // until (or without) a cover
        initial.setGravity(Gravity.CENTER);
        t.addView(initial, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        if (Game.key(g).equals(lastPlayed)) {   // the last played: a small pill on top, as the concept's "Playing"
            TextView p = text("Last played", 9, TEXT, true);
            GradientDrawable pb = new GradientDrawable();
            pb.setColor(0x99000000);
            pb.setCornerRadius(Ui.dp(this, 999));
            p.setBackground(pb);
            p.setPadding(Ui.dp(this, 7), Ui.dp(this, 2), Ui.dp(this, 7), Ui.dp(this, 2));
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
            lp.topMargin = Ui.dp(this, 6);
            t.addView(p, lp);
        }
        t.setContentDescription(g.name);
        t.setOnClickListener(v -> { if (at == index) act(ConsoleNav.PLAY); else select(index); });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(tileSize, tileSize);
        lp.setMarginEnd(Ui.dp(this, 12));
        t.setLayoutParams(lp);
        tiles.add(t);
        cover(g, cover, initial);
        return t;
    }

    /** The game's own cover as Home shows it: a picture the player set, else the icon Home keeps, else the one in the game's control data. Kept for the next fill */
    private void cover(Game g, ImageView into, TextView initial) {
        String k = Game.key(g);
        Bitmap have = covers.get(k);
        if (have != null) { into.setImageBitmap(have); initial.setVisibility(View.GONE); return; }
        new Thread(() -> {
            String id = g.titleId.toUpperCase(java.util.Locale.ROOT);
            File own = new File(new File(new File(getFilesDir(), "peanuts-pictures"), id), "game-cover.png");
            File kept = new File(dev.peanuts.PeanutsPrefs.iconsDir(this), id + ".png");
            Bitmap b = own.isFile() ? BitmapFactory.decodeFile(own.getPath()) : kept.isFile() ? BitmapFactory.decodeFile(kept.getPath()) : null;
            if (b != null) { Bitmap fb = b; ui.post(() -> { covers.put(k, fb); into.setImageBitmap(fb); initial.setVisibility(View.GONE); }); return; }
            ui.post(() -> GameMeta.loadControl(new File(g.gameDir), Edition.control(this, g), m -> {
                if (m.icon != null && !isFinishing()) { covers.put(k, m.icon); into.setImageBitmap(m.icon); initial.setVisibility(View.GONE); }
            }));
        }, "console-cover").start();
    }

    private void select(int i) {
        if (games.isEmpty()) return;
        at = ConsoleNav.move(i, ConsoleNav.NONE, games.size());
        for (int k = 0; k < tiles.size(); k++) {
            FrameLayout t = tiles.get(k);
            boolean on = k == at;
            GradientDrawable fg = new GradientDrawable();
            fg.setCornerRadius(Ui.dp(this, 14));
            fg.setColor(Color.TRANSPARENT);
            if (on) fg.setStroke(Ui.dp(this, 3), Color.WHITE);
            t.setForeground(fg);
            t.setElevation(Ui.dp(this, on ? 10 : 3));
            t.animate().scaleX(on ? 1.06f : 1f).scaleY(on ? 1.06f : 1f).setDuration(120).start();
        }
        Game g = games.get(at);
        boolean fav = dev.peanuts.PeanutsPrefs.favourite(this, g.titleId);
        title.setText((fav ? "★ " : "") + g.name);
        String st;
        synchronized (states) { st = states.get(Game.key(g)); }
        CharSequence played = dev.peanuts.launch.PlayTime.line(this, g.titleId);
        line.setText((st == null ? "Checking…" : st) + (played == null || played.length() == 0 ? "" : "   ·   " + played));
        View t = tiles.get(at);
        scroller.post(() -> scroller.smoothScrollTo(Math.max(0, t.getLeft() - (scroller.getWidth() - t.getWidth()) / 2), 0));
    }

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int a = ConsoleNav.action(e.getKeyCode());
        if (a == ConsoleNav.NONE) return super.dispatchKeyEvent(e);
        if (e.getAction() == KeyEvent.ACTION_DOWN) act(a);
        return true;
    }

    private void act(int a) {
        Game g = games.isEmpty() ? null : games.get(at);
        switch (a) {
            case ConsoleNav.LEFT: case ConsoleNav.RIGHT: case ConsoleNav.FIRST: case ConsoleNav.LAST:
                select(ConsoleNav.move(at, a, games.size()));
                break;
            case ConsoleNav.PLAY:
                if (g == null) break;
                String st;
                synchronized (states) { st = states.get(Game.key(g)); }
                done("Ready".equals(st) ? PLAY : PAGE, g);   // a game not ready opens its page, where Prepare is
                break;
            case ConsoleNav.PAGE: if (g != null) done(PAGE, g); break;
            case ConsoleNav.FAVOURITE:
                if (g == null) break;
                dev.peanuts.PeanutsPrefs.favourite(this, g.titleId, !dev.peanuts.PeanutsPrefs.favourite(this, g.titleId));
                select(at);   // the star now; the order changes at the next fill
                break;
            case ConsoleNav.FILTER:
                favouritesOnly = !favouritesOnly;
                fill();
                break;
            case ConsoleNav.SETTINGS: done(SETTINGS, null); break;
            case ConsoleNav.EXIT: done(EXIT, null); break;
            default: break;
        }
    }

    private void done(String action, Game g) {
        Intent r = new Intent().putExtra(EXTRA_ACTION, action);
        if (g != null) r.putExtra(EXTRA_KEY, Game.key(g));
        setResult(RESULT_OK, r);
        finish();
    }

    private void battery() {
        Intent b;
        try { b = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED)); } catch (RuntimeException e) { b = null; }   // the sticky broadcast: no receiver kept
        if (b == null) { battery.setText(""); return; }
        int l = b.getIntExtra(BatteryManager.EXTRA_LEVEL, -1), s = b.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
        boolean charging = b.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0;
        battery.setText(l < 0 || s <= 0 ? "" : (charging ? "⚡ " : "") + (l * 100 / s) + "%");
    }

    private void immersive() {
        WindowInsetsController c = getWindow().getInsetsController();
        if (c == null) return;
        c.hide(WindowInsets.Type.systemBars());
        c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
    }

    /** Frosted glass: a white tint with a light edge */
    private GradientDrawable glass(int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(GLASS);
        d.setCornerRadius(radius);
        d.setStroke(Ui.dp(this, 1), GLASS_EDGE);
        return d;
    }

    private TextView text(String s, float sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(t.getTypeface(), android.graphics.Typeface.BOLD);
        return t;
    }

    /** A round dock button: its colour, a white icon, a spoken name */
    private ImageView round(int icon, int color, String name, View.OnClickListener l) {
        ImageView b = new ImageView(this);
        b.setImageDrawable(Ui.icon(this, icon, android.R.color.white));
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.OVAL);
        bg.setColor(color);
        bg.setStroke(Ui.dp(this, 2), 0x66FFFFFF);
        b.setBackground(bg);
        int p = Ui.dp(this, 9);
        b.setPadding(p, p, p, p);
        b.setContentDescription(name);
        b.setOnClickListener(l);
        b.setFocusable(false);   // the D-pad moves the covers; the dock is for touch (Select, Start and B do its jobs)
        int s = Ui.dp(this, 42);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(s, s);
        lp.setMarginStart(Ui.dp(this, 5));
        lp.setMarginEnd(Ui.dp(this, 5));
        b.setLayoutParams(lp);
        return b;
    }
}
