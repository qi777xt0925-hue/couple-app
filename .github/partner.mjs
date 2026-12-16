// 점검용: 상대 역할을 한다. 초대 코드로 들어가 한마디를 남기고 오늘의 질문에 답한다(앱이 알림을 띄우는지 보려고).
// 쓰는 법: node .github/partner.mjs <초대코드> <오늘 yyyy-MM-dd>
import { readFileSync } from 'node:fs';
const [code, today] = process.argv.slice(2);
const html = readFileSync('index.html', 'utf8');
const key = html.match(/apiKey: '([^']+)'/)[1], project = html.match(/projectId: '([^']+)'/)[1];
const j = async (url, opt) => { const r = await fetch(url, opt); const t = await r.text(); if (!r.ok) { console.log('실패', r.status, t.slice(0, 300)); process.exit(1); } return JSON.parse(t); };
const me = await j(`https://identitytoolkit.googleapis.com/v1/accounts:signUp?key=${key}`, { method: 'POST', headers: { 'content-type': 'application/json' }, body: JSON.stringify({ returnSecureToken: true }) });
const uid = me.localId, auth = { authorization: 'Bearer ' + me.idToken, 'content-type': 'application/json' };
const base = `https://firestore.googleapis.com/v1/projects/${project}/databases/(default)/documents`, name = `projects/${project}/databases/(default)/documents/couples/${code}`;
await j(`${base}:commit`, { method: 'POST', headers: auth, body: JSON.stringify({ writes: [{ transform: { document: name, fieldTransforms: [{ fieldPath: 'members', appendMissingElements: { values: [{ stringValue: uid }] } }] } }] }) });
console.log('들어감');
const now = Date.now(), S = v => ({ stringValue: v }), I = v => ({ integerValue: String(v) });
const letter = { mapValue: { fields: { id: I(now), t: I(now), by: S(uid), text: S('점검: 보고 싶어'), open: S(''), read: { booleanValue: false }, n: I(1) } } };
// 상대(앱 쪽)가 남겨 둔 글은 그대로 두고 하트를 누른다
const cur = await j(`${base}/couples/${code}`, { headers: auth });
const old = (((((cur.fields || {}).shared || {}).mapValue || {}).fields || {}).letters || {}).arrayValue?.values || [];
for (const v of old) v.mapValue.fields.heart = { booleanValue: true };
console.log('앱 쪽이 남긴 글', old.length, '개에 하트');
const mask = ['shared.letters', 'shared.qa', 'shared.names.`' + uid + '`', 'by', 'at'].map(p => 'updateMask.fieldPaths=' + encodeURIComponent(p)).join('&');
await j(`${base}/couples/${code}?${mask}`, { method: 'PATCH', headers: auth, body: JSON.stringify({ fields: { by: S(uid), at: I(now), shared: { mapValue: { fields: {
  letters: { arrayValue: { values: [...old, letter] } },
  qa: { mapValue: { fields: { date: S(today), a: { mapValue: { fields: { [uid]: S('점검 답') } } } } } },
  names: { mapValue: { fields: { [uid]: S('민수') } } } } } } } }) });
console.log('한마디와 질문 답을 남김');
