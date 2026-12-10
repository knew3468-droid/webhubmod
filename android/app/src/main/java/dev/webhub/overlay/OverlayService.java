package dev.webhub.overlay;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.Settings;
import android.text.InputType;
import android.util.DisplayMetrics;
import android.view.ContextThemeWrapper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.webkit.CookieManager;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Map;

/**
 * Foreground service: hosts a floating WebView overlay and a loopback HTTP server
 * that the Minecraft mod uses to control it.
 */
public class OverlayService extends Service {
    static final int PORT = 8766;
    static final String EXTRA_OPEN_URL = "open_url";
    static volatile boolean running = false;

    private enum Mode { WINDOW, FULL, MINI }

    private final Handler ui = new Handler(Looper.getMainLooper());
    private WindowManager wm;
    private WindowManager.LayoutParams lp;
    private LinearLayout root;
    private EditText urlField;
    private TextView pcButton;
    private FrameLayout content;
    private WebView web;
    private View customView;
    private WebChromeClient.CustomViewCallback customCallback;
    private LocalServer server;

    private Mode mode = Mode.WINDOW;
    private boolean visible = false;
    private boolean desktop = false;
    private String defaultUa;
    private String desktopUa;

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        wm = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
        startAsForeground();
        buildOverlay();
        server = new LocalServer(PORT, this::handle);
        server.start();
        running = true;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null) {
            String url = intent.getStringExtra(EXTRA_OPEN_URL);
            if (url != null && Settings.canDrawOverlays(this)) {
                load(url);
                show();
            }
        }
        return START_STICKY;
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        applyMode();
    }

    @Override
    public void onDestroy() {
        running = false;
        if (server != null) server.stop();
        hide();
        if (web != null) {
            web.destroy();
            web = null;
        }
        super.onDestroy();
    }

    // ---------------------------------------------------------------- commands

    private String handle(String path, Map<String, String> q) {
        switch (path) {
            case "/ping":
                return "ok";
            case "/open": {
                String url = q.get("url");
                if (url == null || url.isEmpty()) return "parameter url kosong";
                if (!Settings.canDrawOverlays(this)) return "izin overlay belum diberikan";
                String d = q.get("desktop");
                ui.post(() -> {
                    if (d != null) setDesktop("1".equals(d));
                    load(url);
                    show();
                });
                return "ok";
            }
            case "/toggle":
                if (!Settings.canDrawOverlays(this)) return "izin overlay belum diberikan";
                ui.post(() -> {
                    if (visible) hide(); else show();
                });
                return "ok";
            case "/close":
                ui.post(this::hide);
                return "ok";
            case "/mode": {
                String m = q.get("m");
                ui.post(() -> {
                    if ("full".equals(m)) mode = Mode.FULL;
                    else if ("window".equals(m)) mode = Mode.WINDOW;
                    else if ("mini".equals(m)) mode = Mode.MINI;
                    else mode = Mode.values()[(mode.ordinal() + 1) % Mode.values().length];
                    applyMode();
                    show();
                });
                return "ok";
            }
            default:
                return "perintah tidak dikenal";
        }
    }

    // ---------------------------------------------------------------- overlay

    private void buildOverlay() {
        Context ctx = new ContextThemeWrapper(this, android.R.style.Theme_DeviceDefault);

        root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF111111);

        LinearLayout bar = new LinearLayout(ctx);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(0xFF202124);

        TextView drag = barButton(ctx, "::", null);
        installDrag(drag);
        bar.addView(drag);
        bar.addView(barButton(ctx, "<", v -> { if (web.canGoBack()) web.goBack(); }));
        bar.addView(barButton(ctx, ">", v -> { if (web.canGoForward()) web.goForward(); }));
        bar.addView(barButton(ctx, "R", v -> web.reload()));

        urlField = new EditText(ctx);
        urlField.setSingleLine(true);
        urlField.setTextSize(13);
        urlField.setTextColor(Color.WHITE);
        urlField.setHintTextColor(0xFF9AA0A6);
        urlField.setHint("URL atau kata pencarian");
        urlField.setSelectAllOnFocus(true);
        urlField.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        urlField.setImeOptions(EditorInfo.IME_ACTION_GO | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        urlField.setOnEditorActionListener((v, actionId, event) -> {
            load(v.getText().toString());
            return true;
        });
        bar.addView(urlField, new LinearLayout.LayoutParams(0, dp(44), 1f));

        pcButton = barButton(ctx, "PC", v -> {
            setDesktop(!desktop);
            web.reload();
        });
        bar.addView(pcButton);
        bar.addView(barButton(ctx, "MODE", v -> {
            mode = Mode.values()[(mode.ordinal() + 1) % Mode.values().length];
            applyMode();
        }));
        bar.addView(barButton(ctx, "X", v -> hide()));

        web = new WebView(ctx);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);
        CookieManager.getInstance().setAcceptCookie(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, true);

        defaultUa = s.getUserAgentString();
        desktopUa = defaultUa.replaceAll("\\(Linux; Android[^)]*\\)", "(X11; Linux x86_64)").replace(" Mobile", "");

        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                String sc = request.getUrl().getScheme();
                return !("http".equals(sc) || "https".equals(sc)); // block intent:, file:, etc.
            }

            @Override
            public void doUpdateVisitedHistory(WebView view, String url, boolean isReload) {
                if (!urlField.hasFocus()) urlField.setText(url);
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onShowCustomView(View view, CustomViewCallback callback) {
                customView = view;
                customCallback = callback;
                content.addView(view, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                web.setVisibility(View.INVISIBLE);
            }

            @Override
            public void onHideCustomView() {
                if (customView == null) return;
                content.removeView(customView);
                customView = null;
                web.setVisibility(View.VISIBLE);
                if (customCallback != null) customCallback.onCustomViewHidden();
                customCallback = null;
            }
        });

        content = new FrameLayout(ctx);
        content.addView(web, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        root.addView(bar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(content, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        lp = new WindowManager.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.START;
        lp.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE;
    }

    @SuppressWarnings("deprecation")
    private void applyMode() {
        if (lp == null) return;
        DisplayMetrics dm = new DisplayMetrics();
        wm.getDefaultDisplay().getRealMetrics(dm);
        int w = dm.widthPixels;
        int h = dm.heightPixels;
        switch (mode) {
            case FULL:
                lp.width = ViewGroup.LayoutParams.MATCH_PARENT;
                lp.height = ViewGroup.LayoutParams.MATCH_PARENT;
                lp.x = 0;
                lp.y = 0;
                break;
            case MINI:
                lp.width = Math.min(w, dp(330));
                lp.height = Math.min(h, dp(230));
                lp.x = w - lp.width - dp(8);
                lp.y = h - lp.height - dp(8);
                break;
            default:
                lp.width = (int) (w * 0.75f);
                lp.height = (int) (h * 0.75f);
                lp.x = (w - lp.width) / 2;
                lp.y = (h - lp.height) / 2;
        }
        urlField.setVisibility(mode == Mode.MINI ? View.GONE : View.VISIBLE);
        if (visible) wm.updateViewLayout(root, lp);
    }

    private void show() {
        if (visible) return;
        applyMode();
        wm.addView(root, lp);
        visible = true;
    }

    private void hide() {
        if (!visible) return;
        wm.removeView(root);
        visible = false;
    }

    private void load(String input) {
        String u = input == null ? "" : input.trim();
        if (u.isEmpty()) return;
        if (u.matches("^[a-zA-Z][a-zA-Z0-9+.-]*://.*")) {
            if (!(u.startsWith("http://") || u.startsWith("https://"))) return; // only web pages
        } else if (u.contains(" ") || !u.contains(".")) {
            u = "https://duckduckgo.com/?q=" + Uri.encode(u);
        } else {
            u = "https://" + u;
        }
        web.loadUrl(u);
    }

    private void setDesktop(boolean on) {
        desktop = on;
        WebSettings s = web.getSettings();
        s.setUserAgentString(on ? desktopUa : defaultUa);
        s.setUseWideViewPort(on);
        s.setLoadWithOverviewMode(on);
        pcButton.setTextColor(on ? 0xFF8AB4F8 : Color.WHITE);
    }

    // ---------------------------------------------------------------- helpers

    private TextView barButton(Context ctx, String label, View.OnClickListener l) {
        TextView t = new TextView(ctx);
        t.setText(label);
        t.setTextColor(Color.WHITE);
        t.setTextSize(14);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(10), 0, dp(10), 0);
        t.setMinHeight(dp(44));
        if (l != null) t.setOnClickListener(l);
        return t;
    }

    private void installDrag(View handle) {
        handle.setOnTouchListener(new View.OnTouchListener() {
            private int startX, startY;
            private float downX, downY;

            @Override
            public boolean onTouch(View v, MotionEvent e) {
                if (mode == Mode.FULL) return true;
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        startX = lp.x;
                        startY = lp.y;
                        downX = e.getRawX();
                        downY = e.getRawY();
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        lp.x = startX + (int) (e.getRawX() - downX);
                        lp.y = startY + (int) (e.getRawY() - downY);
                        if (visible) wm.updateViewLayout(root, lp);
                        return true;
                    default:
                        return true;
                }
            }
        });
    }

    private void startAsForeground() {
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(
                "webhub", "WebHub overlay", NotificationManager.IMPORTANCE_LOW));
        Notification n = new Notification.Builder(this, "webhub")
                .setContentTitle("WebHub overlay aktif")
                .setContentText("Menunggu perintah dari Minecraft (port " + PORT + ")")
                .setSmallIcon(android.R.drawable.ic_media_play)
                .setOngoing(true)
                .build();
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
        } else {
            startForeground(1, n);
        }
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }
}
