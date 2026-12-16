import { useEffect, useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { getMeetings, getMyMeetings, cancelMeetingApplication } from '../api/axios'
import { formatMeetingTime, parseServerTime } from '../utils/meeting'
import ApplySheet from '../components/meeting/ApplySheet'
import MeetingCard from '../components/meeting/MeetingCard'
import { CLASS_HINT } from '../components/meeting/ClassBadge'
import ProgressSteps, { STEPS } from '../components/meeting/ProgressSteps'
import Segmented from '../components/ui/Segmented'
import Toast, { useToast } from '../components/ui/Toast'
import LeaderLinkBanner from '../components/meeting/LeaderLinkBanner'
import RestrictionNotice from '../components/meeting/RestrictionNotice'
import { useAuth } from '../contexts/AuthContext'
import { useConfirm } from '../components/ui/ConfirmDialog'
import AdminSchoolSelect from '../components/AdminSchoolSelect'
import { useAdminSchools, useAdminViewSchool } from '../utils/adminView'

const KINDS = [
  { key: 'DEPT', label: '과팅', description: '우리 학교 다른 학과 사람들과 2:2·3:3·4:4로 만나요. 혼자 신청하면 같은 과 사람들끼리 한 팀이 되고, 다른 과 팀과 바로 이어져요.' },
  { key: 'SCHOOL', label: '학팅', description: '우리 학교와 다른 학교가 팀으로 만나요. 혼자 신청하면 같은 학교 사람들끼리 한 팀이 되고, 상대 학교 팀과 바로 이어져요.' },
]

/**
 * 미팅 탭 (SPEC 9). 안에서 과팅 / 학팅, 고른 종류는 주소(?kind=SCHOOL)에 남김
 * U5-1: 우리 학교 모집 중 모임 목록. 신청·매칭은 U5-2
 * 마감 카운트다운은 목록 응답의 서버 시각(now) 기준: 휴대폰 시계가 틀려도 맞게 (받을 때 차이를 기억해 두고 30초마다 다시 계산)
 * 관리자(2026-12-16): 위에서 "볼 학교"를 고르면 그 학교 모집 중 모임을 보기만(신청 버튼·내 신청 없음). 홈·게시판과 같은 저장값
 * 2026-12-15 B안 흑백 시안: 과팅/학팅 세그먼트 → 설명 한 줄 → 내 신청 카드(단계 막대·신청 취소) → "모집 중인 모임" 머리 + 공강 안내 점 → 모임 카드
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
  const [toast, showToast] = useToast()
  const [reload, setReload] = useState(0)
  const [restriction, setRestriction] = useState(null)  // 내 경고·신청 제한 (U5-4)

  // 매칭 결과 화면에서 미팅을 취소하고 돌아올 때의 안내(state.toast)는 Navbar가 한 번 보여줌 (2026-12-16, 두 곳에서 겹쳐 뜨던 것 정리)
  const { member, isAdmin } = useAuth()
  const [viewSchoolId] = useAdminViewSchool(isAdmin)
  const schools = useAdminSchools(isAdmin)
  const schoolId = isAdmin && schools.some(s => s.schoolId === viewSchoolId) ? viewSchoolId : null   // 목록에 있는(사용 중인) 학교만
  const needsSchoolPick = isAdmin && !schoolId

  useEffect(() => {
    if (isAdmin) return                                // 관리자는 신청이 없음
    getMyMeetings().then(r => setMine(r.data)).catch(() => setMine([]))
  }, [reload, isAdmin])

  useEffect(() => {
    setMeetings(null)
    setError('')
    if (needsSchoolPick) return
    getMeetings(kind.key, schoolId).then(r => {
      const diff = parseServerTime(r.data.now).getTime() - Date.now()
      setOffset(diff)
      setNowMs(Date.now() + diff)
      setMeetings(r.data.meetings)
      setRestriction(r.data.restriction || null)
    }).catch(err => { setMeetings([]); setError(err.response?.data?.message || '모임을 불러오지 못했어요.') })
  }, [kind.key, reload, schoolId, needsSchoolPick])

  useEffect(() => {
    const t = setInterval(() => setNowMs(Date.now() + offset), 30000)
    return () => clearInterval(t)
  }, [offset])

  return (
    <div className="page">
      <div className="container meetings-page">
        <Segmented label="모임 종류" items={KINDS} value={kind.key} onChange={k => setParams(k === 'DEPT' ? {} : { kind: k }, { replace: true })} />
        <p className="meetings-desc">{kind.description} 매칭되면 대표가 올린 오픈채팅방에서 만나요.</p>

        {isAdmin && (
          <div className="form-group meetings-admin-school" style={{ margin: 0 }}>
            <AdminSchoolSelect id="meetings-admin-school" />
            <p className="ui-meta" style={{ margin: '6px 0 0' }}>관리자 보기 · 신청은 할 수 없어요</p>
          </div>
        )}

        <LeaderLinkBanner mine={mine} />
        <RestrictionNotice restriction={restriction} />
        <MyApplications mine={mine} />

        <div className="ui-section-head meetings-head">
          <h2>모집 중인 모임</h2>
          <span className="ui-meta">만 19세 이상 · 한 주에 하나</span>
        </div>

        {needsSchoolPick ? (
          <p className="ui-meta" style={{ padding: '24px 4px' }}>볼 학교를 골라 주세요.</p>
        ) : meetings === null ? (
          <div className="loading">불러오는 중</div>
        ) : error ? (
          <p role="alert" className="ui-error">{error}</p>
        ) : meetings.length === 0 ? (
          <EmptyState kindLabel={kind.label} />
        ) : (
          <>
          {meetings.some(m => m.classAtMeeting === true || m.classAtMeeting === false) && (
            <p className="class-hint"><span className="class-hint-dot" aria-hidden="true" />{CLASS_HINT}</p>
          )}
          <ul className="meetings-list">
            {meetings.map(m => (
              <MeetingCard key={m.meetingId} meeting={m} nowMs={nowMs} mine={mine.find(a => a.meeting.meetingId === m.meetingId)}
                weekTaken={mine.some(a => a.meeting.meetingId !== m.meetingId && ['WAITING', 'MATCHED'].includes(a.status) && sameWeek(a.meeting.meetAt, m.meetAt))}
                canApply={member?.schoolVerified} onApply={() => setApplying(m)} viewOnly={isAdmin} />
            ))}
          </ul>
          </>
        )}
      </div>
      {applying && (
        <ApplySheet meeting={applying} onClose={() => setApplying(null)}
          onDone={(msg) => { setApplying(null); setReload(n => n + 1); if (msg) showToast(msg) }} />
      )}
      <Toast message={toast} />
    </div>
  )
}

// 모집 중인 모임이 없을 때: 직접 그린 달력 + 컵 두 개 (흑백, 2026-12-15)
function EmptyState({ kindLabel }) {
  return (
    <div className="ui-card meetings-empty">
      <svg width="160" height="120" viewBox="0 0 160 120" role="img" aria-label="월요일에 표시된 달력과 커피잔 두 개" style={{ marginBottom: '16px' }}>
        <rect x="20" y="16" width="84" height="76" fill="#fff" stroke="#111111" strokeWidth="2" />
        <rect x="20" y="16" width="84" height="18" fill="#111111" />
        <path d="M38 10v12M86 10v12" stroke="#111111" strokeWidth="2" strokeLinecap="round" />
        {[0, 1, 2, 3].map(r => [0, 1, 2, 3, 4].map(c => (
          <rect key={`${r}-${c}`} x={27 + c * 15} y={41 + r * 12} width="10" height="7"
            fill={r === 1 && c === 0 ? '#111111' : '#E5E8EB'} />
        )))}
        <path d="M108 78h22v14a8 8 0 0 1-8 8h-6a8 8 0 0 1-8-8z" fill="#E5E8EB" stroke="#111111" strokeWidth="2" />
        <path d="M130 82h4a4 4 0 0 1 0 8h-4" fill="none" stroke="#111111" strokeWidth="2" />
        <path d="M80 92h20v12a7 7 0 0 1-7 7h-6a7 7 0 0 1-7-7z" fill="#fff" stroke="#111111" strokeWidth="2" />
        <path d="M115 72c0-4 4-4 4-8M123 72c0-4 4-4 4-8" fill="none" stroke="#8E8E93" strokeWidth="1.5" strokeLinecap="round" />
      </svg>
      <p style={{ fontSize: 'var(--fs-16)', fontWeight: 'var(--fw-title)', margin: '0 0 6px' }}>지금 모집 중인 {kindLabel}이 없어요</p>
      <p className="ui-meta" style={{ lineHeight: 1.6, margin: '0 0 20px' }}>새 모임은 매주 월요일에 열려요.<br />시간표를 넣어 두면 모임 시각에 수업이 있는지 알려 드려요.</p>
      <Link to="/timetable" className="ui-btn soft">시간표 넣어 두기</Link>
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

// 내 신청 (시안): 유리 카드마다 "내 신청" + 지금 단계 / 형태 · 시각 / 단계 막대(취소·만료면 이유 한 줄) / 신청 취소·매칭 결과
function MyApplications({ mine }) {
  if (!mine.length) return null
  return (
    <section aria-labelledby="my-apps">
      <h2 id="my-apps" className="sr-only">내 신청</h2>
      <ul className="meetings-list">
        {mine.map(a => (
          <li key={a.applicationId} className="ui-card my-app">
            <div className="my-app-head" aria-hidden="true">
              <span>내 신청</span>
              <b>{a.step ? STEPS[a.step - 1] : '끝남'}</b>
            </div>
            <p className="my-app-title">
              {a.meeting.kind === 'DEPT' ? '과팅' : '학팅'} {a.meeting.teamSize}:{a.meeting.teamSize} · {formatMeetingTime(a.meeting.meetAt)}
            </p>
            <ProgressSteps step={a.step} cancelReason={a.cancelReason} />
            {a.status === 'WAITING' && <CancelButton applicationId={a.applicationId} />}
            {a.matchId && <Link to={`/meetings/matches/${a.matchId}`} className="ui-btn primary">매칭 결과 보기</Link>}
          </li>
        ))}
      </ul>
    </section>
  )
}

function CancelButton({ applicationId }) {
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [confirmEl, confirm] = useConfirm()
  const cancel = async () => {
    if (!(await confirm({ title: '신청을 취소할까요?', message: '같은 주 다른 모임에 다시 신청할 수 있어요.', confirmLabel: '신청 취소', cancelLabel: '그대로 두기' }))) return
    setBusy(true)
    setError('')
    try {
      await cancelMeetingApplication(applicationId)
      window.location.reload()
    } catch (err) {
      setError(err.response?.data?.message || '취소하지 못했어요.')   // 2026-12-16 alert 대신 버튼 아래 글자
      setBusy(false)
    }
  }
  return (
    <>
      {confirmEl}
      <button type="button" className="ui-btn soft" disabled={busy} onClick={cancel}>신청 취소</button>
      {error && <p role="alert" className="ui-error" style={{ margin: 0, flexBasis: '100%' }}>{error}</p>}
    </>
  )
}
