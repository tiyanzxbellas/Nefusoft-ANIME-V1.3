// Service worker minimal: hanya agar situs bisa dipasang (installable). Tidak menyimpan cache -> tidak bisa merusak update situs.
self.addEventListener('install', () => self.skipWaiting());
self.addEventListener('activate', (e) => e.waitUntil(self.clients.claim()));
self.addEventListener('fetch', () => {});
