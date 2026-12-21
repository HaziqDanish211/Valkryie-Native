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
 * VALKRYIE: Console Home (Settings › App › Console Home): a full-screen, landscape Home for a controller, in Valkryie's own look. A row of large covers (favourites,
 * then the last played: ConsoleNav.ORDER), the chosen game's name, state and play time under it, the clock and battery above, and buttons for the Mali
 * Compatibility Center, Miis, Settings and leaving. The D-pad moves, A plays, X opens the game's page, Y marks a favourite, Start opens Settings, B leaves
 * (ConsoleNav.action); touch works too (a tap chooses, a tap on the chosen cover plays).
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

    private static final int BG = 0xFF0A1424, CARD = 0xFF13233B, TEXT = 0xFFF2F6FC, TEXT2 = 0xFF9DB0C8;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final List<Game> games = new ArrayList<>();
    private final List<FrameLayout> tiles = new ArrayList<>();
    private final Map<String, String> states = new HashMap<>();
    private HorizontalScrollView scroller;
    private TextView title, line, battery, hint;
    private int accent, at;

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        accent = Ui.col(this, R.color.bn_accent);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(BG);
        setContentView(root);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, 28);
        page.setPadding(pad, Ui.dp(this, 18), pad, Ui.dp(this, 14));
        root.addView(page, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // the top bar: the app's name left, the clock and the battery right
        LinearLayout top = Ui.row(this);
        TextView name = text("Valkryie Native", 18, TEXT, true);
        top.addView(name, Ui.weight());
        TextClock clock = new TextClock(this);
        clock.setFormat12Hour("h:mm a");
        clock.setFormat24Hour("HH:mm");
        clock.setTextColor(TEXT);
        clock.setTextSize(18);
        top.addView(clock);
        battery = text("", 16, TEXT2, false);
        battery.setPadding(Ui.dp(this, 18), 0, 0, 0);
        top.addView(battery);
        page.addView(top);

        // the row of covers
        scroller = new HorizontalScrollView(this);
        scroller.setHorizontalScrollBarEnabled(false);
        scroller.setClipToPadding(false);
        scroller.setFocusable(false);
        LinearLayout row = Ui.row(this);
        row.setPadding(Ui.dp(this, 6), Ui.dp(this, 14), Ui.dp(this, 6), Ui.dp(this, 14));
        scroller.addView(row);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        sp.topMargin = Ui.dp(this, 8);
        page.addView(scroller, sp);

        // the chosen game
        title = text("", 22, TEXT, true);
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.END);
        page.addView(title);
        line = text("", 14, TEXT2, false);
        line.setSingleLine(true);
        line.setEllipsize(TextUtils.TruncateAt.END);
        page.addView(line);

        // the buttons and the controls hint
        LinearLayout bottom = Ui.row(this);
        bottom.setPadding(0, Ui.dp(this, 12), 0, 0);
        bottom.addView(button("Mali Center", v -> CompatCenterActivity.open(this)));
        bottom.addView(button("Miis", v -> startActivity(new Intent().setClassName(getPackageName(), "dev.peanuts.mii.MiiActivity"))));
        bottom.addView(button("Settings", v -> done(SETTINGS, null)));
        bottom.addView(button("Leave", v -> done(EXIT, null)));
        hint = text("Ⓐ Play   Ⓧ Game page   Ⓨ Favourite   Ⓑ Leave", 13, TEXT2, false);
        hint.setGravity(Gravity.END);
        bottom.addView(hint, Ui.weight());
        page.addView(bottom);

        load(row);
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

    /** The library as Home has it, in Console Home's order; each cover and state is read off the UI thread */
    private void load(LinearLayout row) {
        List<Game> all = Game.load(this);
        List<ConsoleNav.Item> items = new ArrayList<>();
        Map<String, Game> byKey = new HashMap<>();
        for (Game g : all) {
            String k = Game.key(g);
            byKey.put(k, g);
            items.add(new ConsoleNav.Item(k, g.name, g.used, dev.peanuts.PeanutsPrefs.favourite(this, g.titleId)));
        }
        games.clear();
        for (ConsoleNav.Item i : ConsoleNav.ordered(items)) games.add(byKey.get(i.titleId));
        int size = Ui.dp(this, 168);
        for (int i = 0; i < games.size(); i++) {
            Game g = games.get(i);
            FrameLayout t = new FrameLayout(this);
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(CARD);
            bg.setCornerRadius(Ui.dp(this, 18));
            t.setBackground(bg);
            t.setClipToOutline(true);
            ImageView cover = new ImageView(this);
            cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
            t.addView(cover, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            TextView initial = text(g.name.isEmpty() ? "?" : g.name.substring(0, 1), 56, TEXT2, true);   // until (or without) a cover
            initial.setGravity(Gravity.CENTER);
            t.addView(initial, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            t.setContentDescription(g.name);
            final int index = i;
            t.setOnClickListener(v -> { if (at == index) act(ConsoleNav.PLAY); else select(index); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
            lp.setMarginEnd(Ui.dp(this, 18));
            row.addView(t, lp);
            tiles.add(t);
            cover(g, cover, initial);
        }
        if (games.isEmpty()) {
            title.setText("No games yet");
            line.setText("Add a game on Home first (Leave, then Add game).");
            return;
        }
        new Thread(() -> {   // Ready or not: Game.ready reads the pack
            for (Game g : new ArrayList<>(games)) {
                String s = Profile.of(g.titleId) == null ? getString(R.string.not_supported_yet) : Game.ready(g) ? "Ready" : "Needs preparing: open its page (Ⓧ)";
                synchronized (states) { states.put(Game.key(g), s); }
            }
            ui.post(() -> { if (!isFinishing()) select(at); });
        }, "console-states").start();
        select(0);
    }

    /** The game's own cover as Home shows it: a picture the player set, else the icon Home keeps, else the one in the game's control data */
    private void cover(Game g, ImageView into, TextView initial) {
        new Thread(() -> {
            String id = g.titleId.toUpperCase(java.util.Locale.ROOT);
            File own = new File(new File(new File(getFilesDir(), "peanuts-pictures"), id), "game-cover.png");
            File kept = new File(dev.peanuts.PeanutsPrefs.iconsDir(this), id + ".png");
            Bitmap b = own.isFile() ? BitmapFactory.decodeFile(own.getPath()) : kept.isFile() ? BitmapFactory.decodeFile(kept.getPath()) : null;
            if (b != null) { Bitmap fb = b; ui.post(() -> { into.setImageBitmap(fb); initial.setVisibility(View.GONE); }); return; }
            ui.post(() -> GameMeta.loadControl(new File(g.gameDir), Edition.control(this, g), m -> {
                if (m.icon != null && !isFinishing()) { into.setImageBitmap(m.icon); initial.setVisibility(View.GONE); }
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
            fg.setCornerRadius(Ui.dp(this, 18));
            fg.setColor(Color.TRANSPARENT);
            if (on) fg.setStroke(Ui.dp(this, 4), accent);
            t.setForeground(fg);
            t.animate().scaleX(on ? 1.08f : 1f).scaleY(on ? 1.08f : 1f).setDuration(120).start();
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
                select(at);   // the star now; the order changes the next time Console Home opens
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
        battery.setText(l < 0 || s <= 0 ? "" : (charging ? "⚡" : "🔋") + " " + (l * 100 / s) + "%");
    }

    private void immersive() {
        WindowInsetsController c = getWindow().getInsetsController();
        if (c == null) return;
        c.hide(WindowInsets.Type.systemBars());
        c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
    }

    private TextView text(String s, float sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(t.getTypeface(), android.graphics.Typeface.BOLD);
        return t;
    }

    private View button(String label, View.OnClickListener l) {
        TextView b = text(label, 15, TEXT, true);
        b.setGravity(Gravity.CENTER);
        int h = Ui.dp(this, 18), v = Ui.dp(this, 10);
        b.setPadding(h, v, h, v);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(CARD);
        bg.setCornerRadius(Ui.dp(this, 999));
        b.setBackground(bg);
        b.setOnClickListener(l);
        b.setFocusable(false);   // the D-pad moves the covers; the buttons are for touch (Start and B do Settings and Leave)
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMarginEnd(Ui.dp(this, 10));
        b.setLayoutParams(lp);
        return b;
    }
}
