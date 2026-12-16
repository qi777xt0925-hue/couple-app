package com.mongle.couple;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * 앱이 닫혀 있어도 15분쯤마다 서버를 확인해서 위젯을 고치고, 새 편지면 알림을 띄운다.
 * 웹앱이 넘겨 준 로그인 정보(갱신 토큰)로 Firestore 를 직접 읽는다. 푸시(FCM)가 아니라서 즉시는 아니다.
 */
public class Refresh extends JobService {
    private static final int PERIODIC = 1, ONCE = 2, FAST = 3;

    static void schedule(Context c) {
        try { scheduleInner(c); } catch (Exception ignored) {}   // 예약이 안 돼도 앱은 열려야 한다
    }

    private static void scheduleInner(Context c) {
        JobScheduler js = (JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        if (js.getPendingJob(PERIODIC) != null) return;
        js.schedule(new JobInfo.Builder(PERIODIC, new ComponentName(c, Refresh.class))
                .setPeriodic(15 * 60 * 1000L)
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPersisted(true)
                .build());
    }

    /**
     * 앱을 막 쓰고 나간 뒤 30분은 답장이 올 가능성이 높다 → 그동안은 1~2분마다 확인한다.
     * 푸시가 아니라서 평소에는 15분 간격인데, 주고받는 중에 답장 알림이 15분 늦으면 대화가 끊긴다.
     */
    static void fast(Context c, boolean start) {
        try {
            android.content.SharedPreferences p = Store.prefs(c);
            if (start) p.edit().putLong("fastUntil", System.currentTimeMillis() + 30 * 60 * 1000L).apply();
            else if (System.currentTimeMillis() > p.getLong("fastUntil", 0)) return;
            JobScheduler js = (JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
            long wait = start ? 60 * 1000L : 2 * 60 * 1000L;
            js.schedule(new JobInfo.Builder(FAST, new ComponentName(c, Refresh.class))
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .setMinimumLatency(wait).setOverrideDeadline(wait + 30 * 1000L)
                    .build());
        } catch (Exception ignored) {}
    }

    static void runNow(Context c) {
        try { runNowInner(c); } catch (Exception ignored) {}
    }

    private static void runNowInner(Context c) {
        JobScheduler js = (JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        js.schedule(new JobInfo.Builder(ONCE, new ComponentName(c, Refresh.class))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setOverrideDeadline(5000)
                .build());
    }

    @Override
    public boolean onStartJob(final JobParameters p) {
        new Thread(() -> {
            try { if (p.getJobId() != FAST || !MainActivity.front) check(getApplicationContext()); } catch (Exception ignored) {}
            if (p.getJobId() == FAST && !MainActivity.front) fast(getApplicationContext(), false);
            jobFinished(p, false);
        }).start();
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters p) { return false; }

    private static void check(Context c) throws Exception {
        JSONObject s = Store.state(c);
        String code = s.optString("code"), uid = s.optString("uid"), rt = s.optString("rt"), key = s.optString("key"), project = s.optString("project");
        LetterWidget.updateAll(c);                            // 인터넷이 안 돼도 D+일과 "오늘/어제"는 날짜에 맞게 다시 그린다
        dayNudge(c, s);                                       // 기념일·생일은 연결 전에도 알린다
        if (code.isEmpty() || uid.isEmpty() || rt.isEmpty() || key.isEmpty()) return;

        // 1) 갱신 토큰 → 잠깐 쓰는 로그인 토큰
        JSONObject tok = new JSONObject(http("POST", "https://securetoken.googleapis.com/v1/token?key=" + key, null,
                "grant_type=refresh_token&refresh_token=" + URLEncoder.encode(rt, "UTF-8")));
        String idToken = tok.getString("id_token");
        if (tok.has("refresh_token")) s.put("rt", tok.getString("refresh_token"));

        // 2) 우리 둘의 문서에서 편지 목록만 읽는다
        String url = "https://firestore.googleapis.com/v1/projects/" + project + "/databases/(default)/documents/couples/" + code
                + "?mask.fieldPaths=shared.letters&mask.fieldPaths=shared.names&mask.fieldPaths=shared.qa";
        JSONObject shared = new JSONObject(http("GET", url, idToken, null))
                .getJSONObject("fields").getJSONObject("shared").getJSONObject("mapValue").getJSONObject("fields");

        // 3) 상대가 보낸 것 중, 지금 열 수 있는 가장 최근 것
        String today = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
        JSONArray arr = shared.optJSONObject("letters") == null ? null : shared.getJSONObject("letters").getJSONObject("arrayValue").optJSONArray("values");
        JSONObject best = null;
        long bestT = -1, heartT = 0;
        for (int i = 0; arr != null && i < arr.length(); i++) {
            JSONObject f = arr.getJSONObject(i).getJSONObject("mapValue").getJSONObject("fields");
            if (uid.equals(str(f, "by"))) { if (f.optJSONObject("heart") != null && f.getJSONObject("heart").optBoolean("booleanValue")) heartT = Math.max(heartT, num(f, "t")); continue; }
            String open = str(f, "open");
            if (!open.isEmpty() && open.compareTo(today) > 0) continue;     // 아직 잠긴 편지
            long t = num(f, "t");
            if (t > bestT) { bestT = t; best = f; }
        }
        JSONObject names = shared.optJSONObject("names");
        if (names != null) {
            JSONObject nf = names.getJSONObject("mapValue").optJSONObject("fields");
            if (nf != null) for (java.util.Iterator<String> it = nf.keys(); it.hasNext(); ) {
                String k = it.next();
                if (!k.equals(uid) && !str(nf, k).isEmpty()) s.put("you", str(nf, k));
            }
        }
        nudges(c, s, shared, uid, today);
        if (!Store.prefs(c).contains("heartT")) Store.prefs(c).edit().putLong("heartT", heartT).apply();   // 설치 직후에는 예전 하트로 알리지 않는다
        else if (heartT > Store.prefs(c).getLong("heartT", 0)) {            // 내가 남긴 글에 상대가 하트를 눌렀다
            Store.prefs(c).edit().putLong("heartT", heartT).apply();
            post(c, 4, s.optString("you", "상대") + " 님이 하트를 눌렀어요 ❤️", "내가 남긴 한마디를 봤어요");
        }
        if (best == null) { s.remove("w"); Store.saveState(c, s); LetterWidget.updateAll(c); return; }

        long id = num(best, "id");
        JSONObject w = new JSONObject().put("id", id).put("t", bestT).put("text", str(best, "text")).put("n", (int) num(best, "n"));
        String img = str(best, "img");
        if (img.startsWith("data:image/png;base64,")) w.put("img", img.substring(22));
        s.put("w", w);
        Store.saveState(c, s);
        LetterWidget.updateAll(c);
        if (id != Store.seen(c)) { Store.setSeen(c, id); notifyNew(c, s.optString("you", "상대"), w); }
    }

    /** 편지 말고도 다시 열 이유 두 가지: 상대가 오늘의 질문에 먼저 답했을 때, 기념일 당일. 날짜마다 한 번만 알린다. */
    private static void nudges(Context c, JSONObject s, JSONObject shared, String uid, String today) {
        try {
            android.content.SharedPreferences p = Store.prefs(c);
            String you = s.optString("you", "상대");
            JSONObject qa = shared.optJSONObject("qa");
            if (qa != null && !today.equals(p.getString("qaNudge", ""))) {
                JSONObject f = qa.getJSONObject("mapValue").getJSONObject("fields");
                JSONObject a = f.optJSONObject("a") == null ? null : f.getJSONObject("a").getJSONObject("mapValue").optJSONObject("fields");
                boolean mine = false, yours = false;
                if (today.equals(str(f, "date")) && a != null) for (java.util.Iterator<String> it = a.keys(); it.hasNext(); ) {
                    String k = it.next(); boolean has = !str(a, k).isEmpty();
                    if (k.equals(uid)) mine = has; else yours |= has;
                }
                if (yours && !mine) { p.edit().putString("qaNudge", today).apply(); post(c, 2, you + " 님이 오늘의 질문에 답했어요", "나도 답하면 서로의 답이 보여요"); }
            }
            JSONArray days = s.optJSONArray("days");
            int d = days != null ? 0 : LetterWidget.dday(s.optString("since"));
            if (d > 0 && !today.equals(p.getString("annivNudge", "")) && (d % 100 == 0 || LetterWidget.isYearly(s.optString("since")))) {
                p.edit().putString("annivNudge", today).apply();
                post(c, 3, "오늘 우리 " + (d % 100 == 0 ? d + "일" : "기념일") + "이에요 🎉", you + " 님에게 한마디 남겨 볼까요?");
            }
        } catch (Exception ignored) {}
    }

    /** 웹앱이 넘겨 준 다가오는 기념일(100일 단위·주년·생일): 당일과 3일 전에 한 번씩 알린다. */
    private static void dayNudge(Context c, JSONObject s) {
        try {
            JSONArray days = s.optJSONArray("days");
            android.content.SharedPreferences p = Store.prefs(c);
            SimpleDateFormat fm = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
            String today = fm.format(new Date()), you = s.optString("you", "상대");
            if (days == null || today.equals(p.getString("annivNudge", ""))) return;
            long t0 = fm.parse(today).getTime();
            for (int i = 0; i < days.length(); i++) {
                JSONObject o = days.getJSONObject(i);
                long left = Math.round((fm.parse(o.optString("d")).getTime() - t0) / 86400000.0);
                String n = o.optString("n");
                if (left == 0) { p.edit().putString("annivNudge", today).apply(); post(c, 3, "오늘은 " + n + " 🎉", you + " 님에게 한마디 남겨 볼까요?"); return; }
                if (left == 3) { p.edit().putString("annivNudge", today).apply(); post(c, 3, n + "까지 3일 남았어요", "그날 열리는 편지를 미리 맡겨 둘까요?", "#letter=" + o.optString("d")); return; }
            }
        } catch (Exception ignored) {}
    }

    private static void post(Context c, int id, String title, String text) { post(c, id, title, text, id == 2 ? "#qa" : null); }

    /** link: 알림을 누르면 앱 안에서 바로 갈 곳(#qa 오늘의 질문, #letter=날짜 그날 열리는 편지 쓰기). */
    private static void post(Context c, int id, String title, String text, String link) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(new NotificationChannel("letter", "편지·한마디", NotificationManager.IMPORTANCE_DEFAULT));
        Intent open = new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("n", true);
        if (link != null) {
            open.setData(android.net.Uri.parse(MainActivity.HOME + link));
            // 알림이 묶여 있으면 다른 알림의 주소 없는 신호로 열릴 수 있다 → 갈 곳을 따로 적어 둔다
            Store.prefs(c).edit().putString("link", link).putLong("linkT", System.currentTimeMillis()).apply();
        }
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(c, "letter") : new Notification.Builder(c);
        b.setSmallIcon(R.drawable.ic_mail).setContentTitle(title).setContentText(text).setAutoCancel(true)
                .setContentIntent(PendingIntent.getActivity(c, id, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
        try { nm.notify(id, b.build()); } catch (Exception ignored) {}
    }

    static void notifyNew(Context c, String you, JSONObject w) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(new NotificationChannel("letter", "편지·한마디", NotificationManager.IMPORTANCE_DEFAULT));
        boolean note = w.optInt("n") == 1, pic = !w.optString("img").isEmpty();
        Intent open = new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("n", true);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(c, "letter") : new Notification.Builder(c);
        b.setSmallIcon(R.drawable.ic_mail)
                .setContentTitle(you + (pic ? " 님이 낙서를 남겼어요" : note ? " 님이 한마디를 남겼어요" : " 님의 편지가 도착했어요"))
                .setContentText(pic ? "홈 화면 위젯에서 볼 수 있어요" : note ? w.optString("text") : "눌러서 읽어 보세요")
                .setAutoCancel(true)
                .setContentIntent(PendingIntent.getActivity(c, 1, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
        try { nm.notify(1, b.build()); } catch (Exception ignored) {}
    }

    private static String str(JSONObject f, String k) {
        JSONObject v = f.optJSONObject(k);
        return v == null ? "" : v.optString("stringValue", "");
    }

    private static long num(JSONObject f, String k) {
        JSONObject v = f.optJSONObject(k);
        if (v == null) return 0;
        if (v.has("integerValue")) return Long.parseLong(v.optString("integerValue", "0"));
        return (long) v.optDouble("doubleValue", 0);
    }

    private static String http(String method, String url, String bearer, String form) throws Exception {
        HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
        h.setRequestMethod(method);
        h.setConnectTimeout(10000);
        h.setReadTimeout(10000);
        if (bearer != null) h.setRequestProperty("Authorization", "Bearer " + bearer);
        if (form != null) {
            h.setDoOutput(true);
            h.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
            try (OutputStream o = h.getOutputStream()) { o.write(form.getBytes("UTF-8")); }
        }
        if (h.getResponseCode() >= 400) throw new Exception("http " + h.getResponseCode());
        try (InputStream in = h.getInputStream()) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
            return out.toString("UTF-8");
        }
    }
}
