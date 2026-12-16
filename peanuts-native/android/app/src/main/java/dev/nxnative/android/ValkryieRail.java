package dev.nxnative.android;

import android.app.Activity;
import android.graphics.drawable.Drawable;
import android.graphics.Insets;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.function.Consumer;

/**
 * VALKRYIE: the navigation rail on the left of every launcher page (the user's main-UI mockup): the logo, then Home, Library, Settings and About. Labels beside the
 * icons on a wide window, icons alone on a narrow one. MainActivity decides what each entry opens (Settings' Library and About are its sections)
 */
final class ValkryieRail {
    private ValkryieRail() {}

    enum Dest { HOME, LIBRARY, SETTINGS, ABOUT, NONE }

    /** The Settings section that shows (dev.peanuts.ui.SettingsPage), and a jump to one: the rail's Library and About */
    static String section() { return dev.peanuts.ui.SettingsPage.current(); }
    static void section(Activity a, String name) { dev.peanuts.ui.SettingsPage.go(a, name); }

    /** The rail's width without the display cutout's inset */
    static int widthDp(Activity a) { return labelled(a) ? 128 : 76; }
    private static boolean labelled(Activity a) { return a.getResources().getConfiguration().screenWidthDp >= 720; }

    /** The rail, in its own column (holder) left of the pages */
    static View add(Activity a, FrameLayout frame, Dest selected, Consumer<Dest> go) {
        LinearLayout rail = new LinearLayout(a);
        rail.setOrientation(LinearLayout.VERTICAL);
        rail.setGravity(Gravity.CENTER_HORIZONTAL);
        rail.setBackground(new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0xFF081C48, 0xFF020B26}));
        boolean wide = labelled(a);
        ImageView logo = new ImageView(a);
        logo.setImageResource(R.drawable.ic_valkryie_inapp);
        logo.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        int lpad = Ui.dp(a, 7);
        logo.setPadding(lpad, lpad, lpad, lpad);
        logo.setBackground(Ui.round(0xFF0B2152, Ui.dp(a, 14), Ui.col(a, R.color.bn_card_stroke), Ui.dp(a, 1)));   // the mockup's dark tile behind the V
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(a, 52), Ui.dp(a, 52));
        lp.bottomMargin = Ui.dp(a, 14);
        rail.addView(logo, lp);
        rail.addView(entry(a, Dest.HOME, "Home", a.getDrawable(R.drawable.vk_home), selected, wide, go));
        rail.addView(entry(a, Dest.LIBRARY, "Library", dev.peanuts.ui.Icons.get(a, "library", dev.peanuts.ui.Icons.Ink.NORMAL), selected, wide, go));
        rail.addView(entry(a, Dest.SETTINGS, "Settings", dev.peanuts.ui.Icons.get(a, "settings", dev.peanuts.ui.Icons.Ink.NORMAL), selected, wide, go));
        rail.addView(entry(a, Dest.ABOUT, "About", dev.peanuts.ui.Icons.get(a, "info", dev.peanuts.ui.Icons.Ink.NORMAL), selected, wide, go));
        FrameLayout.LayoutParams fp = new FrameLayout.LayoutParams(Ui.dp(a, widthDp(a)), ViewGroup.LayoutParams.MATCH_PARENT);
        frame.addView(rail, fp);
        rail.setOnApplyWindowInsetsListener((v, in) -> {
            Insets i = in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            v.setPadding(i.left + Ui.dp(a, 10), i.top + Ui.dp(a, 12), Ui.dp(a, 10), i.bottom + Ui.dp(a, 12));
            int want = Ui.dp(a, widthDp(a)) + i.left;
            if (v.getLayoutParams().width != want) { v.getLayoutParams().width = want; v.requestLayout(); }
            return in;
        });
        frame.requestApplyInsets();
        return rail;
    }

    private static View entry(Activity a, Dest d, String label, Drawable icon, Dest selected, boolean wide, Consumer<Dest> go) {
        boolean on = d == selected;
        int ink = on ? 0xFFFFFFFF : Ui.col(a, R.color.bn_text_2);
        LinearLayout e = new LinearLayout(a);
        e.setOrientation(LinearLayout.HORIZONTAL);
        e.setGravity(Gravity.CENTER_VERTICAL | (wide ? Gravity.START : Gravity.CENTER_HORIZONTAL));
        e.setPadding(Ui.dp(a, wide ? 12 : 0), 0, Ui.dp(a, 8), 0);
        android.graphics.drawable.StateListDrawable bg = new android.graphics.drawable.StateListDrawable();
        bg.addState(new int[]{android.R.attr.state_focused}, Ui.round(on ? Ui.col(a, R.color.bn_banana) : 0x22FFFFFF, Ui.dp(a, 14), Ui.col(a, R.color.bn_accent), Ui.dp(a, 2)));
        bg.addState(new int[]{}, Ui.round(on ? Ui.col(a, R.color.bn_banana) : 0x00000000, Ui.dp(a, 14), 0, 0));
        e.setBackground(bg);
        ImageView i = new ImageView(a);
        if (icon != null) { icon = icon.mutate(); icon.setTint(ink); i.setImageDrawable(icon); }
        i.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        e.addView(i, new LinearLayout.LayoutParams(Ui.dp(a, 24), Ui.dp(a, 24)));
        if (wide) {
            TextView t = Ui.text(a, label, 14, R.color.bn_text, on ? 700 : 500);
            t.setTextColor(ink);
            t.setPadding(Ui.dp(a, 12), 0, 0, 0);
            t.setSingleLine(true);
            e.addView(t);
        }
        e.setContentDescription(label);
        e.setFocusable(true);
        e.setClickable(true);
        e.setSelected(on);
        e.setOnClickListener(v -> go.accept(d));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(wide ? ViewGroup.LayoutParams.MATCH_PARENT : Ui.dp(a, 52), Ui.dp(a, 48));
        p.bottomMargin = Ui.dp(a, 6);
        e.setLayoutParams(p);
        return e;
    }
}
