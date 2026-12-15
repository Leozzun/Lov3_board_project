import { useEffect, useState } from 'react'
import { adminGetMeetingWarnings, adminCancelMeetingWarning, adminGetNoShowMatches, adminOpenNoShowMatch, adminGetMatchAccessLogs } from '../../api/axios'
import { formatMeetingTime, warningLabel } from '../../utils/meeting'
import { useConfirm } from '../ui/ConfirmDialog'

const small = { fontSize: 'var(--fs-12)', padding: '6px 10px' }

/**
 * 관리자: 미팅 경고·노쇼 신고 (U5-4, SPEC 9-10·9-5-2)
 * - 경고 목록(회원·이유·횟수·매칭·받은 시각·취소 여부) + 잘못된 경고 취소 → 신청 제한은 바로 다시 계산
 * - 노쇼 신고가 들어온 매칭은 숫자만. "열어 보기"를 누를 때마다 열람 기록이 남고, 참가자·신고·경고만 보임(오픈채팅·카페 없음)
 */
export default function MeetingWarningManager({ showToast }) {
  const [confirmEl, confirm] = useConfirm()
  const [warnings, setWarnings] = useState(null)
  const [memberNo, setMemberNo] = useState('')
  const [matches, setMatches] = useState(null)
  const [detail, setDetail] = useState(null)
  const [logs, setLogs] = useState(null)
  const [busy, setBusy] = useState(false)

  const loadWarnings = (no = memberNo) => {
    adminGetMeetingWarnings(no.trim() || null).then(r => setWarnings(r.data)).catch(() => { setWarnings([]); showToast('경고 목록을 불러오지 못했어요') })
  }
  const loadMatches = () => {
    adminGetNoShowMatches().then(r => setMatches(r.data)).catch(() => { setMatches([]); showToast('신고 목록을 불러오지 못했어요') })
  }
  useEffect(() => { loadWarnings(''); loadMatches() }, [])   // eslint-disable-line react-hooks/exhaustive-deps

  const cancel = async (w) => {
    if (!(await confirm({ title: `${w.memberName || w.memberId}님의 경고(${warningLabel(w.reason)} ${w.count}회)를 취소할까요?`, message: '신청 제한은 바로 다시 계산돼요.', confirmLabel: '경고 취소' }))) return
    setBusy(true)
    try {
      const { data } = await adminCancelMeetingWarning(w.warningId)
      showToast(data.restrictedUntil ? `취소했어요. 아직 ${formatMeetingTime(data.restrictedUntil)}까지 제한이에요` : '취소했어요. 지금은 신청 제한이 없어요')
      loadWarnings()
    } catch (err) {
      showToast(err.response?.data?.message || '취소하지 못했어요')
    } finally {
      setBusy(false)
    }
  }

  const openMatch = async (matchId) => {
    if (!(await confirm({ title: `매칭 #${matchId}을 열어 볼까요?`, message: '열 때마다 열람 기록(관리자·시각·매칭)이 남아요.', confirmLabel: '열어 보기' }))) return
    try {
      setDetail((await adminOpenNoShowMatch(matchId)).data)
    } catch (err) {
      showToast(err.response?.data?.message || '열지 못했어요')
    }
  }

  const nameOf = (no) => detail?.members.find(m => m.memberNo === no)?.name || `#${no}`

  return (
    <div>
      {confirmEl}
      <h2 style={{ fontSize: '16px', fontWeight: 800, marginBottom: '8px' }}>미팅 경고</h2>
      <p style={{ fontSize: '12px', color: 'var(--c-sub2)', marginBottom: '10px', lineHeight: 1.6 }}>
        링크 미등록 1회 · 24시간 안 취소 1회 · 노쇼 확정 2회. 최근 90일 합이 3회가 된 때부터 30일 동안 미팅을 신청할 수 없어요.
      </p>
      <form onSubmit={e => { e.preventDefault(); loadWarnings() }} style={{ display: 'flex', gap: '6px', marginBottom: '10px' }}>
        <input value={memberNo} onChange={e => setMemberNo(e.target.value.replace(/\D/g, ''))} placeholder="회원 번호 (비우면 전체)" aria-label="회원 번호" style={{ width: '180px' }} />
        <button type="submit" className="btn btn-outline-dark" style={small}>찾기</button>
      </form>
      {warnings === null ? <div className="loading">불러오는 중</div> : warnings.length === 0 ? (
        <p style={{ fontSize: '13px', color: 'var(--c-sub2)', padding: '12px 0' }}>경고가 없어요.</p>
      ) : (
        <div style={{ overflowX: 'auto' }}>
          <table style={{ width: '100%', fontSize: '12px', borderCollapse: 'collapse' }}>
            <thead>
              <tr style={{ textAlign: 'left', borderBottom: '1px solid rgba(0,0,0,0.08)' }}>
                <th scope="col">회원</th><th scope="col">이유</th><th scope="col">횟수</th><th scope="col">매칭</th><th scope="col">받은 시각</th><th scope="col">90일 누적·제한</th><th scope="col">상태</th>
              </tr>
            </thead>
            <tbody>
              {warnings.map(w => (
                <tr key={w.warningId} style={{ borderBottom: '1px solid rgba(0,0,0,0.08)', opacity: w.canceledDate ? 0.5 : 1 }}>
                  <td>{w.memberName || '-'} <span style={{ color: 'var(--c-sub2)' }}>#{w.memberNo} {w.memberId}</span></td>
                  <td>{warningLabel(w.reason)}</td>
                  <td>{w.count}</td>
                  <td>{w.matchId ? `#${w.matchId}` : '-'}</td>
                  <td>{formatMeetingTime(w.regDate)}</td>
                  <td>{w.memberTotal}회{w.restrictedUntil && <span style={{ fontWeight: 'var(--fw-strong)', color: 'var(--c-text)' }}> · {formatMeetingTime(w.restrictedUntil)}까지 제한</span>}</td>
                  <td>{w.canceledDate
                    ? <span>취소됨 ({formatMeetingTime(w.canceledDate)})</span>
                    : <button type="button" className="btn btn-outline-dark" disabled={busy} style={small} onClick={() => cancel(w)}>경고 취소</button>}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      <h2 style={{ fontSize: '16px', fontWeight: 800, margin: '28px 0 8px' }}>노쇼 신고가 들어온 매칭</h2>
      <p style={{ fontSize: '12px', color: 'var(--c-sub2)', marginBottom: '10px' }}>평소에는 숫자만 보여요. 열어 볼 때마다 열람 기록이 남아요.</p>
      {matches === null ? <div className="loading">불러오는 중</div> : matches.length === 0 ? (
        <p style={{ fontSize: '13px', color: 'var(--c-sub2)', padding: '12px 0' }}>신고가 없어요.</p>
      ) : (
        <ul style={{ listStyle: 'none', padding: 0, margin: 0 }}>
          {matches.map(m => (
            <li key={m.matchId} style={{ display: 'flex', alignItems: 'center', gap: '10px', flexWrap: 'wrap', padding: '10px 0', borderBottom: '1px solid rgba(0,0,0,0.08)', fontSize: '13px' }}>
              <b>#{m.matchId}</b>
              <span>{m.kind === 'DEPT' ? '과팅' : '학팅'} {m.teamSize}:{m.teamSize} · {formatMeetingTime(m.meetAt)}</span>
              <span style={{ color: 'var(--c-sub2)' }}>신고 {m.reports}건 · 신고자 {m.reporters}명 · 대상 {m.targets}명</span>
              {m.confirmed ? <span style={{ fontSize: 'var(--fs-12)', fontWeight: 'var(--fw-strong)', color: 'var(--c-text)' }}>노쇼 확정</span> : <span style={{ fontSize: 'var(--fs-12)', color: 'var(--c-sub2)' }}>확정 안 됨</span>}
              <button type="button" className="btn btn-outline-dark" style={{ ...small, marginLeft: 'auto' }} onClick={() => openMatch(m.matchId)}>열어 보기</button>
            </li>
          ))}
        </ul>
      )}
      {detail && (
        <div role="region" aria-label={`매칭 ${detail.matchId} 상세`} style={{ marginTop: '12px', padding: '12px', background: 'var(--c-shade)', borderRadius: '12px', fontSize: '12px' }}>
          <p style={{ fontWeight: 800, margin: '0 0 6px' }}>매칭 #{detail.matchId} · {detail.status} · {formatMeetingTime(detail.meetAt)}
            <button type="button" className="board-small-btn" onClick={() => setDetail(null)} style={{ marginLeft: '8px' }}>닫기</button></p>
          <p style={{ margin: '0 0 4px' }}>참가자: {detail.members.map(m => `${m.team}팀 ${m.name || '-'}(#${m.memberNo}${m.leader ? ', 대표' : ''})`).join(' / ')}</p>
          <p style={{ margin: '0 0 4px' }}>신고: {detail.reports.map(r => `${nameOf(r.reporterMemberNo)} → ${nameOf(r.targetMemberNo)} (${formatMeetingTime(r.regDate)})`).join(' / ') || '없음'}</p>
          <p style={{ margin: 0 }}>경고: {detail.warnings.map(w => `${w.memberName || w.memberNo} ${warningLabel(w.reason)} ${w.count}회${w.canceledDate ? '(취소됨)' : ''}`).join(' / ') || '없음'}</p>
        </div>
      )}

      <details style={{ marginTop: '24px' }} onToggle={e => { if (e.currentTarget.open && logs === null) adminGetMatchAccessLogs().then(r => setLogs(r.data)).catch(() => setLogs([])) }}>
        <summary style={{ fontSize: '13px', fontWeight: 700, cursor: 'pointer' }}>매칭 열람 기록</summary>
        {logs === null ? <div className="loading">불러오는 중</div> : logs.length === 0 ? <p style={{ fontSize: '12px', color: 'var(--c-sub2)' }}>기록이 없어요.</p> : (
          <ul style={{ fontSize: '12px', lineHeight: 1.8, paddingLeft: '18px' }}>
            {logs.map(l => <li key={l.logId}>{formatMeetingTime(l.regDate)} · 관리자 #{l.adminMemberNo} · 매칭 #{l.matchId}</li>)}
          </ul>
        )}
      </details>
    </div>
  )
}
