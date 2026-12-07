import { useEffect, useState } from 'react'
import { getPlaces, searchPlaces, addPlace, updatePlace, deletePlace, uploadImage } from '../../api/axios'
import ImageUploader from '../ImageUploader'

const EMPTY_FORM = { placeName: '', placeImg: '', placeInfo: '' }

// 관리자: 장소 직접 등록·수정·삭제 (장소 탭 페이지에 있던 관리자 기능을 옮김)
// AI로 확정한 Google 장소도 여기서 이름·사진·설명을 고칠 수 있음 (사진은 8단계 전까지 관리자가 직접 올림)
export default function PlaceManager({ showToast }) {
  const [places, setPlaces] = useState([])
  const [keyword, setKeyword] = useState('')
  const [loading, setLoading] = useState(true)
  const [showAddForm, setShowAddForm] = useState(false)
  const [addForm, setAddForm] = useState(EMPTY_FORM)
  const [editTarget, setEditTarget] = useState(null)
  const [editImgUrl, setEditImgUrl] = useState('')   // 수정 폼 미리보기용 서명 URL (폼의 placeImg에는 S3 키를 넣음)
  const [editForm, setEditForm] = useState(EMPTY_FORM)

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

  const handleAdd = async (e) => {
    e.preventDefault()
    try {
      await addPlace(addForm)
      setShowAddForm(false)
      setAddForm(EMPTY_FORM)
      fetchPlaces()
      showToast('장소를 등록했습니다')
    } catch (err) {
      showToast(err.response?.data?.message || '등록에 실패했습니다')
    }
  }

  const startEdit = (place) => {
    setEditTarget(place.placeId)
    setEditForm({ placeName: place.placeName, placeImg: place.placeImgKey || '', placeInfo: place.placeInfo || '' })
    setEditImgUrl(place.placeImg || '')
  }

  const handleUpdate = async (e, placeId) => {
    e.preventDefault()
    try {
      await updatePlace(placeId, editForm)
      setEditTarget(null)
      fetchPlaces()
      showToast('수정했습니다')
    } catch {
      showToast('수정에 실패했습니다')
    }
  }

  const handleDelete = async (placeId, placeName) => {
    if (!window.confirm(`"${placeName}" 장소를 삭제할까요?`)) return
    try {
      await deletePlace(placeId)
      fetchPlaces()
      showToast('삭제했습니다')
    } catch {
      showToast('삭제에 실패했습니다')
    }
  }

  const small = { fontSize: '11px', padding: '6px 12px' }

  return (
    <section>
      <h2 style={{ fontSize: '20px', fontWeight: '800', marginBottom: '8px' }}>장소 관리</h2>
      <p style={{ fontSize: '13px', color: '#a0a0a0', marginBottom: '24px' }}>
        장소를 직접 등록하거나 이름·사진·설명을 고쳐요. AI로 찾은 장소는 "AI 장소 추출" 탭에서 등록해요.
      </p>

      <div style={{ display: 'flex', gap: '8px', flexWrap: 'wrap', marginBottom: '24px', alignItems: 'center' }}>
        <form onSubmit={handleSearch} style={{ display: 'flex', gap: '6px', flex: 1, minWidth: '220px', maxWidth: '420px' }}>
          <input value={keyword} onChange={e => setKeyword(e.target.value)} placeholder="장소 이름 검색" aria-label="장소 이름 검색"
            style={{ flex: 1, padding: '8px', border: '1px solid #d0d7de' }} />
          <button type="submit" className="btn btn-outline-dark" style={small}>검색</button>
        </form>
        <button onClick={() => { setShowAddForm(!showAddForm); setAddForm(EMPTY_FORM) }} className="btn btn-dark" style={{ fontSize: '12px' }}>
          + 장소 등록
        </button>
      </div>

      {/* 추가 폼 */}
      {showAddForm && (
        <div style={{ borderTop: '2px solid #0a0a0a', borderBottom: '1px solid #e8e8e8', padding: '32px 0', marginBottom: '32px' }}>
          <h3 style={{ fontSize: '18px', fontWeight: '700', marginBottom: '24px' }}>새 장소 등록</h3>
          <form onSubmit={handleAdd} style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(240px, 1fr))', gap: '24px 48px' }}>
            <div className="form-group">
              <label>장소명</label>
              <input value={addForm.placeName} onChange={e => setAddForm(p => ({ ...p, placeName: e.target.value }))} required />
            </div>
            <div className="form-group">
              <label>장소 사진</label>
              <ImageUploader onUploaded={(key) => setAddForm(p => ({ ...p, placeImg: key }))} uploadFn={uploadImage} />
            </div>
            <div className="form-group" style={{ gridColumn: '1 / -1' }}>
              <label>장소 설명</label>
              <textarea value={addForm.placeInfo} onChange={e => setAddForm(p => ({ ...p, placeInfo: e.target.value }))} />
            </div>
            <div style={{ gridColumn: '1 / -1', display: 'flex', gap: '12px' }}>
              <button type="submit" className="btn btn-dark" style={{ fontSize: '12px' }}>등록</button>
              <button type="button" onClick={() => setShowAddForm(false)} className="btn btn-outline-dark" style={{ fontSize: '12px' }}>취소</button>
            </div>
          </form>
        </div>
      )}

      {loading ? (
        <div className="loading">불러오는 중</div>
      ) : places.length === 0 ? (
        <div className="empty"><div className="empty-icon">📍</div><p>장소가 없어요</p></div>
      ) : (
        <div style={{ borderTop: '2px solid #0a0a0a' }}>
          {places.map(place => (
            <div key={place.placeId} style={{ borderBottom: '1px solid #f0f0f0', padding: '16px 0' }}>
              {editTarget === place.placeId ? (
                <form onSubmit={(e) => handleUpdate(e, place.placeId)} style={{ display: 'flex', flexDirection: 'column', gap: '12px', maxWidth: '520px' }}>
                  <div className="form-group" style={{ marginBottom: 0 }}>
                    <label>장소명</label>
                    <input value={editForm.placeName} onChange={e => setEditForm(p => ({ ...p, placeName: e.target.value }))} required />
                  </div>
                  <div className="form-group" style={{ marginBottom: 0 }}>
                    <label>장소 사진</label>
                    <ImageUploader currentImg={editImgUrl} onUploaded={(key) => setEditForm(p => ({ ...p, placeImg: key }))} uploadFn={uploadImage} />
                  </div>
                  <div className="form-group" style={{ marginBottom: 0 }}>
                    <label>설명</label>
                    <textarea value={editForm.placeInfo} onChange={e => setEditForm(p => ({ ...p, placeInfo: e.target.value }))} style={{ minHeight: '80px' }} />
                  </div>
                  <div style={{ display: 'flex', gap: '8px' }}>
                    <button type="submit" className="btn btn-dark" style={small}>저장</button>
                    <button type="button" onClick={() => setEditTarget(null)} className="btn btn-outline-dark" style={small}>취소</button>
                  </div>
                </form>
              ) : (
                <div style={{ display: 'flex', gap: '16px', alignItems: 'center', flexWrap: 'wrap' }}>
                  <div style={{ width: '64px', height: '64px', flexShrink: 0, background: place.placeImg ? `url(${place.placeImg}) center/cover` : '#f0f0f0' }} />
                  <div style={{ flex: 1, minWidth: '160px' }}>
                    <p style={{ fontSize: '15px', fontWeight: 600 }}>{place.placeName}</p>
                    {place.placeInfo && <p style={{ fontSize: '12px', color: '#a0a0a0', marginTop: '2px' }}>{place.placeInfo.slice(0, 60)}{place.placeInfo.length > 60 ? '...' : ''}</p>}
                  </div>
                  <div style={{ display: 'flex', gap: '6px' }}>
                    <button onClick={() => startEdit(place)} className="btn btn-outline-dark" style={small}>수정</button>
                    <button onClick={() => handleDelete(place.placeId, place.placeName)} className="btn btn-outline-dark"
                      style={{ ...small, color: '#c8102e', borderColor: '#c8102e' }}>삭제</button>
                  </div>
                </div>
              )}
            </div>
          ))}
        </div>
      )}
    </section>
  )
}
