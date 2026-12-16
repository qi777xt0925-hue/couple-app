package com.mongle.couple;

import android.content.Context;
import android.content.Intent;
import android.content.ContentValues;
import android.net.Uri;
import android.os.Build;
import android.provider.MediaStore;
import android.util.Base64;
import android.webkit.JavascriptInterface;

import java.io.OutputStream;

import org.json.JSONObject;

/** 웹앱(index.html)이 window.Mongle 로 부르는 창구. */
final class Bridge {
    private final Context ctx;
    Bridge(Context c) { ctx = c.getApplicationContext(); }

    /** 웹앱이 지금 상태를 넘긴다 → 저장하고 위젯을 바로 고친다. */
    @JavascriptInterface
    public void sync(String json) {
        try {
            JSONObject s = new JSONObject(json);
            Store.saveState(ctx, s);
            JSONObject w = s.optJSONObject("w");
            if (w != null && w.optLong("id") != Store.seen(ctx)) {
                Store.setSeen(ctx, w.optLong("id"));
                // 화면에 떠 있을 때 온 건 알림을 안 띄운다. 뒤에 내려가 있을 때(화면은 안 보이는데 앱은 살아 있음) 온 건 지금 알린다.
                // 전에는 이때도 "봤다"고만 적어서, 앱을 뒤로 보내 둔 사람은 알림을 못 받았다.
                if (!MainActivity.front) Refresh.notifyNew(ctx, s.optString("you", "상대"), w);
            }
            LetterWidget.updateAll(ctx);
        } catch (Exception ignored) {}
    }

    /** 홈 화면에 위젯이 하나라도 놓여 있는지. */
    @JavascriptInterface
    public boolean hasWidget() {
        try { return android.appwidget.AppWidgetManager.getInstance(ctx).getAppWidgetIds(new android.content.ComponentName(ctx, LetterWidget.class)).length > 0; }
        catch (Exception e) { return true; }
    }

    /** 위젯을 홈 화면에 놓겠냐고 시스템 창으로 묻는다. 런처가 지원하지 않으면 false. */
    @JavascriptInterface
    public boolean pinWidget() {
        try {
            if (Build.VERSION.SDK_INT < 26) return false;
            android.appwidget.AppWidgetManager m = android.appwidget.AppWidgetManager.getInstance(ctx);
            return m.isRequestPinAppWidgetSupported() && m.requestPinAppWidget(new android.content.ComponentName(ctx, LetterWidget.class), null, null);
        } catch (Exception e) { return false; }
    }

    @JavascriptInterface
    public void share(String text) {
        Intent send = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text);
        ctx.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }

    /** 코스 그림(PNG, base64)을 사진첩에 넣고 공유 창을 연다. 안드로이드 10 미만은 글만 공유한다. */
    @JavascriptInterface
    public void shareImage(String b64, String text) {
        try {
            if (Build.VERSION.SDK_INT < 29) { share(text); return; }
            byte[] raw = Base64.decode(b64, Base64.DEFAULT);
            ContentValues cv = new ContentValues();
            cv.put(MediaStore.Images.Media.DISPLAY_NAME, "mongle-course-" + System.currentTimeMillis() + ".png");
            cv.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
            cv.put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Mongle");
            Uri uri = ctx.getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv);
            if (uri == null) { share(text); return; }
            try (OutputStream o = ctx.getContentResolver().openOutputStream(uri)) { o.write(raw); }
            Intent send = new Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri).putExtra(Intent.EXTRA_TEXT, text)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            ctx.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Exception e) { share(text); }
    }
}
