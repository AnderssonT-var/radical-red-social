// Service worker RADICAL: la app (shell) funciona al abrirse sin red; los datos siempre vienen del servidor.
const VERSION = 'radical-v33';
const SHELL = ['/', '/app', '/css/app.css', '/js/main.js', '/js/core.js', '/js/feed.js', '/js/game.js', '/js/profile.js', '/js/compose.js', '/js/inbox.js', '/js/admin.js', '/js/pagos.js', '/js/store.js', '/js/rutinas.js', '/js/encuestas.js', '/js/push.js', '/js/offline.js', '/js/legal.js', '/img/logo-mark.svg', '/img/logo-h.svg', '/img/logo-stack.svg',
  '/manifest.webmanifest', '/icons/icon-192.png', '/fonts/Inter-Medium.woff2', '/fonts/Inter-SemiBold.woff2', '/fonts/Inter-ExtraBold.woff2'];

self.addEventListener('install', (e) => {
  e.waitUntil(caches.open(VERSION).then((c) => c.addAll(SHELL).catch(() => {})).then(() => self.skipWaiting()));
});
self.addEventListener('activate', (e) => {
  e.waitUntil(caches.keys().then((ks) => Promise.all(ks.filter((k) => k !== VERSION).map((k) => caches.delete(k)))).then(() => self.clients.claim()));
});
self.addEventListener('fetch', (e) => {
  let req = e.request; const url = new URL(req.url);
  if (req.method !== 'GET' || url.origin !== location.origin) return;
  if (url.pathname.startsWith('/api/') || url.pathname.startsWith('/descargas/')) return; // datos y descargas (APK): nunca desde caché
  if (url.pathname.startsWith('/uploads/')) { // fotos/videos: caché a medida que se ven (los videos con rango no se cachean)
    if (req.headers.get('range')) return;
    e.respondWith(caches.open('radical-media').then(async (c) => {
      const hit = await c.match(req); if (hit) return hit;
      const res = await fetch(req); if (res.ok && res.status === 200) c.put(req, res.clone()); return res;
    }).catch(() => fetch(req)));
    return;
  }
  if (req.mode === 'navigate' && (url.pathname === '/app' || (url.pathname === '/' && url.searchParams.has('source')))) req = new Request('/app'); // la app instalada siempre abre la app
  // Código y estilos: desde la caché al instante y se refresca en segundo plano (cada versión precarga todo el shell al instalarse)
  e.respondWith(caches.open(VERSION).then(async (c) => {
    const hit = await c.match(req, { ignoreSearch: true });
    const net = fetch(req).then((res) => { if (res.ok) c.put(req, res.clone()); return res; });
    if (hit) { net.catch(() => {}); return hit; }
    return net.catch(() => c.match(req.mode === 'navigate' && new URL(req.url).pathname === '/app' ? '/app' : '/'));
  }));
});

// ---- Notificaciones push ----
self.addEventListener('push', (e) => {
  let d = {}; try { d = e.data ? e.data.json() : {}; } catch { d = { body: e.data && e.data.text() }; }
  e.waitUntil((async () => {
    const wins = await self.clients.matchAll({ type: 'window', includeUncontrolled: true });
    if (wins.some((w) => w.visibilityState === 'visible' && w.focused)) return; // si estás usando la app, ya la ves dentro
    if (self.navigator && 'setAppBadge' in self.navigator && d.badge) self.navigator.setAppBadge(d.badge).catch(() => {});
    await self.registration.showNotification(d.title || 'RADICAL', { body: d.body || '', icon: '/icons/icon-192.png', badge: '/icons/icon-192.png', tag: d.tag || 'radical', renotify: true, data: { url: d.url || '/#/notificaciones' } });
  })());
});
self.addEventListener('notificationclick', (e) => {
  e.notification.close(); const url = (e.notification.data && e.notification.data.url) || '/';
  e.waitUntil(self.clients.matchAll({ type: 'window', includeUncontrolled: true }).then((ws) => {
    for (const w of ws) if ('focus' in w) { w.navigate && w.navigate(url).catch(() => {}); return w.focus(); }
    return self.clients.openWindow(url);
  }));
});
