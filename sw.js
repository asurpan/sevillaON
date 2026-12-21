/**
 * 🔒 HARD-LOCK: SERVICE WORKER - MOTOR DE SUPER-CACHÉ OFFLINE
 * ESTADO: SECHEDULER TÁCTICO V1.0
 *
 * Gestiona la persistencia de mapas real y la resiliencia de la radio
 * en zonas de baja cobertura (Rutas de Montaña / Carreteras).
 */

const CACHE_NAME = 'on-air-spain-v6';
const MAP_CACHE = 'on-air-maps-v1';

/* Recursos base para que la radio arranque sin internet */
const ASSETS_TO_CACHE = [
    './',
    './index.html',
    './manifest.json',
    './logo.png',
    './webApp.js',
    './skiko.wasm'
];

self.addEventListener('install', (event) => {
    self.skipWaiting();
    event.waitUntil(
        caches.open(CACHE_NAME).then((cache) => {
            return Promise.all(
                ASSETS_TO_CACHE.map((asset) => cache.add(asset).catch(() => null))
            );
        })
    );
});

self.addEventListener('activate', (event) => {
    event.waitUntil(
        caches.keys().then((keys) => {
            return Promise.all(
                keys.filter((k) => k !== CACHE_NAME && k !== MAP_CACHE).map((k) => caches.delete(k))
            );
        }).then(() => clients.claim())
    );
});

self.addEventListener('fetch', (event) => {
    if (event.request.method !== 'GET') return;
    const url = new URL(event.request.url);
    if (url.protocol !== 'http:' && url.protocol !== 'https:') return;

    /* --- 🗺️ ESTRATEGIA PARA MAPAS (TILES) --- */
    if (url.hostname.includes('tile.openstreetmap.org') ||
        url.hostname.includes('basemaps.cartocdn.com') ||
        url.hostname.includes('unpkg.com')) {

        event.respondWith(
            caches.open(MAP_CACHE).then((cache) => {
                return cache.match(event.request).then((response) => {
                    if (response) return response;

                    return fetch(event.request).then((networkResponse) => {
                        if (networkResponse && networkResponse.ok) {
                            cache.put(event.request, networkResponse.clone());
                        }
                        return networkResponse;
                    }).catch(() => Response.error());
                });
            })
        );
        return;
    }

    if (url.origin !== self.location.origin) return;

    /* --- 📻 ESTRATEGIA PARA LA APP (NETWORK-FIRST) --- */
    event.respondWith(
        fetch(event.request).then((networkResponse) => {
            if (networkResponse && networkResponse.ok) {
                const copy = networkResponse.clone();
                caches.open(CACHE_NAME).then((cache) => cache.put(event.request, copy)).catch(() => {});
            }
            return networkResponse;
        }).catch(() => {
            return caches.match(event.request).then((cached) => cached || caches.match('./index.html') || Response.error());
        })
    );
});

/* --- 🔔 MANEJO DE CLIC EN NOTIFICACIONES DE NAVEGADOR --- */
self.addEventListener('notificationclick', (event) => {
    event.notification.close();
    event.waitUntil(
        clients.matchAll({ type: 'window', includeUncontrolled: true }).then((clientList) => {
            for (let i = 0; i < clientList.length; i++) {
                let client = clientList[i];
                if (client.url.includes(self.location.origin) && 'focus' in client) {
                    return client.focus();
                }
            }
            if (clients.openWindow) {
                return clients.openWindow('./');
            }
        })
    );
});
