import { useState } from 'react'
import { reportNoShow } from '../../api/axios'
import { formatMeetingTime } from '../../utils/meeting'

/**
 * 노쇼 신고 (U5-4, SPEC 9-10): 확정 매칭, 미팅 시각부터 24시간 안, 같은 매칭의 다른 사람만
 * - 서로 다른 2명이 같은 사람을 신고하면 노쇼 확정(그 사람 경고 2회). 누가 신고했는지는 상대에게 알리지 않음
 * - 신고 전 확인 단계: "허위 신고는 신고한 사람에게 불이익이 있을 수 있어요"
 */
export default function NoShowReport({ match, onDone, onError }) {
  const [target, setTarget] = useState(null)
  const [agree, setAgree] = useState(false)
  const [busy, setBusy] = useState(false)
  if (!match.reportOpen) return null
  const others = [...match.teamA, ...match.teamB].filter(p => !p.me)
  const reported = new Set(match.myReports || [])

  const submit = async () => {
    setBusy(true)
    try {
      await reportNoShow(match.matchId, target.profile.memberNo)
      setTarget(null)
      setAgree(false)
      onDone('신고했어요. 신고한 사람은 상대에게 알리지 않아요')
    } catch (err) {
      onError(err.response?.data?.message || '신고하지 못했어요')
    } finally {
      setBusy(false)
    }
  }

  return (
    <section aria-labelledby="noshow-title" style={{ marginTop: '24px', padding: '14px', border: '1px solid #e0e0e0' }}>
      <h2 id="noshow-title" style={{ fontSize: '14px', fontWeight: 800, marginBottom: '4px' }}>노쇼 신고</h2>
      <p style={{ fontSize: '12px', color: '#5a5a5a', margin: '0 0 10px', lineHeight: 1.6 }}>
        미팅에 나오지 않은 사람이 있으면 {formatMeetingTime(match.reportUntil)}까지 신고할 수 있어요. 서로 다른 두 사람이 신고하면 노쇼로 확정돼요.
      </p>
      <ul style={{ listStyle: 'none', padding: 0, margin: 0 }}>
        {others.map(p => (
          <li key={p.profile.memberNo} style={{ display: 'flex', alignItems: 'center', gap: '8px', padding: '6px 0', borderBottom: '1px solid #f0f0f0' }}>
            <span style={{ flex: 1, fontSize: '13px' }}>{p.profile.name}</span>
            {reported.has(p.profile.memberNo)
              ? <span style={{ fontSize: '12px', color: '#a0a0a0' }}>신고함</span>
              : <button type="button" className="board-small-btn" onClick={() => { setTarget(p); setAgree(false) }} style={{ minHeight: '36px' }}>노쇼 신고</button>}
          </li>
        ))}
      </ul>
      {target && (
        <div role="dialog" aria-modal="false" aria-labelledby="noshow-confirm-title" style={{ marginTop: '12px', padding: '12px', background: '#f5f5f5' }}>
          <p id="noshow-confirm-title" style={{ fontSize: '13px', fontWeight: 800, margin: '0 0 6px' }}>{target.profile.name}님을 노쇼로 신고할까요?</p>
          <p style={{ fontSize: '12px', color: '#c8102e', margin: '0 0 8px', lineHeight: 1.6 }}>허위 신고는 신고한 사람에게 불이익이 있을 수 있어요.</p>
          <label style={{ display: 'flex', gap: '8px', alignItems: 'center', fontSize: '13px', marginBottom: '10px' }}>
            <input type="checkbox" checked={agree} onChange={e => setAgree(e.target.checked)} /> 이 사람은 미팅에 나오지 않았어요
          </label>
          <div style={{ display: 'flex', gap: '8px' }}>
            <button type="button" className="btn btn-dark" disabled={!agree || busy} onClick={submit} style={{ fontSize: '13px', minHeight: '40px' }}>{busy ? '신고하는 중' : '신고하기'}</button>
            <button type="button" className="btn btn-outline-dark" disabled={busy} onClick={() => setTarget(null)} style={{ fontSize: '13px', minHeight: '40px' }}>닫기</button>
          </div>
        </div>
      )}
    </section>
  )
}
