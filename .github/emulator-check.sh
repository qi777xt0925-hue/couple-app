#!/bin/bash
# 에뮬레이터 안에서: 설치 → 실행 → 화면 찍기 → 죽은 기록 찾기
set -u
mkdir -p emu-out
# 화면에 보이는 글자를 찾아 그 가운데를 누른다(좌표가 달라져도 되게). 못 찾으면 1을 돌려준다
tap_text() {
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb shell cat /sdcard/ui.xml > emu-out/ui.xml 2>/dev/null || return 1
  local B; B=$(grep -o "text=\"[^\"]*$1[^\"]*\"[^>]*bounds=\"[^\"]*\"" emu-out/ui.xml | grep -o '\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]' | head -1)
  [ -n "$B" ] || { echo "못 찾음: $1"; return 1; }
  set -- $(echo "$B" | tr -c '0-9' ' '); adb shell input tap $(( ($1+$3)/2 )) $(( ($2+$4)/2 )); echo "누름: $B"
}
adb install -r android/app/build/outputs/apk/debug/app-debug.apk
adb shell pm grant com.mongle.couple android.permission.POST_NOTIFICATIONS || true
# 에뮬레이터가 느려서 뜨는 "응답 없음" 창이 화면을 가리지 않게
adb shell settings put global hide_error_dialogs 1 || true
sleep 40
adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS || true
adb logcat -c
adb shell am start -W -n com.mongle.couple/.MainActivity
sleep 25
adb exec-out screencap -p > emu-out/1-first.png
adb shell dumpsys window | grep -i "mCurrentFocus" > emu-out/focus.txt || true
# 안내 건너뛰기(pixel_6 1080x2400 기준 좌표) → 이름 창 → 창 밖을 눌러 닫기 → 홈 → 아래로 → 아래 탭들
adb shell input tap 540 1862; sleep 4
adb exec-out screencap -p > emu-out/2-after-skip.png
adb shell input tap 540 250; sleep 3
adb exec-out screencap -p > emu-out/3-home.png
# 한마디 칸을 눌러 키보드를 띄운다: 입력 칸이 키보드에 가려지지 않는지, 글자가 들어가는지
adb shell input tap 370 1420; sleep 4
adb shell input text "hello"; sleep 2
adb exec-out screencap -p > emu-out/3a-keyboard.png
adb shell dumpsys input_method | grep -o "mInputShown=[a-z]*" | head -1 > emu-out/keyboard.txt || true
cat emu-out/keyboard.txt
if grep -q "mInputShown=true" emu-out/keyboard.txt; then adb shell input keyevent KEYCODE_BACK; sleep 3; fi
adb exec-out screencap -p > emu-out/3a-keyboard-closed.png
# 한마디를 남기고 → 연결 전이라 뜨는 "초대 보내고 전하기" → 폰의 공유 창이 뜨는지
tap_text "남기기" || adb shell input keyevent KEYCODE_ENTER; sleep 4
if adb shell dumpsys input_method | grep -q "mInputShown=true"; then adb shell input keyevent KEYCODE_BACK; sleep 3; fi
adb exec-out screencap -p > emu-out/3a2-note-left.png
# 초대를 누르면 서버에 시험용 문서가 하나 생기므로, 일부러 켰을 때만 한다(SHARE_CHECK=1)
if [ "${SHARE_CHECK:-}" = 1 ] && tap_text "초대 보내고"; then
  sleep 5
  adb exec-out screencap -p > emu-out/3a3-share-sheet.png
  adb shell dumpsys window | grep -i "mCurrentFocus" > emu-out/share-focus.txt || true
  cat emu-out/share-focus.txt
  grep -qi "mongle" emu-out/share-focus.txt || { adb shell input keyevent KEYCODE_BACK; sleep 3; }
  # 상대가 들어와 한마디를 남기고 질문에 답하면, 앱을 열지 않아도 알림이 오는지(서버를 거치는 진짜 경로)
  sleep 4; adb shell input keyevent KEYCODE_HOME; sleep 3      # 앱을 끄지 않고 뒤로만 보낸다(가장 흔한 상태)
  adb shell cmd jobscheduler run -f com.mongle.couple 1 || true; sleep 10     # 상대가 들어오기 전 상태를 한 번 확인해 둔다(하트 기준점)
  CODE=$(adb shell run-as com.mongle.couple cat shared_prefs/mongle.xml | grep -o 'code&quot;:&quot;[A-Z0-9]*' | grep -o '[A-Z0-9]*$' | head -1)
  echo "초대 코드 길이: ${#CODE}"
  if [ -n "$CODE" ] && node .github/partner.mjs "$CODE" "$(adb shell date +%Y-%m-%d | tr -d '\r')"; then
    # 확인 작업을 돌리기 전: 뒤에 살아 있는 앱이 소식을 받아 스스로 알림을 띄우는지
    LIVE=""; for i in 1 2 3 4 5 6 7 8 9 10 11 12 13 14 15; do sleep 10; if adb shell dumpsys notification --noredact | grep -q "한마디를 남겼어요"; then LIVE=$((i*10)); break; fi; done
    [ -n "$LIVE" ] && echo "뒤에 둔 채(작업 전) 한마디 알림: ${LIVE}초 안에 뜸" || echo "뒤에 둔 채(작업 전) 한마디 알림: 150초 동안 없음"
    adb shell pidof com.mongle.couple | sed "s/^/앱 프로세스: /" || echo "앱 프로세스: 없음"
    adb shell cmd jobscheduler run -f com.mongle.couple 1 || true
    sleep 15
    adb shell cmd statusbar expand-notifications; sleep 3
    adb exec-out screencap -p > emu-out/3a4-partner-notifications.png
    adb shell cmd statusbar collapse
    adb shell dumpsys notification --noredact | grep -E "android.title|android.text" > emu-out/partner-notif.txt || true
    cat emu-out/partner-notif.txt
    grep -q "한마디를 남겼어요" emu-out/partner-notif.txt && echo "한마디 알림: 뜸" || { echo "한마디 알림이 뜨지 않았습니다"; NOTIF_FAIL=1; }
    grep -q "하트를 눌렀어요" emu-out/partner-notif.txt && echo "하트 알림: 뜸" || { echo "하트 알림이 뜨지 않았습니다"; NOTIF_FAIL=1; }
    grep -q "오늘의 질문에 답했어요" emu-out/partner-notif.txt && echo "질문 알림: 뜸" || { echo "질문 알림이 뜨지 않았습니다"; NOTIF_FAIL=1; }
    # 질문 알림을 실제로 눌러서 오늘의 질문 칸으로 가는지 (묶여 있으면 첫 탭은 펼치기)
    adb shell cmd statusbar expand-notifications; sleep 3
    # 묶음을 펼치지 않고 그대로 누른다(실제로 가장 흔한 누르기)
    adb exec-out screencap -p > emu-out/3a6a-expanded.png
    tap_text "질문에 답했어요" || true; sleep 4
    adb shell dumpsys window | grep mCurrentFocus | grep -q mongle || { tap_text "질문에 답했어요" || true; sleep 4; }
    sleep 8
    adb shell dumpsys window | grep mCurrentFocus > emu-out/qa-tap-focus.txt || true; cat emu-out/qa-tap-focus.txt
    adb exec-out screencap -p > emu-out/3a6-after-qa-tap.png
    adb logcat -d -s mongle-web | grep -c "qa deep link" | sed "s/^/질문 칸 이동 신호: /" || true
    adb shell cmd statusbar collapse
  else NOTIF_FAIL=1; fi
  adb shell am start -W -n com.mongle.couple/.MainActivity; sleep 12
  adb exec-out screencap -p > emu-out/3a5-after-partner.png
fi
# 위젯 추가하기 → 시스템의 추가 창이 뜨는지 → 자동으로 추가 → 홈 화면에 놓인 위젯
tap_text "위젯 추가하기" || adb shell input tap 204 1855; sleep 5
adb exec-out screencap -p > emu-out/3b-pin-dialog.png
adb shell uiautomator dump /sdcard/pin.xml >/dev/null 2>&1; adb shell cat /sdcard/pin.xml > emu-out/pin-dialog.xml || true
B=$(grep -o 'text="Add to home screen"[^>]*bounds="[^"]*"' emu-out/pin-dialog.xml | grep -o '\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]' | head -1)
echo "pin button: $B"
if [ -n "$B" ]; then set -- $(echo $B | tr -c '0-9' ' '); adb shell input tap $(( ($1+$3)/2 )) $(( ($2+$4)/2 )); sleep 5; adb shell input keyevent KEYCODE_HOME; sleep 4; adb exec-out screencap -p > emu-out/3c-widget-on-home.png; adb shell am start -W -n com.mongle.couple/.MainActivity; sleep 6; else adb shell input keyevent KEYCODE_BACK; sleep 2; fi
adb shell input swipe 540 1900 540 500 400; sleep 2
adb shell input swipe 540 1900 540 500 400; sleep 2
adb exec-out screencap -p > emu-out/4-home-bottom.png
# 질문 알림을 누른 것처럼(#qa) 열면 오늘의 질문 칸으로 가는지
adb shell input swipe 540 600 540 2000 200; sleep 2
adb shell am start -W -n com.mongle.couple/.MainActivity -a android.intent.action.VIEW -d "https://qi777xt0925-hue.github.io/couple-app/#qa"; sleep 5
adb exec-out screencap -p > emu-out/4b-qa-deeplink.png
adb shell input tap 405 2270; sleep 3
adb exec-out screencap -p > emu-out/5-tab2.png
# 코스를 실제로 짜 본다(앱 안에서 지도 검색이 되는지)
tap_text "코스 짜줘" || adb shell input tap 306 1875; sleep 20
adb exec-out screencap -p > emu-out/5b-course.png
# 그림으로 공유 → 폰의 공유 창에 그림이 붙는지
if tap_text "그림으로 공유"; then sleep 8; adb exec-out screencap -p > emu-out/5d-share-image.png; adb shell dumpsys window | grep -i "mCurrentFocus" > emu-out/share-image-focus.txt || true; cat emu-out/share-image-focus.txt; grep -qi "mongle" emu-out/share-image-focus.txt || { adb shell input keyevent KEYCODE_BACK; sleep 3; }; fi
adb shell input swipe 540 1700 540 700 400; sleep 2
adb exec-out screencap -p > emu-out/5c-course-more.png
adb shell input tap 880 2270; sleep 3
adb exec-out screencap -p > emu-out/6-tab3.png
# 연결된 상태를 흉내 낸다: 받은 한마디 + 오늘이 기념일 → 위젯이 그 글을 보여 주고, 기념일 알림이 뜨는지
adb shell input keyevent KEYCODE_HOME; sleep 3
adb shell am kill com.mongle.couple; sleep 2
T=$(adb shell date +%Y-%m-%d | tr -d '\r')
NOW=$(( $(date +%s) * 1000 ))
STATE="{\"code\":\"TEST01\",\"you\":\"민수\",\"since\":\"2026-09-08\",\"w\":{\"id\":1,\"t\":$NOW,\"text\":\"오늘도 고생했어 🫶\",\"n\":1},\"days\":[{\"d\":\"$T\",\"n\":\"100일\"}]}"
ESC=$(printf '%s' "$STATE" | sed 's/&/\&amp;/g; s/"/\&quot;/g; s/</\&lt;/g')
printf "<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map>\n    <string name=\"state\">%s</string>\n</map>\n" "$ESC" > emu-out/mongle.xml
adb push emu-out/mongle.xml /data/local/tmp/mongle.xml
adb shell run-as com.mongle.couple cp /data/local/tmp/mongle.xml shared_prefs/mongle.xml
adb shell cmd jobscheduler run -f com.mongle.couple 1 > emu-out/job-run-linked.txt 2>&1 || true
sleep 10
adb exec-out screencap -p > emu-out/7-home-page-a.png
adb shell input swipe 900 1200 200 1200 200; sleep 3
adb exec-out screencap -p > emu-out/7-home-page-b.png
adb shell dumpsys appwidget > emu-out/appwidget-all.txt || true
# 낙서를 받은 상태: 위젯에 그림이 그려지는지
adb shell am kill com.mongle.couple; sleep 2
IMG=$(python3 .github/doodle.py)
echo "doodle bytes: ${#IMG}"
STATE2="{\"code\":\"TEST01\",\"you\":\"민수\",\"since\":\"2026-09-08\",\"w\":{\"id\":2,\"t\":$NOW,\"text\":\"낙서\",\"n\":1,\"img\":\"$IMG\"}}"
ESC2=$(printf '%s' "$STATE2" | sed 's/&/\&amp;/g; s/"/\&quot;/g; s/</\&lt;/g')
printf "<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map>\n    <string name=\"state\">%s</string>\n</map>\n" "$ESC2" > emu-out/mongle2.xml
adb push emu-out/mongle2.xml /data/local/tmp/mongle2.xml
adb shell run-as com.mongle.couple cp /data/local/tmp/mongle2.xml shared_prefs/mongle.xml
adb shell cmd jobscheduler run -f com.mongle.couple 1 || true
sleep 10
adb exec-out screencap -p > emu-out/9-widget-doodle.png
adb shell cmd statusbar expand-notifications; sleep 3
adb exec-out screencap -p > emu-out/8-notification.png
adb shell cmd statusbar collapse
adb shell dumpsys notification --noredact | grep -A40 "pkg=com.mongle.couple" > emu-out/notif.txt || true
grep -q "100일" emu-out/notif.txt && echo "기념일 알림: 뜸" || { echo "기념일 알림이 뜨지 않았습니다"; NOTIF_FAIL=1; }
# 기념일 3일 전 알림 → 누르면 그날 열리는 편지 쓰기가 열리는지
adb shell am kill com.mongle.couple; sleep 2
D3=$(date -u -d "+3 days" +%F)
STATE3="{\"code\":\"TEST01\",\"you\":\"민수\",\"since\":\"2026-09-08\",\"days\":[{\"d\":\"$D3\",\"n\":\"200일\"}]}"
ESC3=$(printf '%s' "$STATE3" | sed 's/&/\&amp;/g; s/"/\&quot;/g; s/</\&lt;/g')
printf "<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map>\n    <string name=\"state\">%s</string>\n</map>\n" "$ESC3" > emu-out/mongle3.xml
adb push emu-out/mongle3.xml /data/local/tmp/mongle3.xml
adb shell run-as com.mongle.couple cp /data/local/tmp/mongle3.xml shared_prefs/mongle.xml
adb shell cmd jobscheduler run -f com.mongle.couple 1 || true
sleep 10
adb shell dumpsys notification --noredact | grep -E "android.title|android.text" > emu-out/notif3.txt || true
grep -q "3일 남았어요" emu-out/notif3.txt && echo "3일 전 알림: 뜸" || { echo "3일 전 알림이 뜨지 않았습니다"; NOTIF_FAIL=1; }
adb shell cmd statusbar expand-notifications; sleep 3
adb exec-out screencap -p > emu-out/8a-before-anniv-tap.png
tap_text "3일 남았어요" || true; sleep 12
adb shell dumpsys window | grep mCurrentFocus || true
adb exec-out screencap -p > emu-out/8b-after-anniv-tap.png
adb shell cmd statusbar collapse
adb logcat -d -s mongle-web | grep -c "letter deep link" | sed "s/^/편지 쓰기 이동 신호: /" || true
adb shell input keyevent KEYCODE_HOME; sleep 2
# 위젯 제공자가 등록돼 있는지, 예약 작업이 걸렸는지
adb shell dumpsys appwidget | grep -i -A3 "mongle" > emu-out/appwidget.txt || true
adb shell dumpsys jobscheduler | grep -i -B2 -A12 "com.mongle.couple" > emu-out/jobs.txt || true
# 예약 작업을 지금 돌려 본다(연결 전이라 서버 확인 없이 끝나야 정상)
adb shell cmd jobscheduler run -f com.mongle.couple 1 > emu-out/job-run.txt 2>&1 || true
adb shell cmd jobscheduler run -f com.mongle.couple 2 >> emu-out/job-run.txt 2>&1 || true
sleep 6
# 인터넷이 끊긴 채로 앱을 새로 켜도 화면이 뜨는지(지하철·엘리베이터)
adb shell am kill com.mongle.couple; adb shell svc wifi disable; adb shell svc data disable; sleep 5
adb shell am start -W -n com.mongle.couple/.MainActivity; sleep 12
adb exec-out screencap -p > emu-out/10-offline.png
adb shell svc wifi enable; adb shell svc data enable; sleep 8
adb logcat -d > emu-out/logcat.txt
grep 'mongle-web' emu-out/logcat.txt > emu-out/web-console.txt || true
grep -n "FATAL EXCEPTION" -A25 emu-out/logcat.txt > emu-out/crash.txt || true
adb shell pidof com.mongle.couple > emu-out/pid.txt || true
echo "pid: $(cat emu-out/pid.txt)"; echo "crash lines: $(wc -l < emu-out/crash.txt)"
if grep -q "com.mongle.couple" emu-out/crash.txt; then echo "앱이 죽었습니다"; cat emu-out/crash.txt; exit 1; fi
[ -z "${NOTIF_FAIL:-}" ] || exit 1
[ -s emu-out/pid.txt ] || { echo "앱이 실행 중이 아닙니다"; exit 1; }
