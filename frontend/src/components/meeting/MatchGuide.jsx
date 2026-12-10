import { useEffect, useState } from 'react'
import { useLocation, useNavigate } from 'react-router-dom'
import { getMyMeetings, ackMatchLeader } from '../../api/axios'
import { useAuth } from '../../contexts/AuthContext'
import { formatMeetingTime, parseServerTime, pickMatchGuide, remainText } from '../../utils/meeting'

const SEEN_KEY = (matchId) => `matchGuideSeen:${matchId}`
const seen = (matchId) => { try { return localStorage.getItem(SEEN_KEY(matchId)) === '1' } catch { return false } }

/**
 * 매칭 안내 창 (U5-3, SPEC 9-5-1). 사이트 어느 화면이든 들어오면 한 번 (모바일은 아래에서 올라오는 큰 창)
 * - 대표: 할 일·마감·경고 규칙 → "위 내용을 확인했어요" 체크 후 확인 → 서버에 확인 시각 기록 (확인 전까지 매번)
 * - 대표 아닌 사람: 매칭 직후 한 번 → 이 브라우저에만 "봤음" 기록 (서버 기록 없음)
 */
export default function MatchGuide({ mine }) {
  const { member } = useAuth()
  const location = useLocation()
  const [guide, setGuide] = useState(null)
  const active = !!member && member.schoolVerified && member.role !== 'ROLE_ADMIN'

  // 홈(/)은 GET /home 응답의 내 미팅을 mine으로 넘겨 직접 그림 → 앱 전체 안내 창은 홈에서 /meetings/my를 다시 부르지 않음 (U6)
  const fromHome = mine !== undefined
  const skip = !fromHome && location.pathname === '/'

  useEffect(() => {
    if (!fromHome) return
    setGuide(active ? pickMatchGuide(mine, seen) : null)
  }, [fromHome, active, mine])

  useEffect(() => {
    if (fromHome) return
    if (!active || skip) { setGuide(null); return }
    let alive = true
    getMyMeetings().then(r => { if (alive) setGuide(pickMatchGuide(r.data, seen)) }).catch(() => {})
    return () => { alive = false }
  }, [active, skip, fromHome, location.pathname])

  if (!guide) return null
  return guide.kind === 'leader'
    ? <LeaderGuide a={guide.application} onDone={() => setGuide(null)} />
    : <MemberGuide a={guide.application} onDone={() => { try { localStorage.setItem(SEEN_KEY(guide.application.matchId), '1') } catch { /* 무시 */ } setGuide(null) }} />
}

function useNow() {
  const [now, setNow] = useState(Date.now())
  useEffect(() => { const t = setInterval(() => setNow(Date.now()), 30000); return () => clearInterval(t) }, [])
  return now
}

function LeaderGuide({ a, onDone }) {
  const navigate = useNavigate()
  const now = useNow()
  const [checked, setChecked] = useState(false)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const remain = remainText(a.linkDeadline, now)
  const deadline = parseServerTime(a.linkDeadline)

  const confirm = async (go) => {
    setBusy(true)
    setError('')
    try {
      await ackMatchLeader(a.matchId)
      onDone()
      if (go) navigate(`/meetings/matches/${a.matchId}#open-chat`)
    } catch (err) {
      setError(err.response?.data?.message || '확인을 저장하지 못했어요. 다시 눌러 주세요.')
      setBusy(false)
    }
  }

  return (
    <div className="modal-overlay tt-sheet-overlay" style={{ zIndex: 1100 }}>
      <div className="modal tt-sheet" role="dialog" aria-modal="true" aria-labelledby="leader-guide-title" style={{ maxWidth: '520px' }}>
        <p style={{ fontSize: '11px', fontWeight: 800, letterSpacing: '2px', color: '#c8102e', marginBottom: '8px' }}>미팅 대표 안내</p>
        <h2 id="leader-guide-title" style={{ fontSize: '22px', fontWeight: 800, lineHeight: 1.35, marginBottom: '6px' }}>당신이 이번 미팅의 대표예요</h2>
        <p style={{ fontSize: '13px', color: '#5a5a5a', marginBottom: '18px' }}>
          {a.meeting.teamSize}:{a.meeting.teamSize} {a.meeting.kind === 'DEPT' ? '과팅' : '학팅'} · {formatMeetingTime(a.meeting.meetAt)}에 만나요. 두 팀 중 가장 먼저 신청해서 대표가 됐어요.
        </p>

        <div style={{ background: '#0a0a0a', color: '#fff', padding: '16px', marginBottom: '18px' }}>
          <p style={{ fontSize: '12px', opacity: 0.7, marginBottom: '4px' }}>오픈채팅 링크 마감</p>
          <p style={{ fontSize: '24px', fontWeight: 800, letterSpacing: '-0.5px' }}>
            <time dateTime={a.linkDeadline}>{formatMeetingTime(a.linkDeadline)}</time>
          </p>
          <p style={{ fontSize: '14px', fontWeight: 700, color: '#ffb3b3', marginTop: '4px' }} aria-live="polite">
            {remain ? `마감까지 ${remain}` : '마감 시각이 지났어요'}
          </p>
        </div>

        <h3 style={{ fontSize: '14px', fontWeight: 800, marginBottom: '8px' }}>해야 할 일</h3>
        <ol style={{ paddingLeft: '20px', margin: '0 0 18px', fontSize: '14px', lineHeight: 1.8 }}>
          <li>카카오톡에서 <b>오픈채팅방</b>을 만들어요 (그룹 채팅)</li>
          <li>매칭 결과 화면에 <b>오픈채팅 링크</b>를 올려요 (https://open.kakao.com/…)</li>
          <li>만날 <b>카페</b>를 골라요 (추천 3곳 또는 검색)</li>
        </ol>

        <div role="note" style={{ border: '1px solid #c8102e', background: '#fff1f1', padding: '12px', fontSize: '13px', lineHeight: 1.7, marginBottom: '18px' }}>
          <p style={{ margin: 0 }}><b>{deadline.getMonth() + 1}월 {deadline.getDate()}일 {String(deadline.getHours()).padStart(2, '0')}:{String(deadline.getMinutes()).padStart(2, '0')}까지 링크를 안 올리면 매칭이 취소되고 경고 1회가 쌓여요.</b> 다른 사람들은 다시 짝 찾기로 돌아가요.</p>
          <p style={{ margin: '6px 0 0' }}>90일 안에 경고가 3회 쌓이면 30일 동안 미팅을 신청할 수 없어요.</p>
        </div>

        <label style={{ display: 'flex', alignItems: 'center', gap: '10px', fontSize: '14px', fontWeight: 700, padding: '10px 0', cursor: 'pointer' }}>
          <input type="checkbox" checked={checked} onChange={e => setChecked(e.target.checked)} style={{ width: '20px', height: '20px' }} />
          위 내용을 확인했어요
        </label>
        {error && <p role="alert" style={{ fontSize: '13px', color: '#c8102e', margin: '4px 0 8px' }}>{error}</p>}
        <div style={{ display: 'flex', gap: '8px', justifyContent: 'flex-end', flexWrap: 'wrap', marginTop: '8px' }}>
          <button type="button" className="btn btn-outline-dark" style={{ fontSize: '13px', minHeight: '44px' }} disabled={!checked || busy} onClick={() => confirm(false)}>확인</button>
          <button type="button" className="btn btn-dark" style={{ fontSize: '13px', minHeight: '44px' }} disabled={!checked || busy} onClick={() => confirm(true)}>확인하고 지금 링크 올리기</button>
        </div>
        {!checked && <p style={{ fontSize: '11px', color: '#a0a0a0', textAlign: 'right', marginTop: '6px' }}>체크해야 닫을 수 있어요</p>}
      </div>
    </div>
  )
}

function MemberGuide({ a, onDone }) {
  const navigate = useNavigate()
  return (
    <div className="modal-overlay tt-sheet-overlay" style={{ zIndex: 1100 }}>
      <div className="modal tt-sheet" role="dialog" aria-modal="true" aria-labelledby="member-guide-title" style={{ maxWidth: '480px' }}>
        <h2 id="member-guide-title" style={{ fontSize: '22px', fontWeight: 800, marginBottom: '6px' }}>매칭됐어요!</h2>
        <p style={{ fontSize: '13px', color: '#5a5a5a', marginBottom: '16px' }}>
          {a.meeting.teamSize}:{a.meeting.teamSize} {a.meeting.kind === 'DEPT' ? '과팅' : '학팅'} · {formatMeetingTime(a.meeting.meetAt)}에 만나요
        </p>
        <p style={{ fontSize: '15px', lineHeight: 1.7, marginBottom: '14px' }}>
          {a.matchStatus === 'CONFIRMED'
            ? <>대표 <b>{a.leaderName}</b>님이 오픈채팅 링크를 올렸어요. 매칭 결과에서 들어가 보세요.</>
            : <>대표 <b>{a.leaderName}</b>님이 오픈채팅 링크를 올리면 메일로 알려 드릴게요.</>}
        </p>
        <ul style={{ paddingLeft: '18px', margin: '0 0 18px', fontSize: '13px', lineHeight: 1.8, color: '#333' }}>
          {a.matchStatus !== 'CONFIRMED' && <li>대표가 {formatMeetingTime(a.linkDeadline)}까지 링크를 안 올리면 이 매칭은 취소되고, 회원님은 다시 짝 찾기로 돌아가요.</li>}
          <li>모임 24시간 전 이후에 내가 취소하면 경고 1회가 쌓여요.</li>
        </ul>
        <div style={{ display: 'flex', gap: '8px', justifyContent: 'flex-end' }}>
          <button type="button" className="btn btn-outline-dark" style={{ fontSize: '13px', minHeight: '44px' }} onClick={onDone}>확인</button>
          <button type="button" className="btn btn-dark" style={{ fontSize: '13px', minHeight: '44px' }} onClick={() => { onDone(); navigate(`/meetings/matches/${a.matchId}`) }}>매칭 결과 보기</button>
        </div>
      </div>
    </div>
  )
}
