package com.mongle.couple;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.Base64;
import android.view.View;
import android.widget.RemoteViews;

import org.json.JSONObject;

import java.util.Calendar;

/** 홈 화면 위젯: 상대가 남긴 가장 최근 한마디·편지. */
public class LetterWidget extends AppWidgetProvider {

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        for (int id : ids) m.updateAppWidget(id, build(c));
        Refresh.schedule(c);
        Refresh.runNow(c);        // 위젯이 다시 그려질 때 서버도 한 번 확인한다
    }

    static void updateAll(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        int[] ids = m.getAppWidgetIds(new ComponentName(c, LetterWidget.class));
        if (ids.length > 0) m.updateAppWidget(ids, build(c));
    }

    private static RemoteViews build(Context c) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget);
        JSONObject s = Store.state(c), w = s.optJSONObject("w");
        String you = s.optString("you", "상대");
        v.setViewVisibility(R.id.doodle, View.GONE);
        if (s.optString("code").isEmpty()) {
            v.setTextViewText(R.id.label, "오늘의 한마디");
            v.setTextViewText(R.id.text, "앱을 열어 상대와 연결해 주세요");
            v.setTextViewText(R.id.foot, "");
        } else if (w == null) {
            v.setTextViewText(R.id.label, "오늘의 한마디");
            v.setTextViewText(R.id.text, "아직 받은 게 없어요");
            v.setTextViewText(R.id.foot, "먼저 한마디 남겨 볼까요?");
        } else {
            Bitmap pic = doodle(w.optString("img"));
            String ago = ago(w.optLong("t")), kind = pic != null ? "낙서" : w.optInt("n") == 1 ? "한마디" : "편지";
            v.setTextViewText(R.id.label, ("오늘".equals(ago) ? "오늘의 " : "최근 ") + kind);
            v.setTextViewText(R.id.text, pic != null ? you + " 님이 그렸어요" : w.optString("text"));
            if (pic != null) { v.setImageViewBitmap(R.id.doodle, pic); v.setViewVisibility(R.id.doodle, View.VISIBLE); }
            v.setTextViewText(R.id.foot, ago + " · " + you);
        }
        int dd = dday(s.optString("since"));
        if (dd > 0 && !s.optString("code").isEmpty()) v.setTextViewText(R.id.foot, (w == null ? "" : ago(w.optLong("t")) + " · " + you + " · ") + "D+" + dd);
        Intent open = new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        v.setOnClickPendingIntent(R.id.root, PendingIntent.getActivity(c, 0, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
        return v;
    }

    /** 낙서(작은 투명 PNG, base64). 이상한 값이면 그림 없이 글자만 보여 준다. */
    private static Bitmap doodle(String b64) {
        if (b64 == null || b64.isEmpty() || b64.length() > 60000) return null;
        try {
            byte[] raw = Base64.decode(b64, Base64.DEFAULT);
            Bitmap bm = BitmapFactory.decodeByteArray(raw, 0, raw.length);
            return bm != null && bm.getWidth() <= 512 && bm.getHeight() <= 512 ? bm : null;
        } catch (Exception e) { return null; }
    }

    /** 처음 만난 날(yyyy-MM-dd)부터 며칠째인지. 만난 날이 1일. 값이 없거나 이상하면 0. */
    /** 오늘이 처음 만난 날과 같은 월·일(1년 이상 지난)인지. */
    static boolean isYearly(String since) {
        try {
            String[] p = since.split("-"); Calendar a = Calendar.getInstance();
            return a.get(Calendar.YEAR) > Integer.parseInt(p[0]) && a.get(Calendar.MONTH) == Integer.parseInt(p[1]) - 1 && a.get(Calendar.DAY_OF_MONTH) == Integer.parseInt(p[2]);
        } catch (Exception e) { return false; }
    }

    static int dday(String since) {
        try {
            String[] p = since.split("-");
            Calendar a = Calendar.getInstance(), b = Calendar.getInstance();
            b.set(Integer.parseInt(p[0]), Integer.parseInt(p[1]) - 1, Integer.parseInt(p[2]));
            for (Calendar x : new Calendar[]{a, b}) { x.set(Calendar.HOUR_OF_DAY, 0); x.set(Calendar.MINUTE, 0); x.set(Calendar.SECOND, 0); x.set(Calendar.MILLISECOND, 0); }
            long d = Math.round((a.getTimeInMillis() - b.getTimeInMillis()) / 86400000.0) + 1;
            return d > 0 ? (int) d : 0;
        } catch (Exception e) { return 0; }
    }

    private static String ago(long t) {
        Calendar a = Calendar.getInstance(), b = Calendar.getInstance();
        b.setTimeInMillis(t);
        for (Calendar x : new Calendar[]{a, b}) { x.set(Calendar.HOUR_OF_DAY, 0); x.set(Calendar.MINUTE, 0); x.set(Calendar.SECOND, 0); x.set(Calendar.MILLISECOND, 0); }
        long d = Math.round((a.getTimeInMillis() - b.getTimeInMillis()) / 86400000.0);
        return d <= 0 ? "오늘" : d == 1 ? "어제" : d + "일 전";
    }
}
