import { useCallback, useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { getHome } from '../api/axios'
import { saveAdminViewSchoolId, useAdminViewSchool } from '../utils/adminView'
import AdminSchoolSelect from '../components/AdminSchoolSelect'
import { useAuth } from '../contexts/AuthContext'
import Icon from '../components/Icon'
import LeaderLinkBanner from '../components/meeting/LeaderLinkBanner'
import MatchGuide from '../components/meeting/MatchGuide'
import ClassBadge from '../components/meeting/ClassBadge'
import { STEPS } from '../components/meeting/ProgressSteps'
import MiniWeekGrid from '../components/home/MiniWeekGrid'
import { BOARD_TYPES, boardTypeLabel } from '../utils/board'
import { dateBlock, deadlineLabel, formatMeetingTime, parseServerTime } from '../utils/meeting'
import { activeMeetings, classNowNext, durationText, endsInText, freeGaps, freeMeetingCount, hasNew, hm, nextClassLine, previewEmpty, startsInShort } from '../utils/home'

const DAY_NAMES = ['월', '화', '수', '목', '금', '토', '일']

/**
 * 홈 (U6, SPEC 10). GET /home 한 번 (섹션마다 { data, error }, 실패한 섹션만 "불러오지 못했어요")
 * 2026-12-15 B안 흑백·투명 유리 시안(docs/DESIGN_SPEC.md) 기준. 학교 앞 글자 배지 없음
 * 모바일(1023px 이하, 769~1023은 가운데 720 한 단): 대표 링크 띠 → 제한 띠 → 프로필 줄 → 스와이프 카드(검은 유리 지금·다음 수업 /
 *   학교 이름·검색·프로필은 위쪽 바(Navbar)가 맡음 (홈 제목 h1은 769px 이상에서만 보임)
 *   오늘의 수업 / 내 미팅 작은 카드) → 바로가기 → 모집 중 미팅(작은 카드 2열) → 우리 학교 게시판 → 인기글
 * PC(1024px 이상) 2단 카드: 왼쪽 = 오늘의 시간표(압축 주간표 + 다음 수업 한 줄) / 모집 중 미팅 4열 / 게시판 2×2,
 *   오른쪽 = 프로필(프로필·학점 계산 버튼) / 내 미팅(신청이 없어도 항상, 관리자는 없음) / 오늘의 공강 / 인기글. 바로가기 줄은 없음(위쪽 메뉴·프로필 카드가 대신)
 * - 모바일·PC에서 모양이 다른 곳만 두 벌(home-mobile-only / home-pc-only, index.css), 데이터는 같은 응답
 * - 내 미팅은 /home 응답으로 링크 띠·매칭 안내 창에 넘김 (홈에서 /meetings/my를 부르지 않음)
 * - 관리자(학교 없음): 같은 화면. 본인 프로필·본인 시간표·전체 게시판 인기글, 학교 섹션(내 미팅·모집 중 미팅·게시판 미리보기)은 응답이 null → 숨김
 *   제목은 "UNIV3 관리자", 관리자 탭은 메뉴에 있음
 */
export default function Home() {
  const [home, setHome] = useState(null)
  const [failed, setFailed] = useState(false)
  const [offset, setOffset] = useState(0)          // 서버 시각 - 브라우저 시각 (ms)
  const [nowMs, setNowMs] = useState(Date.now())
  const { member } = useAuth()
  const [viewSchoolId] = useAdminViewSchool(member?.role === 'ROLE_ADMIN')   // 관리자 "볼 학교" (2026-12-16)

  const load = useCallback(() => {
    setFailed(false)
    getHome(viewSchoolId)
      .then(r => {
        const now = Date.now()
        if (r.data.admin && viewSchoolId && !r.data.viewSchool) saveAdminViewSchoolId(null)   // 없는·사용 안 하는 학교 → 안 고름
        setHome(r.data)
        setOffset(parseServerTime(r.data.now).getTime() - now)
        setNowMs(now)                                   // 받은 순간 기준으로 다시 (마운트 시각으로 계산하면 1분 밀릴 수 있음)
      })
      .catch(() => setFailed(true))
  }, [viewSchoolId])

  useEffect(() => { load() }, [load])
  useEffect(() => { const t = setInterval(() => setNowMs(Date.now()), 30000); return () => clearInterval(t) }, [])

  if (failed) {
    return (
      <Page>
        <div role="alert" style={{ padding: '24px 0' }}>
          <p style={{ fontSize: 'var(--fs-15)', fontWeight: 700, marginBottom: '12px' }}>홈을 불러오지 못했어요</p>
          <button type="button" className="ui-btn primary" onClick={load}>다시 시도</button>
        </div>
      </Page>
    )
  }
  if (!home) return <Page><HomeSkeleton /></Page>

  // 서버(서울) 벽시계를 브라우저 Date로 옮긴 값 → getHours()가 서울 시각 (브라우저 시간대와 상관없음)
  const serverNow = new Date(nowMs + offset)
  const nowMinutes = serverNow.getHours() * 60 + serverNow.getMinutes()
  const mine = home.myMeetings?.data || []
  const active = activeMeetings(mine)
  const restriction = home.openMeetings?.data?.restriction
  const showMyMeetings = !!home.myMeetings?.error || active.length > 0
  const admin = !!home.admin
  const view = admin ? home.viewSchool : null                 // 관리자가 고른 학교 (보기만: 신청·글쓰기 버튼 없음)
  const popularTitle = admin && !view ? '전체 인기글' : '인기글'
  const freeCount = admin ? 0 : freeMeetingCount(home.openMeetings?.data)   // 관리자 보기에는 "공강에 맞는 모임" 없음
  const boardsTo = view ? `/boards?scope=SCHOOL&schoolId=${view.schoolId}` : '/boards?scope=SCHOOL'

  return (
    <Page>
      <MatchGuide mine={mine} />
      <LeaderLinkBanner mine={mine} />
      {restriction?.restrictedUntil && (
        <Link to="/meetings" role="alert" className="ui-warn home-warn">
          {formatMeetingTime(restriction.restrictedUntil)}까지 미팅 신청 제한 · 경고 {restriction.total}회 →
        </Link>
      )}
      <HomeHeader profile={home.profile} admin={admin} view={view} />

      <div className="home-layout">
        <div className="home-stack">
          <div className="home-mobile-only">
            <ProfileRow section={home.profile} admin={admin} onRetry={load} />
          </div>

          {/* 모바일: 스와이프 카드 (높이 고정) */}
          <div className="home-mobile-only">
            <ul className="home-swipe" aria-label="오늘 카드" tabIndex={0}>
              <ClassCard section={home.timetable} nowMinutes={nowMinutes} onRetry={load} />
              <TodayCard section={home.timetable} onRetry={load} />
              {showMyMeetings && <MyMeetingMini section={home.myMeetings} active={active} />}
            </ul>
          </div>

          {/* PC: 오늘의 시간표 = 압축 주간표 + 다음 수업 한 줄 */}
          <div className="home-pc-only">
            <Section title="오늘의 시간표" note={home.timetable?.data ? dateLabel(home.timetable.data) : null} id="home-week" section={home.timetable} onRetry={load} more={{ to: '/timetable', label: '시간표 보기' }}>
              {d => <WeekTimetable today={d} nowMinutes={nowMinutes} />}
            </Section>
          </div>

          <div className="home-mobile-only"><Shortcuts /></div>
          <div className="home-mobile-only">
            <FreeTimeLine section={home.timetable} nowMinutes={nowMinutes} freeCount={freeCount} />
          </div>

          {/* null = 이 회원에게 없는 섹션(관리자) → 그리지 않음. 실패는 { error }라서 따로 "불러오지 못했어요" */}
          {home.openMeetings && (
            <Section title="모집 중인 모임" id="home-open-meetings" section={home.openMeetings} onRetry={load} more={{ to: '/meetings', label: '더 보기' }}>
              {d => <OpenMeetings data={d} mine={mine} nowMs={nowMs + offset} />}
            </Section>
          )}

          {home.boardPreview && (
            <Section title={view ? `${view.schoolName} 게시판` : '우리 학교 게시판'} id="home-board-preview" section={home.boardPreview} onRetry={load} more={{ to: boardsTo, label: '더 보기' }}>
              {d => <BoardPreview rows={d} boardsTo={boardsTo} canWrite={!admin} />}
            </Section>
          )}

          <div className="home-mobile-only">
            <PopularSection section={home.popular} onRetry={load} title={popularTitle} id="home-popular-m" />
          </div>
        </div>

        {/* PC 오른쪽: 프로필 / 내 미팅 / 인기글 (간격은 안쪽 home-stack이 맡음: aside 자체는 home-pc-only가 display:block) */}
        <aside className="home-pc-only" aria-label="내 정보">
          <div className="home-stack">
            <ProfileCard section={home.profile} admin={admin} onRetry={load} />
            {home.myMeetings && (
              <Section title="내 미팅" id="home-my-meetings-pc" section={home.myMeetings} onRetry={load} more={active.length > 0 ? { to: '/meetings', label: '미팅 탭' } : null}>
                {() => active.length > 0 ? <MyMeetingList active={active} /> : <NoMyMeeting />}
              </Section>
            )}
            <Section title="오늘의 공강" id="home-free-pc" section={home.timetable} onRetry={load}>
              {d => <FreeTimeCard today={d} nowMinutes={nowMinutes} freeCount={freeCount} />}
            </Section>
            <PopularSection section={home.popular} onRetry={load} title={popularTitle} id="home-popular-pc" />
          </div>
        </aside>
      </div>
    </Page>
  )
}

function Page({ children }) {
  return (
    <div className="page home-page">
      <div className="container home-container">{children}</div>
    </div>
  )
}

// 섹션: 제목 줄 + 내용. PC에서는 섹션 전체가 카드(home-section)
function Section({ title, note, id, section, onRetry, more, children }) {
  return (
    <section aria-labelledby={id} className="home-section">
      <div className="home-section-head">
        <h2 id={id}>{title}</h2>
        {note && <span className="home-note">{note}</span>}
        {more && !section?.error && <Link to={more.to} className="home-more">{more.label}</Link>}
      </div>
      {!section || section.error ? <SectionError onRetry={onRetry} /> : children(section.data)}
    </section>
  )
}

// 섹션 오류: 문구 + 다시 시도 (검은 카드 안에서는 흰 글자)
function SectionError({ onRetry, dark }) {
  return (
    <div role="status" className={dark ? 'home-error dark' : 'home-error'}>
      <span style={{ flex: 1 }}>불러오지 못했어요</span>
      <button type="button" className="ui-btn soft sm" onClick={onRetry}>다시 시도</button>
    </div>
  )
}

const muted = { fontSize: 'var(--fs-13)', color: 'var(--c-sub2)', margin: 0 }

const dateLabel = (today) => {
  const [, m, d] = today.date.split('-').map(Number)
  return `${m}월 ${d}일 (${DAY_NAMES[today.dayOfWeek - 1]})`
}

// 홈 제목: 학교 풀네임만 (앞 글자 배지 없음, 2026-12-15). 769px 이상에서만 보임 — 모바일은 위쪽 바가 학교 이름·검색·프로필
// 학교 이름: /home profile.schoolName → 없으면 로그인 응답 schoolName (API 추가 호출 없음)
// 관리자는 제목 자리가 "볼 학교" 드롭다운 (2026-12-16). 제목(h1)은 화면 읽기용으로 남김
function HomeHeader({ profile, admin, view }) {
  const { member } = useAuth()
  if (admin) {
    return (
      <header className="home-header">
        <h1 className="sr-only">{view ? `UNIV3 관리자 · ${view.schoolName}` : 'UNIV3 관리자'}</h1>
        <AdminSchoolSelect id="home-admin-school" className="home-title-select" />
      </header>
    )
  }
  const schoolName = profile?.data?.schoolName || member?.schoolName || 'UNIV3'
  return (
    <header className="home-header">
      <h1>{schoolName}</h1>
    </header>
  )
}

const profileStatus = (p, admin) => admin ? '관리자' : p.schoolVerified ? '학교 인증됨' : '학교 인증 전'
const profileSub = (p, admin) => `${p.department || '학과 미입력'} · ${profileStatus(p, admin)}`
// 학과 · (인증 상태는 검정 굵게) — 글자는 profileSub와 같음
function ProfileSub({ p, admin }) {
  return <>{p.department || '학과 미입력'} · <b className="home-status">{profileStatus(p, admin)}</b></>
}

function Avatar({ url, size }) {
  return url
    ? <img src={url} alt="" width={size} height={size} className="home-avatar" style={{ width: size, height: size }} />
    : <span data-testid="profile-placeholder" className="home-avatar" style={{ width: size, height: size }}><Icon name="person" size={Math.round(size / 2)} /></span>
}

// 모바일 프로필 줄 (테두리 없음): 아바타·이름님·학과 · 학교 인증됨·꺾쇠, 누르면 프로필
function ProfileRow({ section, admin, onRetry }) {
  if (!section || section.error) return <SectionError onRetry={onRetry} />
  const p = section.data
  return (
    <Link to="/mypage" aria-label={`내 프로필: ${p.name || ''}`} className="home-profile-row">
      <Avatar url={p.photoUrl} size={44} />
      <span style={{ flex: 1, minWidth: 0 }}>
        <span className="home-profile-name">{p.name}님</span>
        <span className="home-profile-sub"><ProfileSub p={p} admin={admin} /></span>
      </span>
      <span className="home-chevron"><Icon name="chevron" size={18} /></span>
    </Link>
  )
}

// PC 프로필 카드: 아바타·이름님·학과 · 학교 인증됨 + 프로필 / 학점 계산 버튼
function ProfileCard({ section, admin, onRetry }) {
  return (
    <section aria-label="내 프로필" className="home-section">
      {!section || section.error ? <SectionError onRetry={onRetry} /> : (
        <>
          <div style={{ display: 'flex', alignItems: 'center', gap: '14px' }}>
            <Avatar url={section.data.photoUrl} size={56} />
            <div style={{ minWidth: 0 }}>
              <p className="home-profile-name lg">{section.data.name}님</p>
              <p className="home-profile-sub lg"><ProfileSub p={section.data} admin={admin} /></p>
            </div>
          </div>
          <div className="home-btns">
            <Link to="/mypage" className="home-btn">프로필</Link>
            <Link to="/timetable?view=grades" className="home-btn">학점 계산</Link>
          </div>
        </>
      )}
    </section>
  )
}

function NoTimetable({ dark }) {
  return (
    <div>
      <p style={{ ...muted, color: dark ? 'rgba(255,255,255,0.85)' : 'var(--c-sub2)', marginBottom: '10px' }}>이번 학기 시간표가 아직 없어요</p>
      <Link to="/timetable" className={dark ? 'ui-btn sm home-btn-on-dark' : 'ui-btn primary sm'}>시간표 넣기</Link>
    </div>
  )
}

// 스와이프 1장 (검은 유리 카드, 시안): 작은 제목 / 수업명 / "29분 후 시작" / 아래 시각 · 장소 알약. 수업 없음·끝·시간표 없음도 같은 크기
function ClassCard({ section, nowMinutes, onRetry }) {
  let body
  if (!section || section.error) body = <SectionError onRetry={onRetry} dark />
  else {
    const today = section.data
    const { current, next, done } = classNowNext(today.courses, nowMinutes)
    const card = (label, big, sub, foot) => <><p className="cc-label">{label}</p><p className="cc-big">{big}</p><p className="cc-sub">{sub}</p>{foot}</>
    const toTimetable = <Link to="/timetable" className="cc-pill">시간표 보기</Link>
    if (!today.hasTimetable) body = <NoTimetable dark />
    else if (today.courses.length === 0) body = card('오늘', '오늘 수업 없음', dateLabel(today), toTimetable)
    else if (done) body = card('오늘', '오늘 수업 끝', `${today.courses.length}과목 들었어요`, toTimetable)
    else if (current) body = card('지금 수업', current.name, endsInText(current, nowMinutes), <p className="cc-pill">{hm(current.startTime)}~{hm(current.endTime)}{current.room ? ` · ${current.room}` : ''}</p>)
    else body = card('다음 수업', next.name, startsInShort(next, nowMinutes), <p className="cc-pill">{hm(next.startTime)}{next.room ? ` · ${next.room}` : ''}</p>)
  }
  return <li className="home-card-dark" data-testid="class-card">{body}</li>
}

// 스와이프 2장: 오늘의 수업 + 날짜, 시각별 과목 (높이 고정 → 3개까지 + 나머지 수)
function TodayCard({ section, onRetry }) {
  if (!section || section.error) return <li className="home-card-today"><SectionError onRetry={onRetry} /></li>
  const today = section.data
  const shown = today.courses.slice(0, 3)
  return (
    <li className="home-card-today" data-testid="today-card">
      <p className="tc-title">오늘의 수업</p>
      <p className="tc-date">{dateLabel(today)}</p>
      {!today.hasTimetable ? <p className="tc-row">시간표 없음</p>
        : today.courses.length === 0 ? <p className="tc-row">오늘 수업 없음</p>
        : (
          <ol className="tc-list">
            {shown.map((c, i) => (
              <li key={`${c.courseId}-${i}`} className="tc-row"><span className="tc-time">{hm(c.startTime)}</span>{c.name}</li>
            ))}
            {today.courses.length > shown.length && <li className="tc-row tc-more">+{today.courses.length - shown.length}과목</li>}
          </ol>
        )}
    </li>
  )
}

// 스와이프 3장 (작은 회색 카드): 내 미팅 / 신청 중 N → 미팅 탭
function MyMeetingMini({ section, active }) {
  return (
    <li className="home-card-mini">
      <Link to="/meetings" className="mm-link">
        <span className="tc-title">내 미팅</span>
        <span className="tc-date">{section?.error ? '불러오지 못했어요' : `신청 중 ${active.length}`}</span>
      </Link>
    </li>
  )
}

// PC: 압축 주간표 + 다음 수업 한 줄 + 온라인 과목 수
function WeekTimetable({ today, nowMinutes }) {
  if (!today.hasTimetable) return <NoTimetable />
  const online = (today.weekCourses || []).filter(c => !c.times || c.times.length === 0).length
  return (
    <div>
      <MiniWeekGrid weekCourses={today.weekCourses} todayDow={today.dayOfWeek} />
      <p className="home-next-line" data-testid="next-class-line">
        {nextClassLine(today.courses, nowMinutes)}{online > 0 && ` · 온라인 ${online}과목`}
      </p>
    </div>
  )
}

// PC 내 미팅: "과팅 3:3 · 12/18" + 단계 표시
function MyMeetingList({ active }) {
  return (
    <ul className="home-my-list">
      {active.map(a => (
        <li key={a.applicationId}>
          <Link to={a.matchId ? `/meetings/matches/${a.matchId}` : '/meetings'} className="home-row home-my-row">
            <span>{a.meeting.kind === 'DEPT' ? '과팅' : '학팅'} {a.meeting.teamSize}:{a.meeting.teamSize} · {dateBlock(a.meeting.meetAt).date}</span>
            <span className="home-my-step">{STEPS[a.step - 1]}</span>
          </Link>
        </li>
      ))}
    </ul>
  )
}

// PC 내 미팅이 비었을 때 (2026-12-15): 안내 한 줄 + 미팅 둘러보기
function NoMyMeeting() {
  return (
    <div>
      <p style={{ ...muted, marginBottom: '12px' }}>이번 주 신청한 모임이 없어요</p>
      <Link to="/meetings" className="ui-btn soft" style={{ width: '100%' }}>미팅 둘러보기</Link>
    </div>
  )
}

// PC 오늘의 공강 (2026-12-15): 오늘 수업 사이 1시간 이상 빈 시간(앞뒤 빼고, 지난 것 빼고) + 공강에 맞는 모임 수
// 공강 상태: 남은 공강 목록, 없으면 안내 한 줄 (PC 카드·모바일 한 줄 공용)
function freeState(today, nowMinutes) {
  if (!today.hasTimetable) return { message: '시간표를 넣으면 오늘 공강을 알려 드려요' }
  const { state, gaps } = freeGaps(today.courses, nowMinutes)
  if (state === 'none') return { message: '오늘은 수업이 없어요' }
  if (state === 'done') return { message: '오늘 수업이 끝났어요' }
  if (gaps.length === 0) return { message: '오늘 남은 공강이 없어요' }
  return { gaps }
}

function FreeTimeCard({ today, nowMinutes, freeCount }) {
  let body
  const { message, gaps } = freeState(today, nowMinutes)
  if (message) body = <p style={muted}>{message}</p>
  else body = (
      <ul className="home-free-list" aria-label="오늘 공강 목록">
        {gaps.map(g => <li key={g.start}><b>{g.start}–{g.end}</b> · {durationText(g.minutes)}</li>)}
      </ul>
    )
  return (
    <div>
      {body}
      {freeCount > 0 && <Link to="/meetings" className="home-row home-free-link"><span>공강에 맞는 모임 {freeCount}개</span><Icon name="chevron" size={16} /></Link>}
    </div>
  )
}

// 모바일 오늘의 공강 (2026-12-16 A안): 바로가기와 "모집 중인 모임" 사이 한 줄. "오늘 공강 12:00–13:30 외 1 · 맞는 모임 2개 →"
// 맞는 모임이 있으면 미팅 탭 링크. 시간표가 없으면 안내만("시간표 넣기"는 위 수업 카드에 이미 있음). 시간표를 못 불러왔으면 줄 없음
function FreeTimeLine({ section, nowMinutes, freeCount }) {
  if (!section?.data) return null
  const { message, gaps } = freeState(section.data, nowMinutes)
  const text = message || `${gaps[0].start}–${gaps[0].end}${gaps.length > 1 ? ` 외 ${gaps.length - 1}` : ''}`
  return (
    <div className="ui-card sm home-free-line" data-testid="free-line">
      <span className="home-free-line-label">오늘 공강</span>
      <span className={message ? 'home-free-line-text muted' : 'home-free-line-text'}>{text}</span>
      {freeCount > 0 && <Link to="/meetings" className="home-free-line-link">맞는 모임 {freeCount}개<Icon name="chevron" size={14} /></Link>}
    </div>
  )
}

// 바로가기 (모바일만): 실제 있는 화면만
const SHORTCUTS = [
  { to: '/timetable', label: '시간표', icon: 'timetable' },
  { to: '/timetable?view=grades', label: '학점 계산', icon: 'grades' },
  { to: '/boards', label: '게시판', icon: 'board' },
  { to: '/meetings', label: '과팅', icon: 'meeting' },
  { to: '/meetings?kind=SCHOOL', label: '학팅', icon: 'school' },
]

function Shortcuts() {
  return (
    <nav aria-label="바로가기">
      <ul className="home-shortcuts">
        {SHORTCUTS.map(s => (
          <li key={s.to}>
            <Link to={s.to}><span className="home-shortcut-icon" data-icon={s.icon}><Icon name={s.icon} /></span>{s.label}</Link>
          </li>
        ))}
      </ul>
    </nav>
  )
}

// 모집 중 미팅: 과팅 2 + 학팅 2, 작은 카드(요일·큰 날짜·형태·마감). 카드 전체가 미팅 탭 링크
function OpenMeetings({ data, mine, nowMs }) {
  if (data.deptTotal === 0 && data.schoolTotal === 0) {
    return <p className="home-empty">새 모임은 매주 월요일에 열려요</p>
  }
  const list = [...data.dept.map(m => ({ m, to: '/meetings' })), ...data.school.map(m => ({ m, to: '/meetings?kind=SCHOOL' }))]
  return (
    <ul className="home-meetings" aria-label="모집 중인 모임 목록">
      {list.map(({ m, to }) => {
        const b = dateBlock(m.meetAt)
        const kind = m.kind === 'DEPT' ? '과팅' : '학팅'
        const dl = deadlineLabel(m.applyEnd, nowMs)
        const deadline = dl.text
        const applied = mine.some(a => a.meeting.meetingId === m.meetingId && a.step > 0)
        const classText = m.classAtMeeting === false ? ', 공강' : m.classAtMeeting === true ? ', 수업 있어요' : ''
        return (
          <li key={m.meetingId}>
            <Link to={to} className="home-meeting" aria-label={`${kind} ${m.teamSize}:${m.teamSize}, ${formatMeetingTime(m.meetAt)}, ${deadline}${classText}${applied ? ', 신청함' : ''}`}>
              <span className="home-meeting-top" aria-hidden="true">
                <span className="home-meeting-day">{b.day}<span className="home-meeting-time"> · {b.time}</span></span>
                <ClassBadge value={m.classAtMeeting} small />
              </span>
              <strong className="home-meeting-date" aria-hidden="true">{b.date}</strong>
              <span className="home-meeting-kind" aria-hidden="true">
                {kind} {m.teamSize}:{m.teamSize}
                <span className={dl.soon ? 'home-deadline soon' : 'home-deadline'}>{deadline}</span>
              </span>
              {applied && <span className="home-applied" aria-hidden="true">신청함</span>}
            </Link>
          </li>
        )
      })}
    </ul>
  )
}

// 우리 학교 게시판 미리보기: 종류마다 이름 + 최신 글 제목(익명이면 "익명 · "), 24시간 새 글이 있으면 N
function BoardPreview({ rows, boardsTo, canWrite }) {
  if (previewEmpty(rows)) {
    return canWrite ? (
      <div className="home-empty">
        <p style={{ ...muted, marginBottom: '10px' }}>첫 글을 남겨 보세요</p>
        <Link to={boardsTo} state={{ write: true }} className="ui-btn primary sm">글쓰기</Link>
      </div>
    ) : <p className="home-empty">아직 글이 없어요</p>
  }
  const order = BOARD_TYPES.map(t => t.key)
  const sorted = [...rows].sort((a, b) => order.indexOf(a.boardType) - order.indexOf(b.boardType))
  return (
    <div className="home-box">
      <ul className="home-preview">
        {sorted.map(r => (
          <li key={r.boardType}>
            <Link to={r.latest ? `/boards/${r.latest.boardId}` : `${boardsTo}&type=${r.boardType}`} className="home-row">
              <span className="home-row-type">{boardTypeLabel(r.boardType)}</span>
              <span className={r.latest ? 'home-row-title' : 'home-row-title none'}>
                {r.latest ? `${r.latest.anonymous ? '익명 · ' : ''}${r.latest.title}` : '아직 글이 없어요'}
              </span>
              {hasNew(r) && <span className="home-n" aria-label={`새 글 ${r.newCount}개`}>N</span>}
            </Link>
          </li>
        ))}
      </ul>
    </div>
  )
}

// 인기글 3개 (시안): 순위 숫자 / 제목 / 공감 수, 제목 옆 "최근 7일". 없으면 섹션을 숨김 (오류면 오류 표시)
function PopularSection({ section, onRetry, title, id }) {
  if (!section?.error && !(section?.data?.length > 0)) return null
  return (
    <Section title={title} note="최근 7일" id={id} section={section} onRetry={onRetry}>
      {d => (
        <div className="home-box">
          <ol className="home-popular">
            {d.map((b, i) => (
              <li key={b.boardId}>
                <Link to={`/boards/${b.boardId}`} className="home-row home-popular-row">
                  <span className="home-rank" aria-hidden="true">{i + 1}</span>
                  <span className="home-popular-title">{b.title}</span>
                  <span className="home-popular-like">공감 {b.likeCount}</span>
                </Link>
              </li>
            ))}
          </ol>
        </div>
      )}
    </Section>
  )
}

// 로딩 중: 섹션 모양 그대로 회색 블록 (움직임 줄이기 설정이면 깜빡이지 않음)
function HomeSkeleton() {
  const block = (h, w = '100%') => <div className="home-skeleton" style={{ height: h, width: w, marginBottom: '12px' }} />
  return (
    <div aria-busy="true" aria-label="홈 불러오는 중" data-testid="home-skeleton" style={{ paddingTop: '4px' }}>
      {block('52px', '70%')}
      {block('156px')}
      {block('96px')}
      {block('140px')}
      {block('140px')}
    </div>
  )
}

