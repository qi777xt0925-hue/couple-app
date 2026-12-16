package com.mongle.couple;

import android.content.Context;
import android.content.Intent;
import android.webkit.JavascriptInterface;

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
            if (w != null) Store.setSeen(ctx, w.optLong("id"));   // 앱이 열려 있을 때 온 건 알림을 따로 안 띄운다
            LetterWidget.updateAll(ctx);
        } catch (Exception ignored) {}
    }

    @JavascriptInterface
    public void share(String text) {
        Intent send = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text);
        ctx.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }
}
