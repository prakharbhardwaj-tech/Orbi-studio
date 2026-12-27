const CACHE_NAME = 'orbi-v5.0.1-cache';
const ASSETS = [
  './',
  './index.html',
  './styles.css?v=5.0.1',
  './manifest.json',
  './icon.svg',
  './js/audio.js?v=5.0.1',
  './js/deity-art.js?v=5.0.1',
  './js/temple-scene.js?v=5.0.1',
  './js/worlds-pets.js?v=5.0.1',
  './js/app.js?v=5.0.1'
];

self.addEventListener('install', (event) => {
  event.waitUntil(
    caches.open(CACHE_NAME).then((cache) => cache.addAll(ASSETS)).catch(() => {})
  );
  self.skipWaiting();
});

self.addEventListener('activate', (event) => {
  event.waitUntil(
    caches.keys().then((keys) =>
      Promise.all(keys.filter((k) => k !== CACHE_NAME).map((k) => caches.delete(k)))
    )
  );
  self.clients.claim();
});

// Network-first with offline cache fallback: updates arrive immediately online AND still works 100% offline!
self.addEventListener('fetch', (event) => {
  const req = event.request;
  if (req.method !== 'GET' || !req.url.startsWith(self.location.origin)) return;
  event.respondWith(
    fetch(req)
      .then((res) => {
        if (res.ok) {
          const copy = res.clone();
          caches.open(CACHE_NAME).then((c) => c.put(req, copy)).catch(() => {});
        }
        return res;
      })
      .catch(() => caches.match(req))
  );
});
