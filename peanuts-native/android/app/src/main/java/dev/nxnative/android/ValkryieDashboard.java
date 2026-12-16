package dev.nxnative.android;

import android.content.Context;
import android.os.Build;
import android.os.StatFs;

import java.io.File;

/**
 * VALKRYIE: the facts Home (ValkryieHome) shows about the phone and whether it is ready to play (Phase 3, the user's main-UI mockups), and the app's
 * title. Every value is read from the phone. A fact the app does not know yet says so, and the status never claims more than these checks:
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
}
