const STATIC_CACHE = 'e-register-static-v12';

const STATIC_ASSETS = [
  '/',
  '/index.html',
  '/verify.html',
  '/offline.html',
  '/404.html',
  '/manifest.webmanifest',
  '/favicon.ico',
  '/css/styles.css',
  '/js/config.js',
  '/js/offline-sync.js',
  '/js/phone-auth.js',
  '/js/firebase-client.js',
  '/js/app.js',
  '/js/verify.js',
  '/js/views-backup.js',
  '/js/views-admin.js',
  '/js/views-reporting.js',
  '/js/views-certificates-ai.js',
  '/js/views-notifications.js',
  '/js/views-qr-scanner.js',
  '/icons/favicon-32.png',
  '/icons/icon-192.png'
];

// Security exclusion list: NEVER cache auth, Firestore, Storage, Google Identity, or live query APIs.
export function shouldBypassCache(urlString, method = 'GET') {
  if (method.toUpperCase() !== 'GET') return true;
  let parsed;
  try {
    parsed = new URL(urlString, 'https://localhost');
  } catch {
    return true;
  }

  const host = parsed.hostname.toLowerCase();
  const path = parsed.pathname.toLowerCase();

  if (path.startsWith('/__/auth/') || path.startsWith('/__/firebase/')) return true;
  if (
    host.includes('firestore.googleapis.com') ||
    host.includes('firebasestorage.googleapis.com') ||
    host.includes('identitytoolkit.googleapis.com') ||
    host.includes('securetoken.googleapis.com') ||
    host.includes('accounts.google.com') ||
    host.includes('apis.google.com') ||
    host.includes('firebase.googleapis.com') ||
    host.includes('firebaseappcheck.googleapis.com') ||
    host.includes('gstatic.com')
  ) {
    return true;
  }
  // Never cache URLs carrying verification codes or tokens in query params
  if (parsed.search && (parsed.searchParams.has('code') || parsed.searchParams.has('token'))) {
    return true;
  }
  return false;
}

self.addEventListener('install', (event) => {
  event.waitUntil(
    caches.open(STATIC_CACHE).then((cache) => cache.addAll(STATIC_ASSETS))
  );
});

self.addEventListener('activate', (event) => {
  event.waitUntil(
    caches.keys().then((keys) =>
      Promise.all(
        keys
          .filter((key) => key !== STATIC_CACHE)
          .map((oldKey) => caches.delete(oldKey))
      )
    ).then(() => self.clients.claim())
  );
});

self.addEventListener('message', (event) => {
  if (!event.data || !event.data.type) return;
  if (event.data.type === 'SKIP_WAITING') {
    self.skipWaiting();
  } else if (event.data.type === 'LOGOUT_CLEAR_CACHE') {
    event.waitUntil(
      caches.keys().then((keys) =>
        Promise.all(
          keys
            .filter((key) => key !== STATIC_CACHE)
            .map((key) => caches.delete(key))
        )
      )
    );
  }
});

self.addEventListener('fetch', (event) => {
  const { request } = event;
  if (shouldBypassCache(request.url, request.method)) {
    return;
  }

  const url = new URL(request.url);
  if (url.origin !== self.location.origin) {
    return;
  }

  if (request.mode === 'navigate') {
    event.respondWith(
      fetch(request)
        .then((response) => {
          if (response && response.status === 200 && !url.search) {
            const copy = response.clone();
            caches.open(STATIC_CACHE).then((cache) => cache.put(request, copy));
          }
          return response;
        })
        .catch(async () => {
          const cached = await caches.match(url.pathname) || await caches.match('/index.html');
          return cached || caches.match('/offline.html');
        })
    );
    return;
  }

  event.respondWith(
    caches.match(request).then((cached) => {
      const networkFetch = fetch(request)
        .then((response) => {
          if (response && response.status === 200) {
            const copy = response.clone();
            caches.open(STATIC_CACHE).then((cache) => cache.put(request, copy));
          }
          return response;
        })
        .catch(() => cached);
      return cached || networkFetch;
    })
  );
});
