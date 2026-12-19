/// <reference lib="webworker" />
import { clientsClaim } from 'workbox-core';
import { cleanupOutdatedCaches, createHandlerBoundToURL, precacheAndRoute } from 'workbox-precaching';
import { NavigationRoute, registerRoute } from 'workbox-routing';

declare const self: ServiceWorkerGlobalScope & { __WB_MANIFEST: { url: string; revision: string | null }[] };

/**
 * App shell for offline use (E28-02). Only static files are cached here. API answers are never cached by the worker:
 * the offline feature keeps the few it needs per user in IndexedDB and deletes them at logout.
 */
precacheAndRoute(self.__WB_MANIFEST);
cleanupOutdatedCaches();
registerRoute(new NavigationRoute(createHandlerBoundToURL('/index.html'), {
  denylist: [/^\/api\//, /^\/ws/, /^\/actuator\//, /^\/swagger-ui/, /^\/v3\//],
}));

// Push notifications (E19-05)
self.importScripts('/sw-push.js');

// A new version waits until the user agrees, so a half-filled form is never lost
self.addEventListener('message', (event) => {
  if ((event.data as { type?: string } | null)?.type === 'SKIP_WAITING') void self.skipWaiting();
});
clientsClaim();

// Background Sync: the browser wakes us when the connection is back; an open tab has the login and sends the queue
self.addEventListener('sync', (event) => {
  const e = event as ExtendableEvent & { tag: string };
  if (e.tag !== 'dayora-sync') return;
  e.waitUntil(self.clients.matchAll({ type: 'window' }).then((all) => all.forEach((c) => c.postMessage({ type: 'SYNC' }))));
});
