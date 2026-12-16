package dev.nxnative.android;

import android.content.Context;
import android.os.Build;
import android.os.StatFs;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.File;

/**
 * VALKRYIE: the dashboard card at the top of Home (Phase 3, the user's main-UI mockup): whether the app is ready to play, and the phone's GPU, Android and
 * GPU driver. Every value is read from the phone. A fact the app does not know yet says so, and the status never claims more than these checks:
 * - keys: files/keys/prod.keys is there;
 * - GPU: a readiness check has reported the GPU on the system driver (Prefs.facts; it runs at the first game start);
 * - space: the app's storage has room for a game build (LOW_SPACE).
 */
final class ValkryieDashboard {
    private ValkryieDashboard() {}

    static ValkryieStatus read(Context c) {
        File keys = dev.peanuts.PeanutsPrefs.keysFile(c);
        long free = -1;
        try { free = new StatFs(c.getFilesDir().getPath()).getAvailableBytes(); } catch (IllegalArgumentException e) { /* not known */ }
        GpuDriver.Info drv = GpuDriver.selected(c);
        String custom = drv == null ? null : drv.label();
        return new ValkryieStatus(keys.isFile() && keys.length() > 0, Prefs.facts(c, Recommend.SYSTEM), GpuGl.name(), free,
                "Android " + Build.VERSION.RELEASE + " (SDK " + Build.VERSION.SDK_INT + ")", custom);
    }

    /** The hero's title: "Valkryie" in the text colour and "Native" in the logo's blue, large (the mockup) */
    static CharSequence title(Context c) {
        android.text.SpannableStringBuilder t = new android.text.SpannableStringBuilder("Valkryie Native");
        t.setSpan(new android.text.style.ForegroundColorSpan(Ui.col(c, R.color.bn_accent)), 9, 15, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        t.setSpan(new android.text.style.AbsoluteSizeSpan(30, true), 0, 15, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return t;
    }

    /** Under the title: the tagline, and this build's version in a pill (Prefs.buildId: "Valkryie-Native-0.1.0-dev" reads "v0.1.0-dev"); selectable for a bug report */
    static View tagline(Context c) {
        LinearLayout l = Ui.row(c);   // one line: a landscape phone has little height to give before the games
        l.setGravity(Gravity.CENTER_VERTICAL);
        l.setPadding(Ui.dp(c, 4), 0, 0, 0);
        l.addView(Ui.text(c, "Powering Mali. Natively.", 16, R.color.bn_text, 500));
        String id = Prefs.buildId(), p = "Valkryie-Native-";
        TextView v = Ui.text(c, id.startsWith(p) ? "v" + id.substring(p.length()) : id, 13, R.color.bn_accent, 700);
        v.setBackground(Ui.round(0x332F7BFF, Ui.dp(c, 10), 0x552F7BFF, Ui.dp(c, 1)));
        v.setPadding(Ui.dp(c, 12), Ui.dp(c, 4), Ui.dp(c, 12), Ui.dp(c, 4));
        v.setTextIsSelectable(true);
        v.setContentDescription("Version " + id);
        LinearLayout.LayoutParams vp = Ui.wrap();
        vp.setMarginStart(Ui.dp(c, 12));
        l.addView(v, vp);
        return l;
    }

    /** The card, read now; Home builds it again each time it shows: the status (a round mark, its title and line), then the three facts (the mockup) */
    static View card(Context c) {
        ValkryieStatus f = read(c);
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);

        LinearLayout top = Ui.row(c);
        top.setGravity(Gravity.CENTER_VERTICAL);
        int p = Ui.dp(c, 16);
        top.setPadding(p, p, p, p);
        top.setBackground(new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT, new int[]{0xE6102C66, 0x990B2152}));
        ((android.graphics.drawable.GradientDrawable) top.getBackground()).setCornerRadius(Ui.dp(c, 18));
        ((android.graphics.drawable.GradientDrawable) top.getBackground()).setStroke(Ui.dp(c, 1), Ui.col(c, R.color.bn_card_stroke));
        top.setContentDescription(f.title() + ". " + f.line());
        ValkryieStatus.State s = f.state();
        int markColor = s == ValkryieStatus.State.READY ? R.color.bn_leaf : s == ValkryieStatus.State.NOT_CHECKED ? R.color.bn_banana : R.color.bn_danger;
        View mark = icon(c, s == ValkryieStatus.State.READY ? "check" : s == ValkryieStatus.State.NOT_CHECKED ? "question" : "warning", 0xFFFFFFFF, 26);
        FrameLayout ring = new FrameLayout(c);
        android.graphics.drawable.GradientDrawable dot = new android.graphics.drawable.GradientDrawable();
        dot.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        dot.setColor(Ui.col(c, markColor));
        ring.setBackground(dot);
        ring.addView(mark, new FrameLayout.LayoutParams(Ui.dp(c, 26), Ui.dp(c, 26), Gravity.CENTER));
        top.addView(ring, new LinearLayout.LayoutParams(Ui.dp(c, 46), Ui.dp(c, 46)));
        LinearLayout words = new LinearLayout(c);
        words.setOrientation(LinearLayout.VERTICAL);
        words.setPadding(Ui.dp(c, 14), 0, 0, 0);
        words.addView(Ui.text(c, f.title(), 19, R.color.bn_text, 700));
        words.addView(Ui.text(c, f.line(), 13, R.color.bn_text_2, 400));
        top.addView(words, Ui.weight());
        box.addView(top);

        if (c.getResources().getConfiguration().screenWidthDp >= 600) {   // wide (a phone on its side): the status left, the facts in a column right, one band high
            LinearLayout band = Ui.row(c);
            band.setBaselineAligned(false);
            box.removeView(top);
            band.addView(top, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.15f));
            LinearLayout col = new LinearLayout(c);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setPadding(Ui.dp(c, 12), Ui.dp(c, 8), Ui.dp(c, 12), Ui.dp(c, 8));
            col.setBackground(Ui.round(0xB3071A40, Ui.dp(c, 18), Ui.col(c, R.color.bn_card_stroke), Ui.dp(c, 1)));
            col.addView(line(c, "gpu", "GPU", f.gpuValue()));
            col.addView(line(c, "phone", "Android", f.android));
            col.addView(line(c, "driver", "Driver", f.driverValue()));
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            cp.setMarginStart(Ui.dp(c, 10));
            band.addView(col, cp);
            box.addView(band);
            return box;
        }
        LinearLayout facts = Ui.row(c);
        facts.setBaselineAligned(false);
        facts.addView(fact(c, "gpu", "GPU", f.gpuValue()), cell(c, false));
        facts.addView(fact(c, "phone", "Android", f.android), cell(c, true));
        facts.addView(fact(c, "driver", "Driver", f.driverValue()), cell(c, true));
        Ui.add(box, facts, 10);
        return box;
    }

    /** One fact on one line (wide): icon, name, value */
    private static View line(Context c, String iconName, String label, String value) {
        LinearLayout l = Ui.row(c);
        l.setGravity(Gravity.CENTER_VERTICAL);
        l.setPadding(0, Ui.dp(c, 3), 0, Ui.dp(c, 3));
        l.addView(icon(c, iconName, Ui.col(c, R.color.bn_accent), 20));
        TextView n = Ui.text(c, label, 12, R.color.bn_text_2, 600);
        n.setPadding(Ui.dp(c, 10), 0, 0, 0);
        l.addView(n, new LinearLayout.LayoutParams(Ui.dp(c, 74), ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView v = Ui.text(c, value, 13, R.color.bn_text, 600);
        v.setSingleLine(true);
        v.setEllipsize(TextUtils.TruncateAt.END);
        l.addView(v, Ui.weight());
        l.setContentDescription(label + ": " + value);
        return l;
    }

    private static LinearLayout.LayoutParams cell(Context c, boolean gap) {
        LinearLayout.LayoutParams p = Ui.weight();
        if (gap) p.setMarginStart(Ui.dp(c, 10));
        return p;
    }

    /** One fact as the mockup's tile: its icon on the left, its name and value beside it */
    private static View fact(Context c, String iconName, String label, String value) {
        LinearLayout l = Ui.row(c);
        l.setGravity(Gravity.CENTER_VERTICAL);
        int p = Ui.dp(c, 12);
        l.setPadding(p, p, p, p);
        l.setBackground(Ui.round(0xB3071A40, Ui.dp(c, 14), Ui.col(c, R.color.bn_card_stroke), Ui.dp(c, 1)));
        l.addView(icon(c, iconName, Ui.col(c, R.color.bn_accent), 26));
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(Ui.dp(c, 10), 0, 0, 0);
        col.addView(Ui.text(c, label, 12, R.color.bn_text_2, 600));
        TextView v = Ui.text(c, value, 13, R.color.bn_text, 600);
        v.setMaxLines(2);
        v.setEllipsize(TextUtils.TruncateAt.END);
        col.addView(v);
        l.addView(col, Ui.weight());
        l.setContentDescription(label + ": " + value);
        return l;
    }

    /** An icon (dev.peanuts.ui.Icons, pi_<name>) tinted; an empty square when this build has no such icon */
    private static View icon(Context c, String name, int color, int sizeDp) {
        android.widget.ImageView v = new android.widget.ImageView(c);
        android.graphics.drawable.Drawable d = dev.peanuts.ui.Icons.get(c, name, dev.peanuts.ui.Icons.Ink.NORMAL);
        if (d != null) {
            d = d.mutate();
            d.setTint(color);
            v.setImageDrawable(d);
        }
        v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        v.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(c, sizeDp), Ui.dp(c, sizeDp)));
        return v;
    }
}
