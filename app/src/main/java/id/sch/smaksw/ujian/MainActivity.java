package id.sch.smaksw.ujian;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.media.AudioManager;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Iterator;

/**
 * Asesmen SMAKSW
 *
 * MODE UJIAN: aplikasi dikunci ke layar (Android "lock task" / sematkan aplikasi).
 *             Tombol Home, Recent dan pindah aplikasi tidak bisa dipakai.
 * MODE BEBAS: kunci dilepas, siswa boleh keluar aplikasi.
 *
 * Ketuk 5x dalam 3 detik:
 *   pojok KANAN atas -> Mode Bebas (buka kunci)
 *   pojok KIRI atas  -> Mode Ujian (kunci lagi)
 */
public class MainActivity extends Activity {

    // ===== PENGATURAN (ubah di sini) =====
    static final String START_URL =
            "https://lilymorrowpleasebecomemybride.github.io/nmixxchangeupletsgo/";
    static final int TAPS_NEEDED = 5;          // jumlah ketukan
    static final long TAP_WINDOW_MS = 3000;    // dalam berapa milidetik
    static final int CORNER_WIDTH_DP = 48;     // area ketuk cadangan di pojok paling atas
    static final int CORNER_HEIGHT_DP = 48;
    // =====================================

    private WebView web;
    private View guard;
    private View cornerLeft, cornerRight;
    private TextView guardText;
    private SharedPreferences prefs;
    private boolean ujianMode;
    private final Handler handler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Layar tetap menyala.
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        prefs = getSharedPreferences("asesmen", MODE_PRIVATE);
        ujianMode = prefs.getBoolean("ujian", true); // mulai di Mode Ujian
        setScreenshotAllowed(!ujianMode);

        setupDeviceOwnerIfPossible();

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.WHITE);

        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setSupportZoom(true);
        s.setBuiltInZoomControls(true);
        s.setDisplayZoomControls(false);
        // Halaman bisa tahu ia dibuka di aplikasi ini.
        s.setUserAgentString(s.getUserAgentString() + " AsesmenApp");
        // Ketukan pojok di halaman web mengatur kunci aplikasi lewat AsesmenApp.setMode(...).
        web.addJavascriptInterface(new Bridge(), "AsesmenApp");
        web.setWebViewClient(new WebViewClient()); // semua link tetap di dalam aplikasi
        web.setWebChromeClient(new WebChromeClient());
        root.addView(web, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        guard = buildGuard();
        guard.setVisibility(View.GONE);
        root.addView(guard, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Area ketuk rahasia (paling atas, transparan).
        cornerLeft = buildCorner(Gravity.TOP | Gravity.START, false);
        cornerRight = buildCorner(Gravity.TOP | Gravity.END, true);
        root.addView(cornerLeft);
        root.addView(cornerRight);

        setContentView(root);

        if (savedInstanceState != null) {
            web.restoreState(savedInstanceState);
        } else {
            web.loadUrl(START_URL);
        }
    }

    // ---------- Mode ----------

    private void setMode(boolean ujian) {
        ujianMode = ujian;
        prefs.edit().putBoolean("ujian", ujian).apply();
        if (ujian) {
            lockApp();
            Toast.makeText(this, "Mode Ujian", Toast.LENGTH_SHORT).show();
        } else {
            unlockApp();
            Toast.makeText(this, "Mode Bebas", Toast.LENGTH_SHORT).show();
        }
    }

    private void lockApp() {
        setScreenshotAllowed(false); // Mode Ujian: screenshot & rekam layar diblokir
        try {
            if (!isLocked()) startLockTask();
        } catch (Exception ignored) {
        }
        hideSystemBars();
        checkGuardSoon();
    }

    private void unlockApp() {
        setScreenshotAllowed(true); // Mode Bebas: boleh screenshot
        try {
            if (isLocked()) stopLockTask();
        } catch (Exception ignored) {
        }
        guard.setVisibility(View.GONE);
        hideSystemBars(); // status bar Android tetap disembunyikan di Mode Bebas juga
    }

    private boolean isLocked() {
        ActivityManager am = (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
        return am != null && am.getLockTaskModeState() != ActivityManager.LOCK_TASK_MODE_NONE;
    }

    /** Jika Mode Ujian tapi kunci tidak aktif (mis. pin ditolak/dilepas), tutup soal. */
    private void checkGuardSoon() {
        handler.removeCallbacks(guardCheck);
        handler.postDelayed(guardCheck, 1200);
    }

    private final Runnable guardCheck = new Runnable() {
        @Override
        public void run() {
            if (ujianMode && !isLocked()) {
                int left = prefs.getInt("leaveCount", 0);
                String msg = "Mode ujian belum terkunci.\nTekan tombol di bawah lalu pilih \"Sematkan\" / \"Pin\".";
                if (left > 0) {
                    msg += "\n\nKamu keluar dari aplikasi ujian " + left + " kali.";
                }
                guardText.setText(msg);
                guard.setVisibility(View.VISIBLE);
            } else {
                guard.setVisibility(View.GONE);
            }
        }
    };

    // ---------- Lifecycle ----------

    @Override
    protected void onResume() {
        super.onResume();
        if (ujianMode) {
            lockApp();
        } else {
            guard.setVisibility(View.GONE);
            hideSystemBars();
        }
    }

    @Override
    protected void onStop() {
        super.onStop();
        // Catat jika siswa keluar aplikasi saat Mode Ujian (bukan karena layar mati).
        PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
        boolean screenOn = pm == null || pm.isInteractive();
        if (ujianMode && screenOn && !isChangingConfigurations()) {
            prefs.edit().putInt("leaveCount", prefs.getInt("leaveCount", 0) + 1).apply();
        }
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            hideSystemBars();
            if (ujianMode) checkGuardSoon();
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        web.saveState(outState);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (web.canGoBack()) {
            web.goBack();
        } else if (!ujianMode) {
            super.onBackPressed();
        }
        // Mode Ujian: tombol kembali tidak menutup aplikasi.
    }

    // ---------- Jembatan dari halaman web ----------

    private class Bridge {
        @JavascriptInterface
        public void setMode(final boolean ujian) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    MainActivity.this.setMode(ujian);
                }
            });
        }

        @JavascriptInterface
        public boolean isUjian() {
            return ujianMode;
        }

        /** Halaman bisa mematikan area ketuk pojok sementara (mis. saat bar password terbuka). */
        @JavascriptInterface
        public void setCornersEnabled(final boolean enabled) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    int v = enabled ? View.VISIBLE : View.GONE;
                    if (cornerLeft != null) cornerLeft.setVisibility(v);
                    if (cornerRight != null) cornerRight.setVisibility(v);
                }
            });
        }

        /** true hanya jika HP dalam mode dering normal (bukan senyap / getar) dan volume media tidak 0. */
        @JavascriptInterface
        public boolean isSoundOn() {
            AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            if (am == null) return false;
            return am.getRingerMode() == AudioManager.RINGER_MODE_NORMAL
                    && am.getStreamVolume(AudioManager.STREAM_MUSIC) > 0;
        }
    }

    // ---------- Device owner (opsional, untuk HP sekolah) ----------

    private void setupDeviceOwnerIfPossible() {
        try {
            DevicePolicyManager dpm = (DevicePolicyManager) getSystemService(Context.DEVICE_POLICY_SERVICE);
            if (dpm != null && dpm.isDeviceOwnerApp(getPackageName())) {
                ComponentName admin = new ComponentName(this, AdminReceiver.class);
                dpm.setLockTaskPackages(admin, new String[]{getPackageName()});
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    dpm.setLockTaskFeatures(admin, DevicePolicyManager.LOCK_TASK_FEATURE_NONE);
                }
            }
        } catch (Exception ignored) {
        }
    }

    // ---------- UI ----------

    private View buildCorner(int gravity, final boolean isRight) {
        View v = new View(this);
        v.setBackgroundColor(Color.TRANSPARENT);
        v.setLayoutParams(new FrameLayout.LayoutParams(dp(CORNER_WIDTH_DP), dp(CORNER_HEIGHT_DP), gravity));
        final ArrayList<Long> taps = new ArrayList<>();
        v.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                long now = SystemClock.uptimeMillis();
                Iterator<Long> it = taps.iterator();
                while (it.hasNext()) {
                    if (now - it.next() > TAP_WINDOW_MS) it.remove();
                }
                taps.add(now);
                if (taps.size() >= TAPS_NEEDED) {
                    taps.clear();
                    setMode(!isRight); // kanan = bebas, kiri = ujian
                }
            }
        });
        return v;
    }

    private View buildGuard() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        box.setBackgroundColor(Color.parseColor("#0F172A"));
        box.setPadding(dp(28), dp(28), dp(28), dp(28));
        box.setClickable(true); // blokir sentuhan ke soal di belakangnya

        TextView title = new TextView(this);
        title.setText("Mode Ujian");
        title.setTextColor(Color.WHITE);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setGravity(Gravity.CENTER);
        box.addView(title);

        guardText = new TextView(this);
        guardText.setTextColor(Color.parseColor("#CBD5E1"));
        guardText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        guardText.setGravity(Gravity.CENTER);
        guardText.setPadding(0, dp(12), 0, dp(20));
        box.addView(guardText);

        Button btn = new Button(this);
        btn.setText("Kunci & Lanjutkan Ujian");
        btn.setAllCaps(false);
        btn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                lockApp();
            }
        });
        box.addView(btn);
        return box;
    }

    @SuppressWarnings("deprecation")
    private void hideSystemBars() {
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                        | View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
    }

    private void setScreenshotAllowed(boolean allowed) {
        if (allowed) {
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
        } else {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        }
    }

    private int dp(int v) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()));
    }
}
