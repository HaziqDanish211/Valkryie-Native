package dev.nxnative.android;

import android.content.Context;
import android.os.Build;
import android.os.StatFs;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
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

    /** The card, read now; Home builds it again each time it shows */
    static View card(Context c) {
        ValkryieStatus f = read(c);
        LinearLayout card = Ui.card(c);
        card.setContentDescription(f.title() + ". " + f.line());

        LinearLayout top = Ui.row(c);
        top.setGravity(Gravity.CENTER_VERTICAL);
        ValkryieStatus.State s = f.state();
        top.addView(icon(c, s == ValkryieStatus.State.READY ? "check" : s == ValkryieStatus.State.NOT_CHECKED ? "question" : "warning", s == ValkryieStatus.State.READY ? R.color.bn_leaf : s == ValkryieStatus.State.NOT_CHECKED ? R.color.bn_accent : R.color.bn_danger, 44));
        LinearLayout words = new LinearLayout(c);
        words.setOrientation(LinearLayout.VERTICAL);
        words.setPadding(Ui.dp(c, 14), 0, 0, 0);
        words.addView(Ui.text(c, f.title(), 18, R.color.bn_text, 700));
        words.addView(Ui.small(c, f.line()));
        top.addView(words, Ui.weight());
        card.addView(top);

        LinearLayout facts = Ui.row(c);
        facts.setBaselineAligned(false);
        facts.addView(fact(c, "gpu", "GPU", f.gpuValue()), cell(c, false));
        facts.addView(fact(c, "phone", "Android", f.android), cell(c, true));
        facts.addView(fact(c, "driver", "Driver", f.driverValue()), cell(c, true));
        Ui.add(card, facts, 14);
        return card;
    }

    private static LinearLayout.LayoutParams cell(Context c, boolean gap) {
        LinearLayout.LayoutParams p = Ui.weight();
        if (gap) p.setMarginStart(Ui.dp(c, 8));
        return p;
    }

    /** One fact: its icon, its name and its value, on the tint */
    private static View fact(Context c, String iconName, String label, String value) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(c, 10);
        l.setPadding(p, p, p, p);
        l.setBackground(Ui.round(Ui.col(c, R.color.bn_tint), Ui.dp(c, 14), 0, 0));
        l.addView(icon(c, iconName, R.color.bn_accent, 28));
        TextView name = Ui.text(c, label, 12, R.color.bn_text_2, 600);
        LinearLayout.LayoutParams np = Ui.wrap();
        np.topMargin = Ui.dp(c, 6);
        l.addView(name, np);
        TextView v = Ui.text(c, value, 14, R.color.bn_text, 600);
        v.setMaxLines(2);
        v.setEllipsize(TextUtils.TruncateAt.END);
        l.addView(v);
        l.setContentDescription(label + ": " + value);
        return l;
    }

    /** An icon (dev.peanuts.ui.Icons, pi_<name>) tinted with a theme colour; an empty square when this build has no such icon */
    private static View icon(Context c, String name, int colorRes, int sizeDp) {
        android.widget.ImageView v = new android.widget.ImageView(c);
        android.graphics.drawable.Drawable d = dev.peanuts.ui.Icons.get(c, name, dev.peanuts.ui.Icons.Ink.NORMAL);
        if (d != null) {
            d = d.mutate();
            d.setTint(Ui.col(c, colorRes));
            v.setImageDrawable(d);
        }
        v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        v.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(c, sizeDp), Ui.dp(c, sizeDp)));
        return v;
    }
}
