// 알림을 띄우고, 누르면 앱을 연다. 우리 그림(img/)만 한 벌 적어 두고 인터넷이 없을 때 꺼내 쓴다: 있을 때는 늘 새로 받으므로 옛 그림이 남지 않는다
self.addEventListener('install', e => { self.skipWaiting(); e.waitUntil(caches.open('img').then(b => b.addAll(['img/3.png', 'img/mate.webp'])).catch(() => {})); });
self.addEventListener('activate', e => e.waitUntil(self.clients.claim()));
self.addEventListener('notificationclick', e => {
  e.notification.close();
  e.waitUntil(self.clients.matchAll({ type: 'window' }).then(list => list.length ? list[0].focus() : self.clients.openWindow('./')));
});
self.addEventListener('fetch', e => {
  const u = new URL(e.request.url); if (e.request.method !== 'GET' || u.origin !== location.origin || !u.pathname.includes('/img/')) return;
  e.respondWith(fetch(e.request).then(r => { if (r.ok) { const c = r.clone(); e.waitUntil(caches.open('img').then(b => b.put(e.request, c)).catch(() => {})); } return r; }, err => caches.match(e.request, { ignoreSearch: true }).then(r => { if (r) return r; throw err; })));
});
