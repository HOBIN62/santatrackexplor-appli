/* SantaTrackExplor : cache simple pour un démarrage rapide (le réseau reste prioritaire). */
var CACHE = 'ste-app-v1';
var BASE = ['./', 'index.html', 'app.css?v=1', 'app.js?v=1', 'vendor/maplibre-gl.js?v=1', 'vendor/maplibre-gl.css?v=1',
  'route.json?v=1', 'style.json?v=1', 'img/village_bg_countdown.webp', 'img/village_bg_launch.webp'];
self.addEventListener('install', function (e) {
  e.waitUntil(caches.open(CACHE).then(function (c) { return c.addAll(BASE); }).then(function () { return self.skipWaiting(); }));
});
self.addEventListener('activate', function (e) {
  e.waitUntil(caches.keys().then(function (ks) {
    return Promise.all(ks.filter(function (k) { return k !== CACHE; }).map(function (k) { return caches.delete(k); }));
  }).then(function () { return self.clients.claim(); }));
});
self.addEventListener('fetch', function (e) {
  var u = new URL(e.request.url);
  if (e.request.method !== 'GET' || u.origin !== location.origin || u.pathname.indexOf('/app/') === -1) return;
  e.respondWith(fetch(e.request).then(function (r) {
    if (r.ok) { var copie = r.clone(); caches.open(CACHE).then(function (c) { c.put(e.request, copie); }); }
    return r;
  }).catch(function () { return caches.match(e.request); }));
});
