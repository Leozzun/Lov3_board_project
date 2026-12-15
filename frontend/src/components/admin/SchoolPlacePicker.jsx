import { useState } from 'react'
import { adminSearchSchoolPlaces, adminUpdateSchool } from '../../api/axios'
import { useConfirm } from '../ui/ConfirmDialog'

const mapUrl = (placeId) => `https://www.google.com/maps/place/?q=place_id:${placeId}`

/**
 * 학교 위치 고르기 (U5-3, SPEC 9-7): 학교 이름으로 Google 검색 → 후보(이름·주소)에서 고르면 place_id만 저장
 * 추천 카페(학교 반경 1km)의 기준. 이름·주소·좌표는 저장하지 않음 → 저장된 값은 지도 링크로 확인
 */
export default function SchoolPlacePicker({ school, onSaved, showToast }) {
  const [confirmEl, confirm] = useConfirm()
  const [open, setOpen] = useState(false)
  const [q, setQ] = useState(school.schoolName)
  const [hits, setHits] = useState(null)
  const [busy, setBusy] = useState(false)

  const search = async (e) => {
    e.preventDefault()
    setBusy(true)
    try {
      setHits((await adminSearchSchoolPlaces(q.trim())).data)
    } catch (err) {
      showToast(err.response?.data?.message || '검색하지 못했어요')
    } finally {
      setBusy(false)
    }
  }
  const save = async (placeId) => {
    setBusy(true)
    try {
      onSaved((await adminUpdateSchool(school.schoolId, { googlePlaceId: placeId })).data)
      showToast(placeId ? '학교 위치를 정했어요. 다음 승인부터 추천 카페가 붙어요' : '학교 위치를 지웠어요')
      setOpen(false)
      setHits(null)
    } catch (err) {
      showToast(err.response?.data?.message || '저장하지 못했어요')
    } finally {
      setBusy(false)
    }
  }
  const small = { fontSize: '12px', padding: '0 10px', height: '32px' }

  return (
    <div style={{ display: 'flex', flexWrap: 'wrap', alignItems: 'center', gap: '6px', marginBottom: '10px', fontSize: '12px' }}>
      {confirmEl}
      <span style={{ fontWeight: 700 }}>학교 위치</span>
      {school.googlePlaceId
        ? <a href={mapUrl(school.googlePlaceId)} target="_blank" rel="noopener noreferrer">지도에서 확인</a>
        : <span style={{ fontWeight: 'var(--fw-strong)', color: school.meetingEnabled ? 'var(--c-text)' : 'var(--c-sub2)' }}>없음{school.meetingEnabled ? ' (추천 카페 없이 검색만)' : ''}</span>}
      <button type="button" className="btn btn-outline-dark" style={small} onClick={() => setOpen(o => !o)} aria-expanded={open}>{open ? '닫기' : school.googlePlaceId ? '바꾸기' : '정하기'}</button>
      {school.googlePlaceId && !open && <button type="button" className="ui-btn danger-soft sm" style={small} disabled={busy} onClick={async () => (await confirm({ title: '학교 위치를 지울까요?', message: '추천 카페를 찾을 기준 위치가 없어져요.', confirmLabel: '지우기', danger: true })) && save('')}>지우기</button>}
      {open && (
        <div style={{ flexBasis: '100%', padding: '10px', background: 'var(--c-shade)', borderRadius: '12px' }}>
          <form onSubmit={search} style={{ display: 'flex', gap: '6px', flexWrap: 'wrap' }}>
            <input value={q} onChange={e => setQ(e.target.value)} maxLength={50} aria-label={`${school.schoolName} 위치 검색어`} style={{ flex: '1 1 200px' }} />
            <button type="submit" className="btn btn-dark" style={small} disabled={busy || !q.trim()}>Google에서 찾기</button>
          </form>
          <p style={{ fontSize: 'var(--fs-12)', color: 'var(--c-sub2)', margin: '4px 0 0' }}>정문·본관처럼 학교 한가운데가 나오는 후보를 골라 주세요. 검색 1번 = Text Search 1회(하루 150회 같이 셈).</p>
          {hits && (hits.length === 0 ? <p style={{ marginTop: '6px' }}>찾은 곳이 없어요.</p> : (
            <ul style={{ listStyle: 'none', padding: 0, margin: '8px 0 0' }}>
              {hits.map(h => (
                <li key={h.placeId} style={{ display: 'flex', alignItems: 'center', gap: '8px', padding: '6px 0', borderBottom: '1px solid rgba(0,0,0,0.08)' }}>
                  <span style={{ flex: 1 }}><b>{h.name}</b> <span style={{ color: 'var(--c-sub2)' }}>{h.address}</span>{' '}
                    <a href={mapUrl(h.placeId)} target="_blank" rel="noopener noreferrer">지도</a></span>
                  <button type="button" className="btn btn-outline-dark" style={small} disabled={busy} onClick={() => save(h.placeId)}>이곳으로</button>
                </li>
              ))}
              <li style={{ fontSize: 'var(--fs-12)', color: 'var(--c-sub2)', paddingTop: '4px' }} translate="no">Google Maps</li>
            </ul>
          ))}
        </div>
      )}
    </div>
  )
}
