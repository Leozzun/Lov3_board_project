import { useEffect, useState } from 'react'
import { adminGetMeetingCafes, adminRefreshMeetingCafes } from '../../api/axios'

const mapUrl = (placeId) => `https://www.google.com/maps/place/?q=place_id:${placeId}`

// 모임 추천 카페 (U5-3): 승인할 때 자동(같은 학교·같은 주는 공유). place_id만 저장돼 있어서 지도 링크로 확인. "다시 찾기" = Nearby Search 1회
export default function MeetingCafesPanel({ meetingId, showToast }) {
  const [ids, setIds] = useState(null)
  const [busy, setBusy] = useState(false)
  const load = () => adminGetMeetingCafes(meetingId).then(r => setIds(r.data)).catch(() => setIds([]))
  useEffect(() => { load() }, [meetingId])   // eslint-disable-line react-hooks/exhaustive-deps
  const refresh = async () => {
    setBusy(true)
    try {
      const { data } = await adminRefreshMeetingCafes(meetingId)
      showToast(data.count > 0 ? `추천 카페 ${data.count}곳을 받았어요` : '추천 카페를 받지 못했어요 (오늘 한도·Google 오류·근처 카페 없음)')
      load()
    } catch (err) {
      showToast(err.response?.data?.message || '다시 찾지 못했어요')
    } finally {
      setBusy(false)
    }
  }
  return (
    <div style={{ padding: '10px 12px', background: 'var(--c-shade)', borderRadius: '12px', marginBottom: '8px', fontSize: '12px' }}>
      {ids === null ? '불러오는 중' : ids.length === 0 ? <span>추천 카페 없음 (학교 위치가 없거나 받지 못함 → 대표는 검색만)</span> : (
        <span>추천 카페 {ids.length}곳: {ids.map((id, i) => <a key={id} href={mapUrl(id)} target="_blank" rel="noopener noreferrer" style={{ marginLeft: '6px' }}>{i + 1}번</a>)}</span>
      )}
      <button type="button" className="btn btn-outline-dark" disabled={busy} onClick={refresh} style={{ fontSize: '12px', padding: '0 10px', height: '30px', marginLeft: '10px' }}>다시 찾기</button>
    </div>
  )
}
