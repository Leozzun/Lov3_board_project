import { useEffect, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { getPlaces, searchPlaces, getMyInfo, getRegions } from '../api/axios'
import { sidoShortName, regionOptionLabel } from '../utils/regionLabel'
import { useAuth } from '../contexts/AuthContext'
import { PLACE_CATEGORIES, placeCategoryLabel } from '../utils/placeCategory'

// 지역 선택 값: 'mine'(내 활동 지역) / 'all'(전체) / regionId 문자열
export default function Places() {
  const [places, setPlaces] = useState([])
  const [keyword, setKeyword] = useState('')
  const [searched, setSearched] = useState('')
  const [loading, setLoading] = useState(true)
  const [regions, setRegions] = useState([])
  const [myRegions, setMyRegions] = useState(null)   // 로그인 회원의 활동 지역 (불러오기 전 null)
  const [regionFilter, setRegionFilter] = useState(null)
  const [category, setCategory] = useState('')
  const { member, isAdmin } = useAuth()
  const navigate = useNavigate()

  // 기본 필터: 로그인 + 활동 지역이 있으면 내 활동 지역, 아니면 전체
  useEffect(() => {
    getRegions().then(r => setRegions(r.data))
    if (!member) { setMyRegions([]); setRegionFilter('all'); return }
    getMyInfo()
      .then(r => {
        const mine = r.data.regions || []
        setMyRegions(mine)
        setRegionFilter(mine.length > 0 ? 'mine' : 'all')
      })
      .catch(() => { setMyRegions([]); setRegionFilter('all') })
  }, [member])

  const regionIds = regionFilter === 'mine' ? (myRegions || []).map(r => r.regionId)
    : regionFilter === 'all' || regionFilter == null ? [] : [Number(regionFilter)]

  useEffect(() => {
    if (regionFilter == null) return
    setLoading(true)
    const filters = { regionIds, category }
    const req = searched ? searchPlaces(searched, filters) : getPlaces(filters)
    req.then(res => setPlaces(res.data)).finally(() => setLoading(false))
  }, [regionFilter, category, searched, myRegions])

  const handleSearch = (e) => { e.preventDefault(); setSearched(keyword.trim()) }

  const sidoList = [...new Set(regions.map(r => r.sido))]
  const chip = (active) => ({
    fontSize: '12px', padding: '6px 12px', border: '1px solid #0a0a0a', cursor: 'pointer',
    background: active ? '#0a0a0a' : '#fff', color: active ? '#fff' : '#0a0a0a',
  })

  return (
    <div className="page">
      {/* Header */}
      <div style={{ background: '#0a0a0a', padding: '100px 0 80px' }}>
        <div className="container">
          <p style={{ fontSize: '11px', fontWeight: '700', letterSpacing: '4px', color: 'rgba(255,255,255,0.3)', textTransform: 'uppercase', marginBottom: '20px' }}>
            Destinations
          </p>
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-end', flexWrap: 'wrap', gap: '32px' }}>
            <h1 style={{ fontSize: 'clamp(36px, 5vw, 64px)', fontWeight: '800', color: '#fff', letterSpacing: '-1.5px', lineHeight: 1.05 }}>
              데이트 장소
            </h1>
            <form onSubmit={handleSearch} style={{ display: 'flex', alignItems: 'center', borderBottom: '1.5px solid rgba(255,255,255,0.3)' }}>
              <input type="text" placeholder="장소 검색" value={keyword} onChange={e => setKeyword(e.target.value)}
                style={{ background: 'transparent', border: 'none', padding: '12px 16px 12px 0', fontSize: '15px', color: '#fff', outline: 'none', width: '220px' }} />
              <button type="submit" style={{ background: 'none', border: 'none', color: 'rgba(255,255,255,0.5)', fontSize: '18px', cursor: 'pointer' }}>→</button>
            </form>
          </div>
        </div>
      </div>

      <div className="container" style={{ padding: '48px 40px 80px' }}>
        {/* 장소 등록·수정·삭제는 관리자 페이지 "장소 관리" 탭으로 옮김 */}
        {isAdmin && (
          <div style={{ marginBottom: '24px', display: 'flex', justifyContent: 'flex-end' }}>
            <Link to="/admin?tab=places" className="btn btn-dark" style={{ fontSize: '12px' }}>장소 관리 (관리자)</Link>
          </div>
        )}

        {/* 필터: 지역 + 카테고리 */}
        <div style={{ display: 'flex', flexWrap: 'wrap', gap: '12px', alignItems: 'center', marginBottom: '32px' }}>
          <select value={regionFilter ?? ''} onChange={e => setRegionFilter(e.target.value)} aria-label="지역"
            style={{ padding: '8px', fontSize: '13px', border: '1px solid #0a0a0a', background: '#fff' }}>
            {myRegions?.length > 0 && (
              <option value="mine">내 활동 지역 ({myRegions.map(r => r.name).join(', ')})</option>
            )}
            <option value="all">전체 지역</option>
            {sidoList.map(sido => (
              <optgroup key={sido} label={sidoShortName(regions, sido)}>
                {regions.filter(r => r.sido === sido).map(r => <option key={r.regionId} value={r.regionId}>{regionOptionLabel(r)}</option>)}
              </optgroup>
            ))}
          </select>
          <div style={{ display: 'flex', flexWrap: 'wrap', gap: '4px' }} role="group" aria-label="카테고리">
            <button type="button" style={chip(category === '')} onClick={() => setCategory('')}>전체</button>
            {PLACE_CATEGORIES.map(c => (
              <button key={c.code} type="button" style={chip(category === c.code)} onClick={() => setCategory(c.code)}>{c.label}</button>
            ))}
          </div>
          {searched && (
            <button type="button" className="btn btn-outline-dark" style={{ fontSize: '11px', padding: '6px 10px' }}
              onClick={() => { setKeyword(''); setSearched('') }}>
              '{searched}' 검색 지우기
            </button>
          )}
        </div>

        {loading ? (
          <div className="loading">불러오는 중</div>
        ) : places.length === 0 ? (
          <div className="empty">
            <div className="empty-icon">📍</div>
            <p>{regionFilter === 'mine' ? '내 활동 지역에 등록된 장소가 없어요. 지역을 "전체 지역"으로 바꿔 보세요.' : '장소가 없어요'}</p>
          </div>
        ) : (
          <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(280px, 1fr))', gap: '2px' }}>
            {places.map((place, i) => (
                <div key={place.placeId} style={{ position: 'relative', height: '300px', overflow: 'hidden' }}>
                  <div
                    onClick={() => navigate(`/places/${place.placeId}`)}
                    role="link" aria-label={`${place.placeName} 상세`}
                    style={{
                      height: '100%', cursor: 'pointer',
                      background: place.placeImg ? `url(${place.placeImg}) center/cover` : ['#1a1a1a', '#222', '#181818', '#202020'][i % 4],
                    }}
                    onMouseEnter={e => { e.currentTarget.querySelector('.overlay').style.background = 'rgba(0,0,0,0.6)' }}
                    onMouseLeave={e => { e.currentTarget.querySelector('.overlay').style.background = 'linear-gradient(to top,rgba(0,0,0,0.7) 0%,transparent 60%)' }}
                  >
                    <div className="overlay" style={{ position: 'absolute', inset: 0, background: 'linear-gradient(to top,rgba(0,0,0,0.7) 0%,transparent 60%)', transition: 'background 0.3s' }} />
                    <div style={{ position: 'absolute', bottom: 0, left: 0, padding: '28px', color: '#fff' }}>
                      {(place.regionName || place.placeCategory) && (
                        <p style={{ fontSize: '12px', opacity: 0.7, marginBottom: '4px' }}>
                          {[place.regionName, placeCategoryLabel(place.placeCategory)].filter(Boolean).join(' · ')}
                        </p>
                      )}
                      <h3 style={{ fontSize: '18px', fontWeight: '700', letterSpacing: '-0.2px' }}>{place.placeName}</h3>
                      {place.placeInfo && (
                        <p style={{ fontSize: '13px', opacity: 0.6, marginTop: '4px' }}>
                          {place.placeInfo.slice(0, 40)}{place.placeInfo.length > 40 ? '...' : ''}
                        </p>
                      )}
                    </div>
                  </div>
                </div>
            ))}
          </div>
        )}
      </div>
    </div>
  )
}
