import { useEffect, useRef, useState } from 'react'
import { getMatchCafe, getMatchCafePhoto } from '../../api/axios'

/**
 * 카페 카드 (U5-3, SPEC 9-5-0·19): 이름·주소·Google 대표 사진. 저장하지 않고 볼 때 받음 (브라우저 storage에도 안 둠)
 * - 화면에 보일 때만 사진을 부름(하루 한도·429 방지). 사진이 없거나 한도 초과면 카페 기본 그림
 * - "Google Maps" 출처(번역 안 함)와 사진 작성자 표시
 */
export default function CafeCard({ matchId, placeId, action }) {
  const ref = useRef(null)
  const [info, setInfo] = useState(null)
  const [photo, setPhoto] = useState(undefined)   // undefined = 아직, null = 없음
  const [visible, setVisible] = useState(false)

  useEffect(() => {
    const el = ref.current
    if (!el || typeof IntersectionObserver === 'undefined') { setVisible(true); return }
    const io = new IntersectionObserver(entries => { if (entries.some(e => e.isIntersecting)) { setVisible(true); io.disconnect() } }, { rootMargin: '100px' })
    io.observe(el)
    return () => io.disconnect()
  }, [])

  useEffect(() => {
    if (!visible) return
    getMatchCafe(matchId, placeId).then(r => setInfo(r.data)).catch(() => setInfo({ available: false }))
    getMatchCafePhoto(matchId, placeId).then(r => setPhoto(r.status === 204 ? null : r.data)).catch(() => setPhoto(null))
  }, [visible, matchId, placeId])

  return (
    <div ref={ref} style={{ border: '1px solid #e0e0e0', background: '#fff', display: 'flex', flexDirection: 'column' }}>
      <div style={{ aspectRatio: '4 / 3', background: '#f0ebe3', position: 'relative', overflow: 'hidden' }}>
        {photo ? (
          <img src={photo.photoUri} alt={info?.name ? `${info.name} 사진` : '카페 사진'} referrerPolicy="no-referrer" loading="lazy"
            style={{ width: '100%', height: '100%', objectFit: 'cover' }} />
        ) : (
          <CafeFallback loading={photo === undefined} />
        )}
      </div>
      <div style={{ padding: '10px', flex: 1, display: 'flex', flexDirection: 'column', gap: '4px' }}>
        <p style={{ fontSize: '14px', fontWeight: 800, margin: 0 }}>{info?.available ? info.name : info ? '카페' : '불러오는 중'}</p>
        {info?.address && <p style={{ fontSize: '12px', color: '#5a5a5a', margin: 0 }}>{info.address}</p>}
        {info?.mapsUrl && <a href={info.mapsUrl} target="_blank" rel="noopener noreferrer" style={{ fontSize: '12px', fontWeight: 700 }}>지도에서 보기</a>}
        <p style={{ fontSize: '10px', color: '#5a5a5a', margin: 'auto 0 0', paddingTop: '6px' }} translate="no">
          Google Maps
          {photo?.authors?.length > 0 && (
            <> · 사진 {photo.authors.map((a, i) => (
              <span key={i}>{i > 0 && ', '}{a.uri ? <a href={a.uri} target="_blank" rel="noopener noreferrer">{a.name}</a> : a.name}</span>
            ))}</>
          )}
        </p>
        {action}
      </div>
    </div>
  )
}

function CafeFallback({ loading }) {
  return (
    <div aria-hidden="true" style={{ width: '100%', height: '100%', display: 'flex', alignItems: 'center', justifyContent: 'center', opacity: loading ? 0.4 : 1 }}>
      <svg width="56" height="56" viewBox="0 0 48 48" fill="none" stroke="#8a6a4a" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round">
        <path d="M8 18h26v12a10 10 0 0 1-10 10h-6A10 10 0 0 1 8 30z" />
        <path d="M34 21h3a5 5 0 0 1 0 10h-3" />
        <path d="M16 6c0 3-3 3-3 6M22 6c0 3-3 3-3 6M28 6c0 3-3 3-3 6" />
      </svg>
    </div>
  )
}
