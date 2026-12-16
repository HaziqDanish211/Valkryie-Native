package dev.nxnative.android;

import android.content.Context;
import android.os.StatFs;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

/**
 * VALKRYIE: the Library page's own parts (the user's second mockup): its title, and the storage line under the games: the space the phone's storage has used of
 * its size, and how many games are in the list. The games, their covers, Find, Sort and View are the library's own (dev.peanuts.ui.Library)
 */
final class ValkryieLibrary {
    private ValkryieLibrary() {}

    static CharSequence title(Context c) {
        android.text.SpannableStringBuilder t = new android.text.SpannableStringBuilder("Library");
        t.setSpan(new android.text.style.AbsoluteSizeSpan(30, true), 0, t.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return t;
    }

    static View storageBar(Context c, int games) {
        LinearLayout bar = ValkryieHome.panel(c);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        long total = -1, free = -1;
        try { StatFs s = new StatFs(c.getFilesDir().getPath()); total = s.getTotalBytes(); free = s.getAvailableBytes(); } catch (IllegalArgumentException e) { /* not known */ }
        android.widget.ImageView i = new android.widget.ImageView(c);
        android.graphics.drawable.Drawable d = dev.peanuts.ui.Icons.get(c, "storage", dev.peanuts.ui.Icons.Ink.NORMAL);
        if (d != null) { d = d.mutate(); d.setTint(Ui.col(c, R.color.bn_accent)); i.setImageDrawable(d); }
        bar.addView(i, new LinearLayout.LayoutParams(Ui.dp(c, 26), Ui.dp(c, 26)));
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(Ui.dp(c, 12), 0, Ui.dp(c, 12), 0);
        String used = total <= 0 ? "Storage not known" : ValkryieStatus.gib(total - free) + " / " + ValkryieStatus.gib(total) + " used";
        col.addView(Ui.text(c, "Storage   " + used, 14, R.color.bn_text, 700));
        if (total > 0) {
            ProgressBar p = new ProgressBar(c, null, android.R.attr.progressBarStyleHorizontal);
            p.setMax(1000);
            p.setProgress((int) ((total - free) * 1000 / total));
            p.setProgressTintList(android.content.res.ColorStateList.valueOf(Ui.col(c, R.color.bn_banana)));
            p.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF102C66));
            LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(c, 8));
            pp.topMargin = Ui.dp(c, 6);
            col.addView(p, pp);
        }
        bar.addView(col, Ui.weight());
        TextView n = Ui.text(c, "Games: " + games, 14, R.color.bn_text, 700);
        bar.addView(n);
        bar.setContentDescription(used + ". Games: " + games);
        return bar;
    }
}
