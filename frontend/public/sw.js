/*
 * UNIV3 서비스 워커 (PWA, 2026-12-09) — 오프라인 캐시는 화면 틀만
 * - /api/** 와 GET이 아닌 요청은 건드리지 않음 (API 응답은 절대 캐시하지 않음)
 * - 페이지 이동: 네트워크 먼저, 안 되면 저장해 둔 index.html (화면 틀)
 * - /assets/** (빌드 파일, 이름에 해시가 있어 바뀌지 않음)와 아이콘: 저장해 둔 것 먼저
 * - 다른 도메인(S3 사진, Google 글꼴 등)은 건드리지 않음
 * 배포마다 VERSION을 올리지 않아도 됨: index.html은 네트워크 먼저라 새 빌드를 받고, 옛 /assets는 남아도 쓰이지 않음
 */
const VERSION = 'univ3-shell-v1'
const SHELL = ['/', '/index.html', '/manifest.json', '/icon.svg', '/icon-192.png', '/apple-touch-icon.png']

self.addEventListener('install', (event) => {
  event.waitUntil(caches.open(VERSION).then(cache => cache.addAll(SHELL)).then(() => self.skipWaiting()))
})

self.addEventListener('activate', (event) => {
  event.waitUntil(
    caches.keys()
      .then(keys => Promise.all(keys.filter(k => k !== VERSION).map(k => caches.delete(k))))
      .then(() => self.clients.claim())
  )
})

self.addEventListener('fetch', (event) => {
  const req = event.request
  if (req.method !== 'GET') return
  const url = new URL(req.url)
  if (url.origin !== self.location.origin) return
  if (url.pathname.startsWith('/api/')) return

  if (req.mode === 'navigate') {
    event.respondWith(
      fetch(req).then(res => {
        const copy = res.clone()
        if (res.ok) caches.open(VERSION).then(cache => cache.put('/index.html', copy))
        return res
      }).catch(() => caches.match('/index.html'))
    )
    return
  }

  if (url.pathname.startsWith('/assets/') || SHELL.includes(url.pathname)) {
    event.respondWith(
      caches.match(req).then(hit => hit || fetch(req).then(res => {
        if (res.ok) {
          const copy = res.clone()
          caches.open(VERSION).then(cache => cache.put(req, copy))
        }
        return res
      }))
    )
  }
})
