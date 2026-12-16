package dev.nxnative.android;

import android.app.Activity;
import android.graphics.Insets;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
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
 * VALKRYIE: the navigation rail on the left of every launcher page, as the user's mockups draw it: the logo with "Valkryie Native" under it, then Home, Library,
 * Drivers, Settings and About, and the build's version card at the bottom. A narrow window (under 720 dp) keeps the icons alone. MainActivity decides what each
 * entry opens (Drivers and About are Settings' own sections: Graphics, where the GPU driver is chosen, and About)
 */
final class ValkryieRail {
    private ValkryieRail() {}

    enum Dest { HOME, LIBRARY, DRIVERS, SETTINGS, ABOUT, NONE }

    /** The Settings section that shows (dev.peanuts.ui.SettingsPage), and a jump to one */
    static String section() { return dev.peanuts.ui.SettingsPage.current(); }
    static void section(Activity a, String name) { dev.peanuts.ui.SettingsPage.go(a, name); }

    /** The rail's width without the display cutout's inset */
    static int widthDp(Activity a) { return labelled(a) ? 150 : 76; }
    private static boolean labelled(Activity a) { return a.getResources().getConfiguration().screenWidthDp >= 720; }

    /** The rail, in its own column (holder) left of the pages */
    static View add(Activity a, FrameLayout holder, Dest selected, Consumer<Dest> go) {
        LinearLayout rail = new LinearLayout(a);
        rail.setOrientation(LinearLayout.VERTICAL);
        rail.setGravity(Gravity.CENTER_HORIZONTAL);
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0xFF07193F, 0xFF020A22});
        rail.setBackground(new android.graphics.drawable.LayerDrawable(new Drawable[]{bg, edge()}));
        boolean wide = labelled(a);

        ImageView logo = new ImageView(a);
        logo.setImageResource(R.drawable.ic_valkryie_inapp);
        logo.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        rail.addView(logo, new LinearLayout.LayoutParams(Ui.dp(a, wide ? 50 : 44), Ui.dp(a, wide ? 42 : 44)));
        if (wide) {
            TextView n1 = Ui.text(a, "Valkryie", 15, R.color.bn_text, 800);
            TextView n2 = Ui.text(a, "Native", 15, R.color.bn_text, 800);
            n2.setTextColor(0xFF2F7BFF);
            n1.setGravity(Gravity.CENTER); n2.setGravity(Gravity.CENTER);
            n1.setIncludeFontPadding(false); n2.setIncludeFontPadding(false);
            rail.addView(n1, Ui.wrap());
            rail.addView(n2, Ui.wrap());
        }
        View gap = new View(a);
        rail.addView(gap, new LinearLayout.LayoutParams(1, Ui.dp(a, wide ? 12 : 14)));

        rail.addView(entry(a, Dest.HOME, "Home", a.getDrawable(R.drawable.vk_home), selected, wide, go));
        rail.addView(entry(a, Dest.LIBRARY, "Library", dev.peanuts.ui.Icons.get(a, "library", dev.peanuts.ui.Icons.Ink.NORMAL), selected, wide, go));
        rail.addView(entry(a, Dest.DRIVERS, "Drivers", dev.peanuts.ui.Icons.get(a, "controller", dev.peanuts.ui.Icons.Ink.NORMAL), selected, wide, go));
        rail.addView(entry(a, Dest.SETTINGS, "Settings", dev.peanuts.ui.Icons.get(a, "settings", dev.peanuts.ui.Icons.Ink.NORMAL), selected, wide, go));
        rail.addView(entry(a, Dest.ABOUT, "About", dev.peanuts.ui.Icons.get(a, "info", dev.peanuts.ui.Icons.Ink.NORMAL), selected, wide, go));

        if (wide) {
            rail.addView(new View(a), new LinearLayout.LayoutParams(1, 0, 1));   // the version card at the bottom
            rail.addView(versionCard(a), new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        holder.addView(rail, new FrameLayout.LayoutParams(Ui.dp(a, widthDp(a)), ViewGroup.LayoutParams.MATCH_PARENT));
        rail.setOnApplyWindowInsetsListener((v, in) -> {
            Insets i = in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            v.setPadding(i.left + Ui.dp(a, 10), i.top + Ui.dp(a, 8), Ui.dp(a, 10), i.bottom + Ui.dp(a, 10));
            int want = Ui.dp(a, widthDp(a)) + i.left;
            if (v.getLayoutParams().width != want) { v.getLayoutParams().width = want; v.requestLayout(); }
            return in;
        });
        holder.requestApplyInsets();
        return rail;
    }

    /** The rail's right edge: a hairline of the logo's blue */
    private static Drawable edge() {
        android.graphics.drawable.InsetDrawable d = new android.graphics.drawable.InsetDrawable(new android.graphics.drawable.ColorDrawable(0x332F7BFF), 0, 0, 0, 0) {
            @Override public void draw(android.graphics.Canvas c) {
                android.graphics.Rect b = getBounds();
                android.graphics.Paint p = new android.graphics.Paint();
                p.setColor(0x402F7BFF);
                c.drawRect(b.right - 2, b.top, b.right, b.bottom, p);
            }
        };
        return d;
    }

    /** The bottom card: the build's version with its dot, and the credit line */
    private static View versionCard(Activity a) {
        LinearLayout c = new LinearLayout(a);
        c.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(a, 10);
        c.setPadding(p, Ui.dp(a, 7), p, Ui.dp(a, 7));
        c.setBackground(Ui.round(0xCC0B2152, Ui.dp(a, 14), 0x552F7BFF, Ui.dp(a, 1)));
        String id = Prefs.buildId(), pre = "Valkryie-Native-";
        TextView v = Ui.text(a, "●  " + (id.startsWith(pre) ? "v" + id.substring(pre.length()) : id), 12, R.color.bn_accent, 700);
        v.setSingleLine(true);
        v.setEllipsize(android.text.TextUtils.TruncateAt.END);
        c.addView(v);
        android.text.SpannableStringBuilder made = new android.text.SpannableStringBuilder("Made with ♥ by the Valkryie Team");
        made.setSpan(new android.text.style.ForegroundColorSpan(0xFF2F7BFF), 10, 11, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        c.addView(Ui.text(a, made, 10, R.color.bn_text_2, 500));
        c.setContentDescription("Version " + id);
        return c;
    }

    private static View entry(Activity a, Dest d, String label, Drawable icon, Dest selected, boolean wide, Consumer<Dest> go) {
        boolean on = d == selected;
        int ink = on ? 0xFFFFFFFF : 0xFFC7D3EE;
        LinearLayout e = new LinearLayout(a);
        e.setOrientation(LinearLayout.HORIZONTAL);
        e.setGravity(Gravity.CENTER_VERTICAL | (wide ? Gravity.START : Gravity.CENTER_HORIZONTAL));
        e.setPadding(Ui.dp(a, wide ? 14 : 0), 0, Ui.dp(a, 8), 0);
        GradientDrawable sel = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{0xFF1766FC, 0xFF0C55E2});
        sel.setCornerRadius(Ui.dp(a, 14));
        android.graphics.drawable.StateListDrawable bg = new android.graphics.drawable.StateListDrawable();
        bg.addState(new int[]{android.R.attr.state_focused}, Ui.round(on ? 0xFF1766FC : 0x22FFFFFF, Ui.dp(a, 14), 0xFFFFFFFF, Ui.dp(a, 2)));
        bg.addState(new int[]{android.R.attr.state_pressed}, Ui.round(0x332F7BFF, Ui.dp(a, 14), 0, 0));
        bg.addState(new int[]{}, on ? sel : Ui.round(0x00000000, Ui.dp(a, 14), 0, 0));
        e.setBackground(bg);
        ImageView i = new ImageView(a);
        if (icon != null) { icon = icon.mutate(); icon.setTint(ink); i.setImageDrawable(icon); }
        i.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        e.addView(i, new LinearLayout.LayoutParams(Ui.dp(a, 22), Ui.dp(a, 22)));
        if (wide) {
            TextView t = Ui.text(a, label, 14, R.color.bn_text, on ? 700 : 500);
            t.setTextColor(ink);
            t.setPadding(Ui.dp(a, 14), 0, 0, 0);
            t.setSingleLine(true);
            e.addView(t);
        }
        e.setContentDescription(label);
        e.setFocusable(true);
        e.setClickable(true);
        e.setSelected(on);
        e.setOnClickListener(v -> go.accept(d));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(wide ? ViewGroup.LayoutParams.MATCH_PARENT : Ui.dp(a, 52), Ui.dp(a, 38));
        p.bottomMargin = Ui.dp(a, 4);
        e.setLayoutParams(p);
        return e;
    }
}
