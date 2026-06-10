const CACHE_NAME = 'gebmaat-v1';
const ASSETS = [
  '/',
  '/index.html',
  '/vite.svg',
  '/src/assets/logo.svg'
];

self.addEventListener('install', (evt) => {
  evt.waitUntil(
    caches.open(CACHE_NAME).then((cache) => cache.addAll(ASSETS))
  );
  self.skipWaiting();
});

self.addEventListener('activate', (evt) => {
  evt.waitUntil(
    caches.keys().then((keys) => Promise.all(keys.map(k => {
      if (k !== CACHE_NAME) return caches.delete(k);
      return null;
    })))
  );
  self.clients.claim();
});

self.addEventListener('fetch', (evt) => {
  evt.respondWith(
    caches.match(evt.request).then((cached) => cached || fetch(evt.request))
  );
});

