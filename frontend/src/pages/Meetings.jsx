import { useEffect, useState } from 'react'
import { Link, useLocation, useNavigate, useSearchParams } from 'react-router-dom'
import { getMeetings, getMyMeetings, cancelMeetingApplication } from '../api/axios'
import { formatMeetingTime, parseServerTime } from '../utils/meeting'
import ApplySheet from '../components/meeting/ApplySheet'
import MeetingCard from '../components/meeting/MeetingCard'
import { CLASS_HINT } from '../components/meeting/ClassBadge'
import ProgressSteps from '../components/meeting/ProgressSteps'
import LeaderLinkBanner from '../components/meeting/LeaderLinkBanner'
import RestrictionNotice from '../components/meeting/RestrictionNotice'
import { useAuth } from '../contexts/AuthContext'

const KINDS = [
  { key: 'DEPT', label: '과팅', description: '우리 학교 다른 학과 사람들과 2:2·3:3·4:4로 만나요. 혼자 신청하면 같은 과 사람들끼리 한 팀이 되고, 다른 과 팀과 바로 이어져요.' },
  { key: 'SCHOOL', label: '학팅', description: '우리 학교와 다른 학교가 팀으로 만나요. 혼자 신청하면 같은 학교 사람들끼리 한 팀이 되고, 상대 학교 팀과 바로 이어져요.' },
]

/**
 * 미팅 탭 (SPEC 9). 안에서 과팅 / 학팅, 고른 종류는 주소(?kind=SCHOOL)에 남김
 * U5-1: 우리 학교 모집 중 모임 목록. 신청·매칭은 U5-2
 * 마감 카운트다운은 목록 응답의 서버 시각(now) 기준: 휴대폰 시계가 틀려도 맞게 (받을 때 차이를 기억해 두고 30초마다 다시 계산)
 */
export default function Meetings() {
  const [params, setParams] = useSearchParams()
  const kind = KINDS.find(k => k.key === params.get('kind')) || KINDS[0]
  const [meetings, setMeetings] = useState(null)
  const [error, setError] = useState('')
  const [offset, setOffset] = useState(0)            // 서버 시각 - 휴대폰 시각 (ms)
  const [nowMs, setNowMs] = useState(Date.now())
  const [mine, setMine] = useState([])                // 내 신청 (최근 2주, U5-2)
  const [applying, setApplying] = useState(null)      // 신청 창을 연 모임
  const [toast, setToast] = useState('')
  const [reload, setReload] = useState(0)
  const [restriction, setRestriction] = useState(null)  // 내 경고·신청 제한 (U5-4)
  const location = useLocation()
  const navigate = useNavigate()

  // 매칭 결과 화면에서 미팅을 취소하고 돌아오면 안내 한 번 (U5-4)
  useEffect(() => {
    const msg = location.state?.toast
    if (!msg) return
    setToast(msg)
    const t = setTimeout(() => setToast(''), 3000)
    navigate(location.pathname + location.search, { replace: true, state: null })
    return () => clearTimeout(t)
  }, [location.state])   // eslint-disable-line react-hooks/exhaustive-deps
  const { member } = useAuth()

  useEffect(() => {
    getMyMeetings().then(r => setMine(r.data)).catch(() => setMine([]))
  }, [reload])

  useEffect(() => {
    setMeetings(null)
    setError('')
    getMeetings(kind.key).then(r => {
      const diff = parseServerTime(r.data.now).getTime() - Date.now()
      setOffset(diff)
      setNowMs(Date.now() + diff)
      setMeetings(r.data.meetings)
      setRestriction(r.data.restriction || null)
    }).catch(err => { setMeetings([]); setError(err.response?.data?.message || '모임을 불러오지 못했어요.') })
  }, [kind.key, reload])

  useEffect(() => {
    const t = setInterval(() => setNowMs(Date.now() + offset), 30000)
    return () => clearInterval(t)
  }, [offset])

  return (
    <div className="page">
      <div className="container" style={{ padding: '20px 20px 48px', maxWidth: '640px' }}>
        <div className="board-type-chips" role="tablist" aria-label="미팅 종류" style={{ marginBottom: '20px' }}>
          {KINDS.map(k => (
            <button key={k.key} type="button" role="tab" aria-selected={k.key === kind.key} aria-pressed={k.key === kind.key}
              onClick={() => setParams(k.key === 'DEPT' ? {} : { kind: k.key }, { replace: true })} style={{ minHeight: '44px', padding: '0 20px' }}>
              {k.label}
            </button>
          ))}
        </div>
        <p style={{ fontSize: '14px', color: '#5a5a5a', lineHeight: 1.7, marginBottom: '6px' }}>{kind.description}</p>
        <p style={{ fontSize: '12px', color: '#a0a0a0', lineHeight: 1.7, marginBottom: '24px' }}>만 19세 이상, 한 주에 미팅 하나만 신청할 수 있어요. 매칭되면 대표가 올린 오픈채팅방에서 만나요.</p>

        <LeaderLinkBanner mine={mine} />
        <RestrictionNotice restriction={restriction} />
        <MyApplications mine={mine} />

        {meetings === null ? (
          <div className="loading">불러오는 중</div>
        ) : error ? (
          <p role="alert" style={{ fontSize: '14px', color: '#c8102e' }}>{error}</p>
        ) : meetings.length === 0 ? (
          <EmptyState kindLabel={kind.label} />
        ) : (
          <>
          {meetings.some(m => m.classAtMeeting === true || m.classAtMeeting === false) && (
            <p className="class-hint" style={{ fontSize: '12px', color: '#5a5a5a', lineHeight: 1.6, margin: '0 0 10px' }}>{CLASS_HINT}</p>
          )}
          <ul style={{ listStyle: 'none', padding: 0, margin: 0, display: 'grid', gap: '12px' }}>
            {meetings.map(m => (
              <MeetingCard key={m.meetingId} meeting={m} nowMs={nowMs} mine={mine.find(a => a.meeting.meetingId === m.meetingId)}
                weekTaken={mine.some(a => a.meeting.meetingId !== m.meetingId && ['WAITING', 'MATCHED'].includes(a.status) && sameWeek(a.meeting.meetAt, m.meetAt))}
                canApply={member?.schoolVerified} onApply={() => setApplying(m)} />
            ))}
          </ul>
          </>
        )}
      </div>
      {applying && (
        <ApplySheet meeting={applying} onClose={() => setApplying(null)}
          onDone={(msg) => { setApplying(null); setReload(n => n + 1); if (msg) { setToast(msg); setTimeout(() => setToast(''), 3000) } }} />
      )}
      {toast && <div className="toast">{toast}</div>}
    </div>
  )
}

// 모집 중인 모임이 없을 때: 직접 그린 달력 + 커피잔 두 개
function EmptyState({ kindLabel }) {
  return (
    <div style={{ padding: '24px 0', textAlign: 'center' }}>
      <svg width="160" height="120" viewBox="0 0 160 120" role="img" aria-label="월요일에 표시된 달력과 커피잔 두 개" style={{ marginBottom: '16px' }}>
        <rect x="20" y="16" width="84" height="76" fill="#fff" stroke="#0a0a0a" strokeWidth="2" />
        <rect x="20" y="16" width="84" height="18" fill="#0a0a0a" />
        <path d="M38 10v12M86 10v12" stroke="#0a0a0a" strokeWidth="2" strokeLinecap="round" />
        {[0, 1, 2, 3].map(r => [0, 1, 2, 3, 4].map(c => (
          <rect key={`${r}-${c}`} x={27 + c * 15} y={41 + r * 12} width="10" height="7"
            fill={r === 1 && c === 0 ? '#c8102e' : '#e0e0e0'} />
        )))}
        <path d="M108 78h22v14a8 8 0 0 1-8 8h-6a8 8 0 0 1-8-8z" fill="#fff1dc" stroke="#0a0a0a" strokeWidth="2" />
        <path d="M130 82h4a4 4 0 0 1 0 8h-4" fill="none" stroke="#0a0a0a" strokeWidth="2" />
        <path d="M80 92h20v12a7 7 0 0 1-7 7h-6a7 7 0 0 1-7-7z" fill="#fff" stroke="#0a0a0a" strokeWidth="2" />
        <path d="M115 72c0-4 4-4 4-8M123 72c0-4 4-4 4-8" fill="none" stroke="#a0a0a0" strokeWidth="1.5" strokeLinecap="round" />
      </svg>
      <p style={{ fontSize: '15px', fontWeight: 700, marginBottom: '6px' }}>지금 모집 중인 {kindLabel}이 없어요</p>
      <p style={{ fontSize: '13px', color: '#5a5a5a', lineHeight: 1.6, marginBottom: '20px' }}>새 미팅은 매주 월요일에 열려요.<br />시간표를 넣어 두면 모임 시각에 수업이 있는지 알려 드려요.</p>
      <Link to="/timetable" className="btn btn-outline-dark" style={{ fontSize: '13px' }}>시간표 넣어 두기</Link>
    </div>
  )
}


// 같은 주(월~일)인지: 한 주에 하나만 신청 (서버도 막음)
function weekStart(t) {
  const d = parseServerTime(t)
  const day = (d.getDay() + 6) % 7
  return new Date(d.getFullYear(), d.getMonth(), d.getDate() - day).getTime()
}
function sameWeek(a, b) {
  return weekStart(a) === weekStart(b)
}

// 내 신청: 진행 단계(취소·만료면 이유 한 줄)
function MyApplications({ mine }) {
  if (!mine.length) return null
  return (
    <section aria-labelledby="my-apps" style={{ marginBottom: '24px' }}>
      <h2 id="my-apps" style={{ fontSize: '14px', fontWeight: 800, marginBottom: '10px' }}>내 신청</h2>
      <ul style={{ listStyle: 'none', padding: 0, margin: 0, display: 'grid', gap: '8px' }}>
        {mine.map(a => (
          <li key={a.applicationId} style={{ padding: '12px', background: '#f5f5f5' }}>
            <p style={{ fontSize: '13px', fontWeight: 700, marginBottom: '8px' }}>
              {a.meeting.teamSize}:{a.meeting.teamSize} {a.meeting.kind === 'DEPT' ? '과팅' : '학팅'} · {formatMeetingTime(a.meeting.meetAt)}
            </p>
            <ProgressSteps step={a.step} cancelReason={a.cancelReason} />
            {a.status === 'WAITING' && <CancelButton applicationId={a.applicationId} />}
            {a.matchId && <Link to={`/meetings/matches/${a.matchId}`} style={{ display: 'inline-block', fontSize: '12px', fontWeight: 700, marginTop: '8px' }}>매칭 결과 보기 →</Link>}
          </li>
        ))}
      </ul>
    </section>
  )
}

function CancelButton({ applicationId }) {
  const [busy, setBusy] = useState(false)
  const cancel = async () => {
    if (!window.confirm('신청을 취소할까요? 같은 주 다른 미팅에 다시 신청할 수 있어요.')) return
    setBusy(true)
    try {
      await cancelMeetingApplication(applicationId)
      window.location.reload()
    } catch (err) {
      alert(err.response?.data?.message || '취소하지 못했어요.')
      setBusy(false)
    }
  }
  return <button type="button" className="board-small-btn" disabled={busy} onClick={cancel} style={{ marginTop: '8px', minHeight: '36px' }}>신청 취소</button>
}
