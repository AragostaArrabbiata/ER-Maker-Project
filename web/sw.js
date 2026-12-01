/* ER-Maker - service worker (versione web / PWA)
 *
 * Fa due cose: l'app funziona anche senza rete dopo la prima visita, e si aggiorna in background.
 *
 *  - VERSION viene scritta dal workflow di GitHub Actions a ogni Release (scripts/stamp-web.sh). Cambiando il contenuto di
 *    questo file il browser scarica da solo il nuovo service worker, che prepara la cache della nuova versione e poi
 *    elimina quella vecchia.
 *  - NON ricarica mai la pagina da solo e non c'e' nessun "controllerchange -> reload": chi sta disegnando non perde
 *    il lavoro. La nuova versione parte al prossimo caricamento della pagina (le navigazioni vanno prima in rete),
 *    oppure quando l'utente tocca "Aggiorna" nell'avviso discreto mostrato da index.html (che prima salva il lavoro).
 */
const VERSION = '__APP_VERSION__';
const CACHE = 'er-maker-' + VERSION;
const PRECACHE = ['./', 'index.html', 'manifest.webmanifest', 'icon-192.png', 'icon-512.png'];

self.addEventListener('install', e => {
  // 'reload' = salta la cache HTTP del browser: si scarica davvero la versione nuova
  e.waitUntil(
    caches.open(CACHE)
      .then(c => Promise.all(PRECACHE.map(f => c.add(new Request(f, { cache: 'reload' })))))
      .then(() => self.skipWaiting())          // nessun problema: la pagina e' un unico file e non viene toccata
      .catch(() => self.skipWaiting())         // se la rete cade a meta' il vecchio funzionamento resta valido
  );
});

self.addEventListener('activate', e => {
  e.waitUntil(
    caches.keys()
      .then(keys => Promise.all(keys.filter(k => k.startsWith('er-maker-') && k !== CACHE).map(k => caches.delete(k))))
      .then(() => self.clients.claim())
  );
});

self.addEventListener('fetch', e => {
  const req = e.request;
  if (req.method !== 'GET') return;
  const url = new URL(req.url);
  if (url.origin !== location.origin) return;
  // version.json (controllo aggiornamenti) deve sempre arrivare dalla rete; i download stanno su GitHub, non qui
  if (url.pathname.endsWith('/version.json') || url.pathname.includes('/downloads/')) return;

  if (req.mode === 'navigate') {
    // pagina: prima la rete (cosi' al prossimo caricamento c'e' la versione nuova), cache solo se offline
    e.respondWith(
      fetch(new Request(req, { cache: 'no-cache' }))
        .then(r => {
          if (r && r.status === 200) { const copy = r.clone(); caches.open(CACHE).then(c => c.put(req, copy)).catch(() => {}); }
          return r;
        })
        .catch(() => caches.match(req, { ignoreSearch: true }).then(r => r || caches.match('./') || caches.match('index.html')))
    );
    return;
  }

  // icone, manifest, ...: dalla cache subito, e intanto si aggiorna
  e.respondWith(
    caches.open(CACHE).then(c => c.match(req).then(hit => {
      const net = fetch(req).then(r => { if (r && r.status === 200) c.put(req, r.clone()).catch(() => {}); return r; }).catch(() => hit);
      return hit || net;
    }))
  );
});
