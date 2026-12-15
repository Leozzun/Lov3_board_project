import { useEffect, useState } from 'react'
import { adminGetMeetingStats } from '../../api/axios'

const APP_LABEL = { WAITING: '짝 찾는 중', MATCHED: '매칭됨', CANCELED: '취소', EXPIRED: '만료' }
const MATCH_LABEL = { PENDING_LINK: '링크 기다림', CONFIRMED: '확정', CANCELED: '취소' }

// 관리자 숫자 화면 (U5-2, 운영도): 누가 신청했는지는 보이지 않고 숫자만. 신고 때 그 매칭만 여는 기능은 U5-4
export default function MeetingStatsPanel({ meetingId, dept }) {
  const [s, setS] = useState(null)
  const [error, setError] = useState('')
  useEffect(() => {
    adminGetMeetingStats(meetingId).then(r => setS(r.data)).catch(err => setError(err.response?.data?.message || '숫자를 불러오지 못했어요.'))
  }, [meetingId])
  if (error) return <p role="alert" style={{ fontSize: '12px', color: 'var(--c-danger)' }}>{error}</p>
  if (!s) return <div className="loading">불러오는 중</div>
  const cell = { fontSize: 'var(--fs-12)', padding: '4px 10px', background: 'var(--glass-card-bg)', boxShadow: 'var(--glass-card-shadow)', borderRadius: '10px' }
  return (
    <div style={{ padding: '12px', background: 'var(--c-shade)', borderRadius: '12px', marginBottom: '8px', display: 'grid', gap: '8px' }}>
      <div style={{ display: 'flex', gap: '6px', flexWrap: 'wrap' }}>
        <span style={cell}>대기 남 <b>{s.waitingMale}</b></span>
        <span style={cell}>대기 여 <b>{s.waitingFemale}</b></span>
      </div>
      <div style={{ display: 'flex', gap: '6px', flexWrap: 'wrap' }}>
        {Object.entries(APP_LABEL).map(([k, l]) => <span key={k} style={cell}>신청 {l} <b>{s.applications[k] || 0}</b></span>)}
      </div>
      <div style={{ display: 'flex', gap: '6px', flexWrap: 'wrap' }}>
        {Object.entries(MATCH_LABEL).map(([k, l]) => <span key={k} style={cell}>매칭 {l} <b>{s.matches[k] || 0}</b></span>)}
      </div>
      {s.waitingGroups.length > 0 && (
        <div style={{ display: 'flex', gap: '6px', flexWrap: 'wrap' }}>
          {s.waitingGroups.map(g => <span key={g.label} style={{ ...cell, color: 'var(--c-sub2)' }}>{dept ? '' : '학교 '}{g.label} {g.count}</span>)}
        </div>
      )}
      <p style={{ fontSize: 'var(--fs-12)', color: 'var(--c-sub2)', margin: 0 }}>숫자만 보여요. 신청한 사람·매칭된 사람 목록은 볼 수 없어요(신고 처리 때만, U5-4).</p>
    </div>
  )
}
