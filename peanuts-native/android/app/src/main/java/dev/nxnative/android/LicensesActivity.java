package dev.nxnative.android;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * VALKRYIE (README Phase 8): Settings › Help › Licenses and notices, offline. Lists every text in the APK's assets/notices/ (build.gradle's nxNoticeAssets: the GPL,
 * Valkryie Native's NOTICE, the foundation's notices, each third-party component's license) and opens one in full. Nothing is fetched: the texts travel with the app.
 */
public final class LicensesActivity extends Activity {
    static final String DIR = "notices", EXTRA_PATH = "notice";

    static void open(Activity a) { a.startActivity(new Intent(a, LicensesActivity.class)); }

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        FrameLayout frame = new FrameLayout(this);
        frame.setBackgroundColor(Ui.col(this, R.color.bn_bg));
        setContentView(frame);
        LinearLayout content = Ui.page(this, frame, 720);
        String path = getIntent().getStringExtra(EXTRA_PATH);
        if (path != null && path.startsWith(DIR + "/") && !path.contains("..")) { showOne(content, path); return; }
        content.addView(Ui.header(this, Ui.back(this, v -> finish()), "Licenses and notices", null));
        LinearLayout top = Ui.add(content, Ui.card(this), 16);
        top.addView(Ui.body(this, "Valkryie Native is free software under the GNU General Public License, version 3 or later. Whoever passes the app on must offer its "
                + "complete source. These texts come with the app: the GPL, the project's notice, and the license of every part it is built on."));
        LinearLayout list = Ui.add(content, Ui.card(this), 12);
        List<String> all = new ArrayList<>();
        walk(DIR, all);
        for (String p : all) {
            String name = p.substring(DIR.length() + 1);
            list.addView(new Ui.Setting(this, "📄", name.startsWith("third_party/") ? name.substring("third_party/".length()) : name,
                    v -> startActivity(new Intent(this, LicensesActivity.class).putExtra(EXTRA_PATH, p))).chevron(this).view);
        }
        if (all.isEmpty()) list.addView(Ui.body(this, "No notices in this build: it was built without them. The project's notices are in its repository's NOTICE file."));
    }

    /** Every file under an assets folder: its own files first, by name, then each subfolder's */
    private void walk(String dir, List<String> out) {
        String[] names;
        try { names = getAssets().list(dir); } catch (IOException e) { names = null; }
        if (names == null) return;
        Arrays.sort(names, String.CASE_INSENSITIVE_ORDER);
        List<String> dirs = new ArrayList<>();
        for (String n : names) {
            String p = dir + "/" + n;
            String[] sub;
            try { sub = getAssets().list(p); } catch (IOException e) { sub = null; }
            if (sub != null && sub.length > 0) dirs.add(p); else out.add(p);
        }
        for (String d : dirs) walk(d, out);
    }

    private void showOne(LinearLayout content, String path) {
        content.addView(Ui.header(this, Ui.back(this, v -> finish()), path.substring(path.lastIndexOf('/') + 1), null));
        LinearLayout card = Ui.add(content, Ui.card(this), 16);
        TextView t = Ui.small(this, read(path));
        t.setTypeface(Typeface.MONOSPACE);
        t.setTextIsSelectable(true);
        card.addView(t);
    }

    private String read(String path) {
        try (InputStream in = getAssets().open(path)) {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            for (int n; (n = in.read(buf)) > 0; ) b.write(buf, 0, n);
            return b.toString(StandardCharsets.UTF_8.name());
        } catch (IOException e) { return "Could not read " + path + ": " + e.getMessage(); }
    }
}
