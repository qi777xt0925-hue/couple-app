package com.mongle.couple;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONObject;

/** 웹앱이 넘겨 준 상태(연결 코드, 계정, 가장 최근 편지)를 폰에 적어 둔다. 위젯과 백그라운드 확인이 여기서 읽는다. */
final class Store {
    private Store() {}

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("mongle", Context.MODE_PRIVATE);
    }

    static JSONObject state(Context c) {
        try { return new JSONObject(prefs(c).getString("state", "{}")); } catch (Exception e) { return new JSONObject(); }
    }

    static void saveState(Context c, JSONObject s) {
        prefs(c).edit().putString("state", s.toString()).apply();
    }

    /** 이미 본(앱에서 봤거나 알림을 띄운) 편지 id. 같은 편지로 두 번 알리지 않으려고 둔다. */
    static long seen(Context c) { return prefs(c).getLong("seen", 0); }
    static void setSeen(Context c, long id) { prefs(c).edit().putLong("seen", id).apply(); }
}
