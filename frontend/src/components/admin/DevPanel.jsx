import { useEffect, useState } from 'react'
import { devCreateTestMembers, devListTestMembers, devDeleteTestMembers, devTestMemberToken, devMeetingApplications, devExpireMatchLink, devShiftMeetingTime, adminGetSchools } from '../../api/axios'
import { formatMeetingTime } from '../../utils/meeting'
import { switchToTestAccount, testAccountLabel } from '../../utils/devSwitch'
import { useConfirm } from '../ui/ConfirmDialog'

/**
 * dev 전용 도구 (U5-2). GET /features의 devTools가 true일 때만 보임. 운영에는 서버 주소 자체가 없음
 * - 테스트 회원 한 번에 만들기(학교·학과·성별·인원): 학교 인증·생년월일·대표 사진까지 갖춤
 * - "이 계정으로 보기": 관리자 토큰을 잠시 넣어 두고 테스트 계정으로 바꿈. 돌아오기는 상단 띠
 * - 한 번에 지우기
 */
export default function DevPanel({ showToast }) {
  const [confirmEl, confirm] = useConfirm()
  const [open, setOpen] = useState(false)
  const [schools, setSchools] = useState([])
  const [rows, setRows] = useState([{ school: '', department: '', gender: 'MALE', count: 2 }])
  const [members, setMembers] = useState([])
  const [busy, setBusy] = useState(false)

  const refresh = () => devListTestMembers().then(r => { setMembers(r.data); return r.data }).catch(() => [])
  // 테스트 계정이 이미 있으면 펼친 상태로
  useEffect(() => { refresh().then(list => { if (list.length > 0) setOpen(true) }).catch(() => {}) }, [])
  useEffect(() => {
    if (!open) return
    adminGetSchools().then(r => setSchools(r.data.filter(s => s.active))).catch(() => {})
  }, [open])

  const run = async (fn, msg) => {
    setBusy(true)
    try { await fn(); if (msg) showToast(msg); await refresh() } catch (err) { showToast(err.response?.data?.message || '실패했어요') } finally { setBusy(false) }
  }
  const setRow = (i, k, v) => setRows(rs => rs.map((r, j) => j === i ? { ...r, [k]: v } : r))

  const switchTo = async (m) => {
    const { data } = await devTestMemberToken(m.memberNo)
    switchToTestAccount(localStorage, data)
    window.location.href = '/meetings'
  }

  const small = { fontSize: '12px', padding: '0 10px', height: '32px' }
  return (
    <div style={{ border: '1px dashed var(--c-text)', padding: '12px', marginBottom: '16px', background: 'var(--c-shade)', borderRadius: '12px' }}>
      <button type="button" className="btn btn-outline-dark" style={small} onClick={() => setOpen(o => !o)} aria-expanded={open}>
        {open ? 'dev 도구 닫기' : 'dev 도구: 테스트 계정'}
      </button>
      <span style={{ fontSize: 'var(--fs-12)', color: 'var(--c-text)', marginLeft: '8px' }}>로컬(dev)에서만 보여요</span>
      {open && (
        <div style={{ marginTop: '12px', display: 'grid', gap: '8px' }}>
          <datalist id="dev-schools">{schools.map(s => <option key={s.schoolId} value={s.schoolName} />)}</datalist>
          {rows.map((r, i) => (
            <div key={i} style={{ display: 'flex', gap: '6px', flexWrap: 'wrap', alignItems: 'center' }}>
              <input list="dev-schools" placeholder="학교" aria-label="학교" value={r.school} onChange={e => setRow(i, 'school', e.target.value)} style={{ width: '160px' }} />
              <input placeholder="학과 (학팅은 비워도 됨)" aria-label="학과" value={r.department} onChange={e => setRow(i, 'department', e.target.value)} style={{ width: '160px' }} />
              <select aria-label="성별" value={r.gender} onChange={e => setRow(i, 'gender', e.target.value)}>
                <option value="MALE">남</option><option value="FEMALE">여</option>
              </select>
              <input type="number" min={1} max={50} aria-label="인원" value={r.count} onChange={e => setRow(i, 'count', Number(e.target.value))} style={{ width: '64px' }} />
              {rows.length > 1 && <button type="button" className="board-small-btn" onClick={() => setRows(rs => rs.filter((_, j) => j !== i))}>빼기</button>}
            </div>
          ))}
          <div style={{ display: 'flex', gap: '6px', flexWrap: 'wrap' }}>
            <button type="button" className="btn btn-outline-dark" style={small} onClick={() => setRows(rs => [...rs, { ...rs[rs.length - 1] }])}>+ 줄 추가</button>
            <button type="button" className="btn btn-dark" style={small} disabled={busy}
              onClick={async () => (members.length === 0 || (await confirm({ title: `이미 ${members.length}명이 있어요. 더 만들까요?`, confirmLabel: '더 만들기' })))
                && run(async () => { const r = await devCreateTestMembers(rows); showToast(`${r.data.length}명을 만들었어요`) })}>만들기</button>
            <button type="button" className="ui-btn danger-soft sm" style={small} disabled={busy || members.length === 0}
              onClick={async () => (await confirm({ title: `테스트 계정 ${members.length}명과 그 신청·매칭을 모두 지울까요?`, confirmLabel: '모두 지우기', danger: true })) && run(async () => { const r = await devDeleteTestMembers(); showToast(`${r.data.deleted}명을 지웠어요`) })}>모두 지우기</button>
          </div>
          {members.length > 0 && (
            <ul style={{ listStyle: 'none', padding: 0, margin: 0, maxHeight: '240px', overflowY: 'auto', borderTop: '1px solid rgba(0,0,0,0.08)' }}>
              {members.map(m => (
                <li key={m.memberNo} style={{ display: 'flex', gap: '8px', alignItems: 'center', fontSize: '12px', padding: '4px 0', borderBottom: '1px solid rgba(0,0,0,0.08)' }}>
                  <span style={{ flex: 1 }}>{testAccountLabel(m)} <span style={{ color: 'var(--c-sub2)' }}>· {m.schoolName}</span></span>
                  <button type="button" className="board-small-btn" onClick={() => switchTo(m)}>이 계정으로 보기</button>
                </li>
              ))}
            </ul>
          )}
        </div>
      )}
    </div>
  )
}

const APP_LABEL = { WAITING: '짝 찾는 중', MATCHED: '매칭됨', CANCELED: '취소', EXPIRED: '만료' }

// dev 전용: 모임별 개인 신청 목록·매칭 결과 (운영 관리자는 숫자만)
// dev: 미팅 시각 당기기 모드 (U5-4)
const SHIFTS = [
  { mode: 'LATE_CANCEL', label: '12시간 뒤로', help: '지금 취소하면 24시간 안 취소 경고' },
  { mode: 'REPORT_OPEN', label: '1시간 전으로', help: '노쇼 신고 가능 (링크 올린 매칭만)' },
  { mode: 'REPORT_CLOSED', label: '25시간 전으로', help: '노쇼 신고 마감' },
]

export function DevMeetingDetail({ meetingId }) {
  const [d, setD] = useState(null)
  const [error, setError] = useState('')
  const [note, setNote] = useState('')
  const load = () => devMeetingApplications(meetingId).then(r => setD(r.data)).catch(err => setError(err.response?.data?.message || '불러오지 못했어요.'))
  useEffect(() => { load() }, [meetingId])   // eslint-disable-line react-hooks/exhaustive-deps
  // U5-4: 미팅 시각 당기기 (늦은 취소 경고·노쇼 신고 확인용)
  const shift = async (s) => {
    try {
      const { data } = await devShiftMeetingTime(meetingId, s.mode)
      setNote(`모임 시각을 ${data.meetAt.replace('T', ' ').slice(0, 16)}로 바꿨어요 · ${s.help}`)
      load()
    } catch (err) {
      setNote(err.response?.data?.message || '실패했어요')
    }
  }
  // U5-3: 링크 마감 취소 흐름 확인용 (마감을 지금으로 당기고 바로 처리)
  const expire = async (matchId) => {
    if (!(await confirm({ title: `매칭 #${matchId}의 링크 마감을 지금으로 당길까요?`, message: '바로 매칭이 취소되고 대표에게 경고 1회가 쌓여요.', confirmLabel: '당기기', danger: true }))) return
    try {
      const { data } = await devExpireMatchLink(matchId)
      setNote(data.expired ? `#${matchId} 마감 처리됨 (취소·경고·풀 복귀, 메일은 백엔드 로그)` : `#${matchId}는 이미 처리됐어요`)
      load()
    } catch (err) {
      setNote(err.response?.data?.message || '실패했어요')
    }
  }
  if (error) return <p role="alert" style={{ fontSize: '12px', color: 'var(--c-danger)' }}>{error}</p>
  if (!d) return <div className="loading">불러오는 중</div>
  return (
    <div style={{ border: '1px dashed var(--c-text)', padding: '10px', marginBottom: '8px', fontSize: '12px', background: 'var(--c-shade)', borderRadius: '12px' }}>
      {confirmEl}
      {note && <p role="status" style={{ color: 'var(--c-text)', marginBottom: '6px' }}>{note}</p>}
      <p style={{ margin: '0 0 8px', display: 'flex', gap: '6px', flexWrap: 'wrap', alignItems: 'center' }}>
        <span style={{ fontWeight: 700 }}>모임 시각 당기기 (U5-4)</span>
        {SHIFTS.map(s => (
          <button key={s.mode} type="button" className="board-small-btn" title={s.help} onClick={() => shift(s)}>{s.label}</button>
        ))}
      </p>
      <p style={{ fontWeight: 700, marginBottom: '6px' }}>매칭 {d.matches.length}개</p>
      {d.matches.map(mt => (
        <p key={mt.matchId} style={{ margin: '0 0 4px' }}>
          #{mt.matchId} [{mt.status}] {mt.teamAKey}: {mt.teamA.join(', ')} ↔ {mt.teamBKey}: {mt.teamB.join(', ')} · 링크 마감 {formatMeetingTime(mt.linkDeadline)}
          {mt.status === 'PENDING_LINK' && (
            <button type="button" className="board-small-btn" onClick={() => expire(mt.matchId)} style={{ marginLeft: '8px' }}>링크 마감을 지금으로 당기기</button>
          )}
        </p>
      ))}
      <p style={{ fontWeight: 700, margin: '10px 0 6px' }}>신청 {d.applications.length}건</p>
      {/* 좁은 화면에서는 표만 가로로 밀어서 봄 (2026-12-16) */}
      <div style={{ overflowX: 'auto', WebkitOverflowScrolling: 'touch' }} tabIndex={0} role="region" aria-label="신청 목록 표">
      <table style={{ width: '100%', minWidth: '520px', borderCollapse: 'collapse', whiteSpace: 'nowrap' }}>
        <thead><tr style={{ textAlign: 'left', color: 'var(--c-sub2)' }}><th>#</th><th>이름</th><th>성별</th><th>과·학교</th><th>상태</th><th>신청</th><th>매칭</th></tr></thead>
        <tbody>
          {d.applications.map(a => (
            <tr key={a.applicationId} style={{ borderTop: '1px solid rgba(0,0,0,0.08)' }}>
              <td>{a.applicationId}</td><td>{a.name}</td><td>{a.gender === 'MALE' ? '남' : '여'}</td><td>{a.department || a.schoolId}</td>
              <td>{APP_LABEL[a.status]}{a.cancelReason ? ` (${a.cancelReason})` : ''}</td><td>{formatMeetingTime(a.applyDate)}</td><td>{a.matchId || ''}</td>
            </tr>
          ))}
        </tbody>
      </table>
      </div>
    </div>
  )
}
