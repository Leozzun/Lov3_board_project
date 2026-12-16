import { useEffect, useState } from 'react'
import { getPlaces, searchPlaces, addPlace, updatePlace, deletePlace, uploadImage, getRegions } from '../../api/axios'
import { sidoShortName, regionOptionLabel } from '../../utils/regionLabel'
import ImageUploader from '../ImageUploader'
import { PLACE_CATEGORIES, placeCategoryLabel } from '../../utils/placeCategory'
import { useConfirm } from '../ui/ConfirmDialog'

const EMPTY_FORM = { placeName: '', placeImg: '', placeInfo: '', regionId: '', placeCategory: '' }

// 폼 → 요청 (지역·카테고리 빈 값은 null = 지정 안 함)
const toRequest = (form) => ({ ...form, regionId: form.regionId ? Number(form.regionId) : null, placeCategory: form.placeCategory || null })

// 관리자: 장소 직접 등록·수정·삭제 (장소 탭 페이지에 있던 관리자 기능을 옮김)
// AI로 확정한 Google 장소도 여기서 이름·사진·설명·지역·카테고리를 고칠 수 있음 (사진은 8단계 전까지 관리자가 직접 올림)
export default function PlaceManager({ showToast }) {
  const [confirmEl, confirm] = useConfirm()
  const [places, setPlaces] = useState([])
  const [keyword, setKeyword] = useState('')
  const [loading, setLoading] = useState(true)
  const [showAddForm, setShowAddForm] = useState(false)
  const [addForm, setAddForm] = useState(EMPTY_FORM)
  const [editTarget, setEditTarget] = useState(null)
  const [editImgUrl, setEditImgUrl] = useState('')   // 수정 폼 미리보기용 서명 URL (폼의 placeImg에는 S3 키를 넣음)
  const [editForm, setEditForm] = useState(EMPTY_FORM)
  const [regions, setRegions] = useState([])

  const fetchPlaces = async (kw = '') => {
    setLoading(true)
    try {
      const res = kw ? await searchPlaces(kw) : await getPlaces()
      setPlaces(res.data)
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    fetchPlaces()
    getRegions().then(r => setRegions(r.data)).catch(() => showToast('지역 목록을 불러오지 못했어요'))
  }, [])

  const handleSearch = (e) => { e.preventDefault(); fetchPlaces(keyword) }

  const handleAdd = async (e) => {
    e.preventDefault()
    try {
      await addPlace(toRequest(addForm))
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
    setEditForm({ placeName: place.placeName, placeImg: place.placeImgKey || '', placeInfo: place.placeInfo || '',
      regionId: place.regionId ?? '', placeCategory: place.placeCategory || '' })
    setEditImgUrl(place.placeImg || '')
  }

  const handleUpdate = async (e, placeId) => {
    e.preventDefault()
    try {
      await updatePlace(placeId, toRequest(editForm))
      setEditTarget(null)
      fetchPlaces()
      showToast('수정했습니다')
    } catch (err) {
      showToast(err.response?.data?.message || '수정에 실패했습니다')
    }
  }

  const handleDelete = async (placeId, placeName) => {
    if (!(await confirm({ title: `"${placeName}" 장소를 삭제할까요?`, confirmLabel: '삭제', danger: true }))) return
    try {
      await deletePlace(placeId)
      fetchPlaces()
      showToast('삭제했습니다')
    } catch {
      showToast('삭제에 실패했습니다')
    }
  }

  const small = { fontSize: 'var(--fs-12)', padding: '6px 12px' }
  const sidoList = [...new Set(regions.map(r => r.sido))]

  // 지역·카테고리 선택 (등록·수정 폼 공용). 지역이 없으면 장소 탭의 지역 필터에서 안 보임
  const regionCategoryFields = (form, setForm, prefix) => (
    <>
      <div className="form-group" style={{ marginBottom: 0 }}>
        <label htmlFor={`${prefix}-region`}>지역</label>
        <select id={`${prefix}-region`} value={form.regionId} onChange={e => setForm(p => ({ ...p, regionId: e.target.value }))}>
          <option value="">지정 안 함 (지역 필터에서 안 보임)</option>
          {sidoList.map(sido => (
            <optgroup key={sido} label={sidoShortName(regions, sido)}>
              {regions.filter(r => r.sido === sido).map(r => <option key={r.regionId} value={r.regionId}>{regionOptionLabel(r)}</option>)}
            </optgroup>
          ))}
        </select>
      </div>
      <div className="form-group" style={{ marginBottom: 0 }}>
        <label htmlFor={`${prefix}-category`}>카테고리</label>
        <select id={`${prefix}-category`} value={form.placeCategory} onChange={e => setForm(p => ({ ...p, placeCategory: e.target.value }))}>
          <option value="">지정 안 함</option>
          {PLACE_CATEGORIES.map(c => <option key={c.code} value={c.code}>{c.label}</option>)}
        </select>
      </div>
    </>
  )

  return (
    <section>
      {confirmEl}
      <h2 style={{ fontSize: '20px', fontWeight: '800', marginBottom: '8px' }}>장소 관리</h2>
      <p style={{ fontSize: '13px', color: 'var(--c-sub2)', marginBottom: '24px' }}>
        장소를 직접 등록하거나 이름·사진·설명을 고쳐요. AI로 찾은 장소는 "AI 장소 추출" 탭에서 등록해요.
      </p>

      <div style={{ display: 'flex', gap: '8px', flexWrap: 'wrap', marginBottom: '24px', alignItems: 'center' }}>
        <form onSubmit={handleSearch} style={{ display: 'flex', gap: '6px', flex: 1, minWidth: '220px', maxWidth: '420px' }}>
          <input value={keyword} onChange={e => setKeyword(e.target.value)} placeholder="장소 이름 검색" aria-label="장소 이름 검색"
            style={{ flex: 1, padding: '8px', border: '1px solid rgba(0,0,0,0.12)' }} />
          <button type="submit" className="btn btn-outline-dark" style={small}>검색</button>
        </form>
        <button onClick={() => { setShowAddForm(!showAddForm); setAddForm(EMPTY_FORM) }} className="btn btn-dark" style={{ fontSize: '12px' }}>
          + 장소 등록
        </button>
      </div>

      {/* 추가 폼 */}
      {showAddForm && (
        <div style={{ borderTop: '1px solid rgba(0,0,0,0.08)', borderBottom: '1px solid rgba(0,0,0,0.08)', padding: '32px 0', marginBottom: '32px' }}>
          <h3 style={{ fontSize: '18px', fontWeight: '700', marginBottom: '24px' }}>새 장소 등록</h3>
          <form onSubmit={handleAdd} style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(240px, 1fr))', gap: '24px 48px' }}>
            <div className="form-group">
              <label htmlFor="place-add-name">장소명</label>
              <input id="place-add-name" value={addForm.placeName} onChange={e => setAddForm(p => ({ ...p, placeName: e.target.value }))} required />
            </div>
            <div className="form-group">
              <label htmlFor="place-add-img">장소 사진</label>
              <ImageUploader inputId="place-add-img" onUploaded={(key) => setAddForm(p => ({ ...p, placeImg: key }))} uploadFn={uploadImage} />
            </div>
            {regionCategoryFields(addForm, setAddForm, 'place-add')}
            <div className="form-group" style={{ gridColumn: '1 / -1' }}>
              <label htmlFor="place-add-info">장소 설명</label>
              <textarea id="place-add-info" value={addForm.placeInfo} onChange={e => setAddForm(p => ({ ...p, placeInfo: e.target.value }))} />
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
        <div style={{ borderTop: '1px solid rgba(0,0,0,0.08)' }}>
          {places.map(place => (
            <div key={place.placeId} style={{ borderBottom: '1px solid var(--c-shade)', padding: '16px 0' }}>
              {editTarget === place.placeId ? (
                <form onSubmit={(e) => handleUpdate(e, place.placeId)} style={{ display: 'flex', flexDirection: 'column', gap: '12px', maxWidth: '520px' }}>
                  <div className="form-group" style={{ marginBottom: 0 }}>
                    <label htmlFor="place-edit-name">장소명</label>
                    <input id="place-edit-name" value={editForm.placeName} onChange={e => setEditForm(p => ({ ...p, placeName: e.target.value }))} required />
                  </div>
                  <div className="form-group" style={{ marginBottom: 0 }}>
                    <label htmlFor="place-edit-img">장소 사진</label>
                    <ImageUploader inputId="place-edit-img" currentImg={editImgUrl} onUploaded={(key) => setEditForm(p => ({ ...p, placeImg: key }))} uploadFn={uploadImage} />
                  </div>
                  {regionCategoryFields(editForm, setEditForm, 'place-edit')}
                  <div className="form-group" style={{ marginBottom: 0 }}>
                    <label htmlFor="place-edit-info">설명</label>
                    <textarea id="place-edit-info" value={editForm.placeInfo} onChange={e => setEditForm(p => ({ ...p, placeInfo: e.target.value }))} style={{ minHeight: '80px' }} />
                  </div>
                  <div style={{ display: 'flex', gap: '8px' }}>
                    <button type="submit" className="btn btn-dark" style={small}>저장</button>
                    <button type="button" onClick={() => setEditTarget(null)} className="btn btn-outline-dark" style={small}>취소</button>
                  </div>
                </form>
              ) : (
                <div style={{ display: 'flex', gap: '16px', alignItems: 'center', flexWrap: 'wrap' }}>
                  <div style={{ width: '64px', height: '64px', flexShrink: 0, background: place.placeImg ? `url(${place.placeImg}) center/cover` : 'var(--c-shade)' }} />
                  <div style={{ flex: 1, minWidth: '160px' }}>
                    <p style={{ fontSize: '15px', fontWeight: 600 }}>
                      {place.placeName}
                      {place.google && <span style={{ marginLeft: '6px', fontSize: 'var(--fs-12)', fontWeight: 700, padding: '1px 6px', border: '1px solid rgba(0,0,0,0.12)', color: 'var(--c-sub2)' }}>Google 장소</span>}
                    </p>
                    <p style={{ fontWeight: 'var(--fw-strong)', fontSize: '12px', color: place.regionName ? 'var(--c-sub2)' : 'var(--c-text)', marginTop: '2px' }}>
                      {[place.regionName || '지역 없음', placeCategoryLabel(place.placeCategory)].filter(Boolean).join(' · ')}
                    </p>
                    {place.placeInfo && <p style={{ fontSize: '12px', color: 'var(--c-sub2)', marginTop: '2px' }}>{place.placeInfo.slice(0, 60)}{place.placeInfo.length > 60 ? '...' : ''}</p>}
                  </div>
                  <div style={{ display: 'flex', gap: '6px' }}>
                    <button onClick={() => startEdit(place)} className="btn btn-outline-dark" style={small}>수정</button>
                    <button onClick={() => handleDelete(place.placeId, place.placeName)} className="ui-btn danger-soft sm"
                      style={{ ...small, height: 'auto' }}>삭제</button>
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
