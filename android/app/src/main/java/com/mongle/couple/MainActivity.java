package com.mongle.couple;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.app.AlertDialog;
import android.text.InputType;
import android.webkit.JsPromptResult;
import android.webkit.JsResult;
import android.webkit.WebChromeClient;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

/** 웹앱을 그대로 띄우는 껍데기. 화면은 웹(깃허브 페이지)에서 오므로 웹을 고치면 앱도 같이 바뀐다. */
public class MainActivity extends Activity {
    static final String HOME = "https://qi777xt0925-hue.github.io/couple-app/";
    private WebView web;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        web = new WebView(this);
        // 안드로이드 15부터 화면이 상태 표시줄·내비게이션 바 아래까지 그려진다. 그만큼 안쪽 여백을 줘서 글자가 가려지지 않게 한다.
        android.widget.FrameLayout root = new android.widget.FrameLayout(this);
        root.setBackgroundColor(0xFFFFF7F1);
        root.addView(web, new android.widget.FrameLayout.LayoutParams(-1, -1));
        setContentView(root);
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            root.setOnApplyWindowInsetsListener((v, in) -> {
                android.graphics.Insets b = in.getInsets(android.view.WindowInsets.Type.systemBars() | android.view.WindowInsets.Type.displayCutout() | android.view.WindowInsets.Type.ime());
                v.setPadding(b.left, b.top, b.right, b.bottom);
                return android.view.WindowInsets.CONSUMED;
            });
            android.view.WindowInsetsController ic = getWindow().getInsetsController();
            int light = android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            if (ic != null) ic.setSystemBarsAppearance(light, light);
        }
        WebSettings st = web.getSettings();
        st.setJavaScriptEnabled(true);
        st.setDomStorageEnabled(true);
        st.setDatabaseEnabled(true);
        web.addJavascriptInterface(new Bridge(this), "Mongle");
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onConsoleMessage(android.webkit.ConsoleMessage m) {      // 웹 쪽 오류를 폰 기록에 남긴다(문제 찾기용)
                android.util.Log.d("mongle-web", m.messageLevel() + " " + m.message() + " @" + m.lineNumber());
                return true;
            }

            // 기본 창은 제목에 웹 주소가 나와서, 주소 없는 창으로 바꾼다
            @Override
            public boolean onJsAlert(WebView v, String url, String msg, final JsResult r) {
                new AlertDialog.Builder(MainActivity.this).setMessage(msg)
                        .setPositiveButton("확인", (d, w) -> r.confirm())
                        .setOnCancelListener(d -> r.cancel()).show();
                return true;
            }

            @Override
            public boolean onJsConfirm(WebView v, String url, String msg, final JsResult r) {
                new AlertDialog.Builder(MainActivity.this).setMessage(msg)
                        .setPositiveButton("확인", (d, w) -> r.confirm())
                        .setNegativeButton("취소", (d, w) -> r.cancel())
                        .setOnCancelListener(d -> r.cancel()).show();
                return true;
            }

            @Override
            public boolean onJsPrompt(WebView v, String url, String msg, String def, final JsPromptResult r) {
                final EditText in = new EditText(MainActivity.this);
                in.setInputType(InputType.TYPE_CLASS_TEXT);
                in.setSingleLine(true);
                if (def != null) { in.setText(def); in.setSelection(def.length()); }
                FrameLayout box = new FrameLayout(MainActivity.this);
                int pad = (int) (20 * getResources().getDisplayMetrics().density);
                box.setPadding(pad, pad / 2, pad, 0);
                box.addView(in);
                new AlertDialog.Builder(MainActivity.this).setTitle(msg).setView(box)
                        .setPositiveButton("확인", (d, w) -> r.confirm(in.getText().toString()))
                        .setNegativeButton("취소", (d, w) -> r.cancel())
                        .setOnCancelListener(d -> r.cancel()).show();
                return true;
            }
        });
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest req) {
                String url = req.getUrl().toString();
                if (url.startsWith(HOME)) return false;
                try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); } catch (Exception ignored) {}   // 지도 등 바깥 링크는 바깥 앱으로
                return true;
            }

            @Override
            public void onReceivedError(WebView v, WebResourceRequest req, WebResourceError err) {
                android.util.Log.d("mongle-web", "load error " + err.getErrorCode() + " " + err.getDescription() + " " + req.getUrl());
                if (!req.isForMainFrame()) return;
                String html = "<meta name=viewport content='width=device-width,initial-scale=1'>"
                        + "<body style='font-family:sans-serif;background:#fff7f1;color:#4a3730;text-align:center;padding:80px 24px'>"
                        + "<h3>인터넷에 연결되지 않았어요</h3><p>연결을 확인하고 다시 눌러 주세요.</p>"
                        + "<a href='" + HOME + "' style='display:inline-block;background:#f59f80;color:#fff;padding:12px 24px;border-radius:14px;text-decoration:none;font-weight:700'>다시 열기</a></body>";
                v.loadDataWithBaseURL(HOME, html, "text/html", "utf-8", null);
            }
        });

        why("create saved=" + (saved != null), getIntent());
        String start = startUrl(getIntent());
        android.util.Log.d("mongle-web", "open start=" + start);
        if (saved != null) {
            web.restoreState(saved);
            // 시스템이 앱을 정리했다가 되살린 경우에도, 알림을 눌러 온 것이면 그 자리(#qa, #letter=…)로 간다
            if (start.contains("#")) web.loadUrl(start);
        } else web.loadUrl(start);

        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        Refresh.schedule(this);
    }

    /** 초대 링크(?c=코드)로 열렸으면 그 주소를, 아니면 첫 화면을 연다. */
    /** 알림으로 열렸을 때 무엇을 받았는지 기록(원인 확인용). */
    private void why(String where, Intent in) {
        try {
            StringBuilder ids = new StringBuilder();
            for (android.service.notification.StatusBarNotification n : ((android.app.NotificationManager) getSystemService(NOTIFICATION_SERVICE)).getActiveNotifications()) ids.append(n.getId()).append(',');
            android.content.SharedPreferences p = Store.prefs(this);
            android.util.Log.d("mongle-web", "open " + where + " action=" + (in == null ? null : in.getAction()) + " data=" + (in == null ? null : in.getData()) + " n=" + (in != null && in.getBooleanExtra("n", false))
                    + " link=" + p.getString("link", null) + " age=" + (System.currentTimeMillis() - p.getLong("linkT", 0)) / 1000 + "s shown=" + ids);
        } catch (Exception ignored) {}
    }

    private String startUrl(Intent in) {
        Uri d = in == null ? null : in.getData();
        android.content.SharedPreferences p = Store.prefs(this);
        String link = p.getString("link", null);
        boolean fresh = link != null && System.currentTimeMillis() - p.getLong("linkT", 0) < 12 * 3600 * 1000L;
        if (d != null && d.toString().startsWith(HOME)) { if (link != null) p.edit().remove("link").apply(); return d.toString(); }
        // 알림을 눌러 열었는데 주소가 안 붙어 온 경우(알림 묶음): 적어 둔 곳으로 간다. 아이콘으로 연 것은 건드리지 않는다
        if (in != null && in.getBooleanExtra("n", false) && fresh) { p.edit().remove("link").apply(); return HOME + link; }
        return HOME;
    }

    /**
     * 알림이 여러 개 묶여 있으면, 묶음을 눌렀을 때 주소 없이 앱만 열린다(안드로이드 15 에서 확인).
     * 질문 알림을 띄운 뒤 12시간 안에 앱이 앞에 나오면 오늘의 질문 칸으로 한 번 보낸다. 편지 쓰기 창은 스스로 열지 않는다.
     */
    /** 앱 화면이 지금 보이는지(뒤로 내려가 있으면 false). */
    static volatile boolean front = false;

    @Override
    protected void onPause() { super.onPause(); front = false; Refresh.fast(this, true); }

    @Override
    protected void onResume() {
        super.onResume();
        front = true;
        why("resume", getIntent());
        try {
            android.content.SharedPreferences p = Store.prefs(this);
            if (!"#qa".equals(p.getString("link", null)) || System.currentTimeMillis() - p.getLong("linkT", 0) > 12 * 3600 * 1000L) return;
            // 묶음을 누르면 알림은 이미 지워지고 앱 아이콘을 누른 것과 똑같은 신호로 열린다(기록으로 확인) → 구분할 수 없으니
            // 질문 알림을 띄운 뒤 처음 앱이 앞에 나올 때 한 번만 질문 칸으로 보낸다. 이미 답했으면 화면 쪽에서 무시한다.
            p.edit().remove("link").apply();
            ((android.app.NotificationManager) getSystemService(NOTIFICATION_SERVICE)).cancel(2);
            web.loadUrl(HOME + "#qa");
        } catch (Exception ignored) {}
    }

    @Override
    protected void onNewIntent(Intent in) {
        super.onNewIntent(in);
        why("newIntent", in);
        String u = startUrl(in);
        if (in.getData() != null || !u.equals(HOME)) web.loadUrl(u);
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        web.saveState(out);
    }

    @Override
    public void onBackPressed() {
        if (web.canGoBack()) web.goBack(); else super.onBackPressed();
    }
}
