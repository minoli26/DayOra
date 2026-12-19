/* Web Push handlers (E19-05). Used alone as a service worker, or imported by the PWA worker (E28). */
self.addEventListener('push', (event) => {
  let data = {};
  try {
    data = event.data ? event.data.json() : {};
  } catch {
    data = { title: 'DayOra', body: event.data ? event.data.text() : '' };
  }
  event.waitUntil(
    self.registration.showNotification(data.title || 'DayOra', {
      body: data.body || '',
      icon: '/favicon.svg',
      badge: '/favicon.svg',
      tag: data.id || data.type || 'dayora',
      requireInteraction: Boolean(data.urgent),
      vibrate: data.urgent ? [400, 200, 400, 200, 400] : [150],
      data: { link: data.link || '/notifications' },
    }),
  );
});

self.addEventListener('notificationclick', (event) => {
  event.notification.close();
  // only ever open pages of this app
  let url = new URL(event.notification.data?.link || '/', self.location.origin);
  if (url.origin !== self.location.origin) url = new URL('/', self.location.origin);
  event.waitUntil(
    self.clients.matchAll({ type: 'window', includeUncontrolled: true }).then(async (windows) => {
      const open = windows[0];
      if (open) {
        await open.focus();
        try {
          return await open.navigate(url.href);
        } catch {
          // a tab this worker does not control can't be navigated
        }
      }
      return self.clients.openWindow(url.href);
    }),
  );
});
