import { useState } from 'react'
import { leaveMatch } from '../../api/axios'

/**
 * 매칭 후 취소 (U5-4, SPEC 9-10). 미팅 전까지
 * - 24시간 전까지: 경고 없음. 24시간 안: "경고가 1회 쌓여요" + 확인 체크 후에만 취소
 * - 취소하면 남은 사람은 풀로 돌아가거나(모집 마감 전) 신청이 취소되고, 나는 이번 주에 다시 신청할 수 없음
 */
export default function LeaveMeeting({ match, onDone, onError }) {
  const [open, setOpen] = useState(false)
  const [agree, setAgree] = useState(false)
  const [busy, setBusy] = useState(false)
  if (!match.canLeave) return null
  const late = match.lateCancel

  const submit = async () => {
    setBusy(true)
    try {
      const { data } = await leaveMatch(match.matchId)
      onDone(data.warned ? '미팅을 취소했어요. 경고 1회가 쌓였어요' : '미팅을 취소했어요')
    } catch (err) {
      onError(err.response?.data?.message || '취소하지 못했어요')
      setBusy(false)
    }
  }

  return (
    <section aria-labelledby="leave-title" style={{ marginTop: '28px', paddingTop: '16px', borderTop: '1px solid #e0e0e0' }}>
      <h2 id="leave-title" className="sr-only">미팅 취소</h2>
      {!open ? (
        <button type="button" className="btn btn-outline-dark" onClick={() => setOpen(true)} style={{ fontSize: '13px', minHeight: '44px', color: '#c8102e', borderColor: '#c8102e' }}>미팅 취소</button>
      ) : (
        <div role="dialog" aria-modal="false" aria-labelledby="leave-confirm-title" style={{ padding: '14px', border: `2px solid ${late ? '#c8102e' : '#e0e0e0'}` }}>
          <p id="leave-confirm-title" style={{ fontSize: '14px', fontWeight: 800, margin: '0 0 8px' }}>이 미팅을 취소할까요?</p>
          <ul style={{ fontSize: '13px', color: '#333', paddingLeft: '18px', margin: '0 0 10px', lineHeight: 1.7 }}>
            {late
              ? <li style={{ color: '#c8102e', fontWeight: 700 }}>미팅 24시간 안이라 경고가 1회 쌓여요. (90일 안에 경고 3회면 30일 동안 신청할 수 없어요)</li>
              : <li>미팅 24시간 전이라 경고는 없어요.</li>}
            <li>매칭이 취소되고, 다른 참가자에게는 "참가자 한 명이 취소했어요"라고만 알려요.</li>
            <li>이번 주에는 미팅을 다시 신청할 수 없어요.</li>
          </ul>
          {late && (
            <label style={{ display: 'flex', gap: '8px', alignItems: 'center', fontSize: '13px', marginBottom: '10px' }}>
              <input type="checkbox" checked={agree} onChange={e => setAgree(e.target.checked)} /> 경고가 쌓이는 것을 확인했어요
            </label>
          )}
          <div style={{ display: 'flex', gap: '8px' }}>
            <button type="button" className="btn btn-dark" disabled={busy || (late && !agree)} onClick={submit} style={{ fontSize: '13px', minHeight: '44px', background: '#c8102e', borderColor: '#c8102e' }}>
              {busy ? '취소하는 중' : '미팅 취소하기'}
            </button>
            <button type="button" className="btn btn-outline-dark" disabled={busy} onClick={() => { setOpen(false); setAgree(false) }} style={{ fontSize: '13px', minHeight: '44px' }}>그대로 두기</button>
          </div>
        </div>
      )}
    </section>
  )
}
