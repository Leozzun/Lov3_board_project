import { useEffect, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { getPlaces, searchPlaces } from '../api/axios'
import { useAuth } from '../contexts/AuthContext'

export default function Places() {
  const [places, setPlaces] = useState([])
  const [keyword, setKeyword] = useState('')
  const [loading, setLoading] = useState(true)
  const { isAdmin } = useAuth()
  const navigate = useNavigate()

  const fetchPlaces = async (kw = '') => {
    setLoading(true)
    try {
      const res = kw ? await searchPlaces(kw) : await getPlaces()
      setPlaces(res.data)
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => { fetchPlaces() }, [])

  const handleSearch = (e) => { e.preventDefault(); fetchPlaces(keyword) }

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

      <div className="container" style={{ padding: '80px 40px' }}>
        {/* 장소 등록·수정·삭제는 관리자 페이지 "장소 관리" 탭으로 옮김 */}
        {isAdmin && (
          <div style={{ marginBottom: '48px', display: 'flex', justifyContent: 'flex-end' }}>
            <Link to="/admin?tab=places" className="btn btn-dark" style={{ fontSize: '12px' }}>장소 관리 (관리자)</Link>
          </div>
        )}

        {loading ? (
          <div className="loading">불러오는 중</div>
        ) : places.length === 0 ? (
          <div className="empty"><div className="empty-icon">📍</div><p>검색 결과가 없어요</p></div>
        ) : (
          <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(280px, 1fr))', gap: '2px' }}>
            {places.map((place, i) => (
                <div key={place.placeId} style={{ position: 'relative', height: '300px', overflow: 'hidden' }}>
                  <div
                    onClick={() => navigate(`/boards?placeId=${place.placeId}`)}
                    style={{
                      height: '100%', cursor: 'pointer',
                      background: place.placeImg ? `url(${place.placeImg}) center/cover` : ['#1a1a1a', '#222', '#181818', '#202020'][i % 4],
                    }}
                    onMouseEnter={e => { e.currentTarget.querySelector('.overlay').style.background = 'rgba(0,0,0,0.6)' }}
                    onMouseLeave={e => { e.currentTarget.querySelector('.overlay').style.background = 'linear-gradient(to top,rgba(0,0,0,0.7) 0%,transparent 60%)' }}
                  >
                    <div className="overlay" style={{ position: 'absolute', inset: 0, background: 'linear-gradient(to top,rgba(0,0,0,0.7) 0%,transparent 60%)', transition: 'background 0.3s' }} />
                    <div style={{ position: 'absolute', bottom: 0, left: 0, padding: '28px', color: '#fff' }}>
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

