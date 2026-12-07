import { useEffect, useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { getPlace, getPlaceGoogle, getBoardsByPlace } from '../api/axios'
import { useAuth } from '../contexts/AuthContext'
import { placeCategoryLabel } from '../utils/placeCategory'
import { recallPlaceGoogle, rememberPlaceGoogle } from '../utils/placeGoogleMemory'
import GoogleMapsAttribution from '../components/place/GoogleMapsAttribution'
import { kakaoMapSearchUrl, naverMapSearchUrl } from '../utils/externalMaps'

// 브라우저용 Maps Embed 키 (빌드 때 주입, HTTP 리퍼러 제한). 없으면 지도 칸 없음
const EMBED_KEY = import.meta.env.VITE_GOOGLE_MAPS_EMBED_KEY
// 지도(Embed)는 비로그인에게도 보여줌: Embed API는 무료·한도 없음이고 서버 Details 한도와 무관 (주소 글자는 로그인 회원만)
const MAP_FOR_GUESTS = true
const embedUrl = (googlePlaceId) =>
  `https://www.google.com/maps/embed/v1/place?key=${encodeURIComponent(EMBED_KEY)}&q=place_id:${encodeURIComponent(googlePlaceId)}&language=ko&region=KR`

const UNAVAILABLE_MESSAGE = {
  MEMBER_LIMIT: '오늘 볼 수 있는 장소 정보를 다 봤어요. 내일 다시 볼 수 있어요.',
  DAILY_LIMIT: '오늘은 장소 정보를 더 불러올 수 없어요.',
  NOT_FOUND: 'Google에서 이 장소를 찾지 못했어요. 문을 닫았을 수 있어요.',
}

/**
 * 장소 상세
 * - 저장된 정보(관리자가 확인한 이름·사진·지역·카테고리·설명)는 누구나
 * - Google 장소의 주소는 로그인 회원만, 볼 때마다 조회 (이 탭 메모리에서만 10분 재사용, 저장 안 함)
 *   못 가져오면 저장된 이름 + 지도 링크
 * - Google 장소는 지도(Maps Embed, place_id)도. 네이버·카카오 지도 검색 링크는 모든 장소 (저장된 이름+지역으로만 검색)
 * - 아래는 이 장소의 사용자 글 목록 (기존 게시판)
 */
export default function PlaceDetail() {
  const { placeId } = useParams()
  const { member } = useAuth()
  const [place, setPlace] = useState(null)
  const [error, setError] = useState('')
  const [google, setGoogle] = useState(null)     // { available, reason, address, mapsUrl }
  const [googleLoading, setGoogleLoading] = useState(false)
  const [boards, setBoards] = useState([])

  useEffect(() => {
    setPlace(null); setGoogle(null); setError('')
    getPlace(placeId).then(r => setPlace(r.data)).catch(() => setError('장소를 찾을 수 없어요'))
    getBoardsByPlace(placeId).then(r => setBoards(r.data)).catch(() => setBoards([]))
  }, [placeId])

  useEffect(() => {
    if (!place?.google || !member) return
    const remembered = recallPlaceGoogle(place.placeId)
    if (remembered) { setGoogle(remembered); return }
    setGoogleLoading(true)
    getPlaceGoogle(place.placeId)
      .then(r => { setGoogle(r.data); rememberPlaceGoogle(place.placeId, r.data) })
      .catch(() => setGoogle({ available: false, reason: 'FAILED', mapsUrl: place.mapsUrl }))
      .finally(() => setGoogleLoading(false))
  }, [place, member])

  if (error) return <div className="page"><div className="container" style={{ padding: '140px 40px' }}><div className="empty"><p>{error}</p><Link to="/places">장소 목록으로</Link></div></div></div>
  if (!place) return <div className="page"><div className="loading" style={{ paddingTop: '140px' }}>불러오는 중</div></div>

  const meta = [place.regionName, placeCategoryLabel(place.placeCategory)].filter(Boolean).join(' · ')
  const mapsUrl = google?.mapsUrl || place.mapsUrl

  return (
    <div className="page">
      {/* Header: 저장된 정보 */}
      <div style={{ background: place.placeImg ? `linear-gradient(to top, rgba(0,0,0,0.8), rgba(0,0,0,0.3)), url(${place.placeImg}) center/cover` : '#0a0a0a', padding: '140px 0 64px' }}>
        <div className="container">
          <Link to="/places" style={{ fontSize: '12px', color: 'rgba(255,255,255,0.6)' }}>← 장소 목록</Link>
          {meta && <p style={{ fontSize: '13px', color: 'rgba(255,255,255,0.7)', margin: '24px 0 8px' }}>{meta}</p>}
          <h1 style={{ fontSize: 'clamp(32px, 5vw, 56px)', fontWeight: '800', color: '#fff', letterSpacing: '-1.5px', lineHeight: 1.1, marginTop: meta ? 0 : '24px' }}>
            {place.placeName}
          </h1>
          {place.placeInfo && <p style={{ fontSize: '15px', color: 'rgba(255,255,255,0.8)', marginTop: '16px', maxWidth: '640px', whiteSpace: 'pre-wrap' }}>{place.placeInfo}</p>}
        </div>
      </div>

      <div className="container" style={{ padding: '40px 40px 80px' }}>
        {/* Google 정보 (Google 장소만) */}
        {place.google && (
          <div style={{ border: '1px solid #d0d7de', padding: '16px', marginBottom: '48px', maxWidth: '640px' }}>
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: '8px', marginBottom: '8px' }}>
              <span style={{ fontSize: '12px', fontWeight: 700, color: '#57606a' }}>위치</span>
              <GoogleMapsAttribution />
            </div>
            {!member ? (
              <p style={{ fontSize: '14px', color: '#57606a' }}><Link to="/login">로그인</Link>하면 주소를 볼 수 있어요.</p>
            ) : googleLoading ? (
              <p style={{ fontSize: '14px', color: '#a0a0a0' }}>주소 불러오는 중…</p>
            ) : google?.available ? (
              <p style={{ fontSize: '15px' }}>{google.address}</p>
            ) : google ? (
              <p style={{ fontSize: '14px', color: '#57606a' }}>{UNAVAILABLE_MESSAGE[google.reason] || '지금은 주소를 불러올 수 없어요.'}</p>
            ) : null}
            {EMBED_KEY && place.googlePlaceId && (member || MAP_FOR_GUESTS) && (
              <iframe title={`${place.placeName} 지도`} src={embedUrl(place.googlePlaceId)} loading="lazy"
                referrerPolicy="strict-origin-when-cross-origin" allowFullScreen
                style={{ display: 'block', width: '100%', height: '280px', border: 0, marginTop: '12px' }} />
            )}
            <div style={{ display: 'flex', flexWrap: 'wrap', gap: '4px 16px', marginTop: '10px', fontSize: '13px' }}>
              {mapsUrl && <a href={mapsUrl} target="_blank" rel="noopener noreferrer">Google 지도에서 보기 ↗</a>}
              <a href={naverMapSearchUrl(place)} target="_blank" rel="noopener noreferrer">네이버 지도에서 보기 ↗</a>
              <a href={kakaoMapSearchUrl(place)} target="_blank" rel="noopener noreferrer">카카오맵에서 보기 ↗</a>
            </div>
          </div>
        )}

        {/* 수동 장소: 지도 앱에서 이름으로 찾기 */}
        {!place.google && (
          <div style={{ display: 'flex', flexWrap: 'wrap', gap: '4px 16px', fontSize: '13px', marginBottom: '48px' }}>
            <span style={{ color: '#57606a' }}>지도 앱에서 찾기</span>
            <a href={naverMapSearchUrl(place)} target="_blank" rel="noopener noreferrer">네이버 지도에서 보기 ↗</a>
            <a href={kakaoMapSearchUrl(place)} target="_blank" rel="noopener noreferrer">카카오맵에서 보기 ↗</a>
          </div>
        )}

        {/* 이 장소의 사용자 글 (기존 게시판) */}
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: '12px', flexWrap: 'wrap', marginBottom: '16px' }}>
          <h2 style={{ fontSize: '20px', fontWeight: '800' }}>이 장소의 글 {boards.length > 0 && <span style={{ color: '#a0a0a0' }}>{boards.length}</span>}</h2>
          <Link to={`/boards?placeId=${place.placeId}`} className="btn btn-dark" style={{ fontSize: '12px' }}>글 목록·글 쓰기</Link>
        </div>
        {boards.length === 0 ? (
          <div className="empty"><p>아직 이 장소에 쓴 글이 없어요</p></div>
        ) : (
          <div style={{ borderTop: '2px solid #0a0a0a' }}>
            {boards.map(b => (
              <Link key={b.boardId} to={`/boards/${b.boardId}`}
                style={{ display: 'flex', justifyContent: 'space-between', gap: '12px', padding: '16px 0', borderBottom: '1px solid #f0f0f0', color: 'inherit', textDecoration: 'none' }}>
                <span style={{ fontSize: '15px', fontWeight: 600, minWidth: 0, overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>{b.title}</span>
                <span style={{ fontSize: '12px', color: '#a0a0a0', flexShrink: 0 }}>{b.member?.name} · {b.regDate?.slice(0, 10)}</span>
              </Link>
            ))}
          </div>
        )}
      </div>
    </div>
  )
}
