// The app includes voluntary demographic registration.
// Intentionally do NOT cache Firebase traffic, submissions or the live dashboard.
const CACHE = 'akademiya-ezidi1-static-v2';
const PRECACHE = ['./offline.html', './manifest.json', './icons/icon-192.png', './icons/icon-512.png', './icons/icon-192.svg', './icons/icon-512.svg'];
self.addEventListener('install', event => {
  event.waitUntil(caches.open(CACHE).then(cache => cache.addAll(PRECACHE)).then(() => self.skipWaiting()));
});
self.addEventListener('activate', event => {
  event.waitUntil(caches.keys().then(keys => Promise.all(keys
    .filter(key => key.startsWith('akademiya-ezidi1-static-') && key !== CACHE)
    .map(key => caches.delete(key)))).then(() => self.clients.claim()));
});
self.addEventListener('fetch', event => {
  if (event.request.method !== 'GET' || event.request.mode !== 'navigate') return;
  const url = new URL(event.request.url);
  if (url.origin !== self.location.origin || !url.pathname.startsWith('/chandEzidina/')) return;
  // Always load the current page from the network and show a static offline notice if unavailable.
  event.respondWith(fetch(event.request).catch(() => caches.match('./offline.html')));
});
