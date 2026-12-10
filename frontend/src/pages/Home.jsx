import { useCallback, useEffect, useRef, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { getHome } from '../api/axios'
import { useAuth } from '../contexts/AuthContext'
import Icon from '../components/Icon'
import LeaderLinkBanner from '../components/meeting/LeaderLinkBanner'
import MatchGuide from '../components/meeting/MatchGuide'
import MeetingCard from '../components/meeting/MeetingCard'
import ProgressSteps from '../components/meeting/ProgressSteps'
import WeekGrid from '../components/timetable/WeekGrid'
import { BOARD_TYPES, boardTypeLabel, writerName } from '../utils/board'
import { formatMeetingTime, parseServerTime } from '../utils/meeting'
import { activeMeetings, classNowNext, endsInText, hasNew, hm, previewEmpty, startsInText } from '../utils/home'

const DAY_NAMES = ['월', '화', '수', '목', '금', '토', '일']

/**
 * 홈 (U6, SPEC 10). GET /home 한 번 (섹션마다 { data, error }, 실패한 섹션만 "불러오지 못했어요")
 * 모바일(1023px 이하) 위에서 아래로: 대표 링크 띠 → 제한 띠 → 헤더(학교·검색·프로필) → 프로필 줄 → 스와이프 카드(지금·다음 / 오늘의 수업 / 내 미팅)
 *   → 바로가기 → 모집 중 미팅 → 우리 학교 게시판 미리보기 → 인기글
 * PC(1024px 이상) 2단: 왼쪽 = 오늘의 시간표(주간표) / 바로가기 / 모집 중 미팅 4열 / 게시판 미리보기 2열, 오른쪽 = 프로필 / 내 미팅 / 인기글
 * - 모바일·PC에서 모양이 다른 곳만 두 벌(home-mobile-only / home-pc-only, index.css), 데이터는 같은 응답
 * - 내 미팅은 /home 응답으로 링크 띠·매칭 안내 창에 넘김 (홈에서 /meetings/my를 부르지 않음)
 * - 관리자(학교 없음): 전체 인기글 + 관리자 탭 바로가기
 */
export default function Home() {
  const [home, setHome] = useState(null)
  const [failed, setFailed] = useState(false)
  const [offset, setOffset] = useState(0)          // 서버 시각 - 브라우저 시각 (ms)
  const [nowMs, setNowMs] = useState(Date.now())

  const load = useCallback(() => {
    setFailed(false)
    getHome()
      .then(r => {
        const now = Date.now()
        setHome(r.data)
        setOffset(parseServerTime(r.data.now).getTime() - now)
        setNowMs(now)                                   // 받은 순간 기준으로 다시 (마운트 시각으로 계산하면 1분 밀릴 수 있음)
      })
      .catch(() => setFailed(true))
  }, [])

  useEffect(() => { load() }, [load])
  useEffect(() => { const t = setInterval(() => setNowMs(Date.now()), 30000); return () => clearInterval(t) }, [])

  if (failed) {
    return (
      <Page>
        <div role="alert" style={{ padding: '24px 0' }}>
          <p style={{ fontSize: '15px', fontWeight: 700, marginBottom: '12px' }}>홈을 불러오지 못했어요</p>
          <button type="button" className="btn btn-outline-dark" onClick={load}>다시 시도</button>
        </div>
      </Page>
    )
  }
  if (!home) return <Page><HomeSkeleton /></Page>
  if (home.admin) return <AdminHome home={home} onRetry={load} />

  // 서버(서울) 벽시계를 브라우저 Date로 옮긴 값 → getHours()가 서울 시각 (브라우저 시간대와 상관없음)
  const serverNow = new Date(nowMs + offset)
  const nowMinutes = serverNow.getHours() * 60 + serverNow.getMinutes()
  const mine = home.myMeetings?.data || []
  const active = activeMeetings(mine)
  const restriction = home.openMeetings?.data?.restriction
  const showMyMeetings = !!home.myMeetings?.error || active.length > 0

  return (
    <Page>
      <MatchGuide mine={mine} />
      <LeaderLinkBanner mine={mine} />
      {restriction?.restrictedUntil && (
        <Link to="/meetings" role="alert" style={{ display: 'block', padding: '12px 14px', marginBottom: '12px', background: '#fdecee', border: '1px solid #c8102e', color: '#c8102e', fontSize: '14px', fontWeight: 700 }}>
          {formatMeetingTime(restriction.restrictedUntil)}까지 미팅 신청 제한 · 경고 {restriction.total}회 →
        </Link>
      )}
      <HomeHeader profile={home.profile} />

      <div className="home-layout">
        <div style={{ minWidth: 0, display: 'grid', gap: '28px' }}>
          <div className="home-mobile-only">
            <ProfileRow section={home.profile} onRetry={load} />
          </div>

          {/* 모바일: 스와이프 카드 */}
          <div className="home-mobile-only">
            <Swipe label="오늘 카드">
              <li className="home-card"><NowNextCard section={home.timetable} nowMinutes={nowMinutes} onRetry={load} /></li>
              <li className="home-card"><TodayCard section={home.timetable} nowMinutes={nowMinutes} onRetry={load} /></li>
              {showMyMeetings && <li className="home-card"><MyMeetingsBlock section={home.myMeetings} active={active} nowMs={nowMs + offset} onRetry={load} /></li>}
            </Swipe>
          </div>

          {/* PC: 오늘의 시간표 = 지금·다음 한 줄 + 주간표 */}
          <div className="home-pc-only">
            <Section title="오늘의 시간표" id="home-week" section={home.timetable} onRetry={load} more={{ to: '/timetable', label: '시간표' }}>
              {d => <WeekTimetable today={d} nowMinutes={nowMinutes} />}
            </Section>
          </div>

          <Shortcuts />

          <Section title="모집 중인 미팅" id="home-open-meetings" section={home.openMeetings} onRetry={load}>
            {d => <OpenMeetings data={d} mine={mine} nowMs={nowMs + offset} />}
          </Section>

          <Section title="우리 학교 게시판" id="home-board-preview" section={home.boardPreview} onRetry={load} more={{ to: '/boards?scope=SCHOOL', label: '게시판' }}>
            {d => <BoardPreview rows={d} />}
          </Section>

          <div className="home-mobile-only">
            <PopularSection section={home.popular} onRetry={load} title="우리 학교 인기글" id="home-popular-m" />
          </div>
        </div>

        {/* PC 오른쪽: 프로필 / 내 미팅 / 인기글 */}
        <aside className="home-pc-only" aria-label="내 정보" style={{ display: 'grid', gap: '28px' }}>
          <ProfileRow section={home.profile} onRetry={load} />
          {showMyMeetings && (
            <Section title="내 미팅" id="home-my-meetings-pc" section={home.myMeetings} onRetry={load} more={{ to: '/meetings', label: '미팅 탭' }}>
              {() => <MyMeetingList active={active} nowMs={nowMs + offset} />}
            </Section>
          )}
          <PopularSection section={home.popular} onRetry={load} title="우리 학교 인기글" id="home-popular-pc" />
        </aside>
      </div>
    </Page>
  )
}

function Page({ children }) {
  return (
    <div className="page home-page">
      <div className="container" style={{ padding: '8px 20px 40px', maxWidth: '1240px' }}>{children}</div>
    </div>
  )
}

// 섹션 틀: 실패면 그 자리만 오류, 아니면 children(data)
function Section({ title, note, id, section, onRetry, more, children }) {
  return (
    <section aria-labelledby={id}>
      <div style={{ display: 'flex', alignItems: 'baseline', gap: '8px', marginBottom: '10px' }}>
        <h2 id={id} style={{ fontSize: '16px', fontWeight: 800, margin: 0 }}>{title}</h2>
        {note && <span style={{ fontSize: '12px', color: '#a0a0a0' }}>{note}</span>}
        {more && !section?.error && <Link to={more.to} style={{ marginLeft: 'auto', fontSize: '12px', fontWeight: 700, color: '#5a5a5a' }}>{more.label} 더 보기 →</Link>}
      </div>
      {!section || section.error ? <SectionError onRetry={onRetry} /> : children(section.data)}
    </section>
  )
}

function SectionError({ onRetry }) {
  return (
    <div role="status" style={{ display: 'flex', alignItems: 'center', gap: '10px', padding: '12px', background: '#f5f5f5', fontSize: '13px', color: '#5a5a5a' }}>
      <span style={{ flex: 1 }}>불러오지 못했어요</span>
      <button type="button" className="btn btn-outline-dark" style={{ fontSize: '12px' }} onClick={onRetry}>다시 시도</button>
    </div>
  )
}

const muted = { fontSize: '14px', color: '#5a5a5a', margin: 0 }
const cardTitle = { fontSize: '12px', fontWeight: 800, color: '#a0a0a0', letterSpacing: '0.5px', margin: '0 0 10px' }

// 헤더: 학교 이니셜 배지 + 학교 이름, 검색(우리 학교 게시판 검색창), 프로필
function HomeHeader({ profile }) {
  const { member } = useAuth()
  const schoolName = profile?.data?.schoolName || member?.schoolName || 'UNIV3'
  return (
    <header className="home-header">
      <span aria-hidden="true" style={{ width: '32px', height: '32px', borderRadius: '50%', background: '#0a0a0a', color: '#fff', display: 'inline-flex', alignItems: 'center', justifyContent: 'center', fontSize: '14px', fontWeight: 800 }}>
        {schoolName.trim().charAt(0)}
      </span>
      <h1 style={{ flex: 1, minWidth: 0, fontSize: '18px', fontWeight: 800, margin: 0, whiteSpace: 'nowrap', overflow: 'hidden', textOverflow: 'ellipsis' }}>{schoolName}</h1>
      <Link to="/boards?scope=SCHOOL" state={{ search: true }} className="home-icon-btn" aria-label="게시판 검색"><Icon name="search" /></Link>
      <Link to="/mypage" className="home-icon-btn" aria-label="프로필"><Icon name="my" /></Link>
    </header>
  )
}

// 프로필 줄: 대표 사진(없으면 기본 아이콘)·닉네임·학과·학교 인증 표시, 누르면 프로필
function ProfileRow({ section, onRetry }) {
  if (!section || section.error) return <SectionError onRetry={onRetry} />
  const p = section.data
  return (
    <Link to="/mypage" aria-label={`내 프로필: ${p.name || ''}`} style={{ display: 'flex', alignItems: 'center', gap: '12px', padding: '12px', border: '1px solid #e0e0e0', color: '#0a0a0a' }}>
      {p.photoUrl
        ? <img src={p.photoUrl} alt="" width="48" height="48" style={{ width: '48px', height: '48px', objectFit: 'cover', borderRadius: '50%' }} />
        : <span data-testid="profile-placeholder" style={{ width: '48px', height: '48px', borderRadius: '50%', background: '#f0f0f0', color: '#a0a0a0', display: 'inline-flex', alignItems: 'center', justifyContent: 'center' }}><Icon name="person" size={28} /></span>}
      <span style={{ flex: 1, minWidth: 0 }}>
        <span style={{ display: 'block', fontSize: '15px', fontWeight: 800 }}>{p.name}</span>
        <span style={{ display: 'block', fontSize: '12px', color: '#5a5a5a' }}>
          {p.department || '학과 미입력'}
          {p.schoolVerified && <span style={{ marginLeft: '6px', fontWeight: 700, color: '#1f4e8c' }}>✓ {p.schoolName} 인증</span>}
        </span>
      </span>
      <Icon name="chevron" size={18} />
    </Link>
  )
}

// 가로 스와이프 (CSS scroll-snap) + 점 표시. 키보드: 영역에 포커스 후 좌우 화살표로 스크롤
function Swipe({ label, children }) {
  const ref = useRef(null)
  const [index, setIndex] = useState(0)
  const count = Array.isArray(children) ? children.filter(Boolean).length : 1
  const onScroll = () => {
    const el = ref.current
    if (!el || !el.children.length) return
    const step = el.children[0].getBoundingClientRect().width + 12
    if (step > 12) setIndex(Math.min(count - 1, Math.round(el.scrollLeft / step)))
  }
  return (
    <div>
      <ul ref={ref} className="home-swipe" aria-label={label} tabIndex={0} onScroll={onScroll}>{children}</ul>
      {count > 1 && (
        <div aria-hidden="true" style={{ display: 'flex', justifyContent: 'center', gap: '6px', marginTop: '6px' }}>
          {Array.from({ length: count }, (_, i) => (
            <span key={i} style={{ width: i === index ? '16px' : '6px', height: '6px', borderRadius: '3px', background: i === index ? '#0a0a0a' : '#d0d0d0' }} />
          ))}
        </div>
      )}
    </div>
  )
}

function NoTimetable() {
  return (
    <div>
      <p style={{ ...muted, marginBottom: '10px' }}>이번 학기 시간표가 아직 없어요</p>
      <Link to="/timetable" className="btn btn-dark" style={{ fontSize: '13px' }}>시간표 넣기</Link>
    </div>
  )
}

// 카드 1: 지금·다음 수업 ("29분 후 수업 시작" + 강의실)
function NowNextCard({ section, nowMinutes, onRetry }) {
  if (!section || section.error) return <><p style={cardTitle}>지금 · 다음 수업</p><SectionError onRetry={onRetry} /></>
  const today = section.data
  const { current, next, done } = classNowNext(today.courses, nowMinutes)
  return (
    <div>
      <p style={cardTitle}>지금 · 다음 수업</p>
      {!today.hasTimetable ? <NoTimetable />
        : today.courses.length === 0 ? <p style={muted}>오늘 수업 없음</p>
        : done ? <p style={muted}>오늘 수업 끝 · {today.courses.length}과목</p>
        : current ? (
          <div>
            <p style={{ fontSize: '12px', fontWeight: 800, color: '#c8102e', margin: '0 0 4px' }}>수업 중 · {endsInText(current, nowMinutes)}</p>
            <p style={{ fontSize: '18px', fontWeight: 800, margin: '0 0 2px' }}>{current.name}</p>
            <p style={muted}>{hm(current.startTime)}~{hm(current.endTime)}{current.room ? ` · ${current.room}` : ''}</p>
            {next && <p style={{ fontSize: '12px', color: '#5a5a5a', margin: '8px 0 0' }}>다음: {next.name} {hm(next.startTime)}</p>}
          </div>
        ) : (
          <div>
            <p style={{ fontSize: '12px', fontWeight: 800, color: '#8a3b0a', margin: '0 0 4px' }}>{startsInText(next, nowMinutes)}</p>
            <p style={{ fontSize: '18px', fontWeight: 800, margin: '0 0 2px' }}>{next.name}</p>
            <p style={muted}>{hm(next.startTime)}~{hm(next.endTime)}{next.room ? ` · ${next.room}` : ''}</p>
          </div>
        )}
    </div>
  )
}

const dateLabel = (today) => {
  const [, m, d] = today.date.split('-').map(Number)
  return `${m}월 ${d}일 (${DAY_NAMES[today.dayOfWeek - 1]})`
}

// 카드 2: 오늘의 수업 (날짜·요일 + 오늘 수업 시각순)
function TodayCard({ section, nowMinutes, onRetry }) {
  if (!section || section.error) return <><p style={cardTitle}>오늘의 수업</p><SectionError onRetry={onRetry} /></>
  const today = section.data
  const { current } = classNowNext(today.courses, nowMinutes)
  return (
    <div>
      <p style={cardTitle}>오늘의 수업 · {dateLabel(today)}</p>
      {!today.hasTimetable ? <NoTimetable />
        : today.courses.length === 0 ? <p style={muted}>오늘 수업 없음</p>
        : (
          <ol style={{ listStyle: 'none', padding: 0, margin: 0, display: 'grid', gap: '6px' }}>
            {today.courses.map((c, i) => (
              <li key={`${c.courseId}-${i}`} style={{ display: 'flex', gap: '10px', fontSize: '14px', fontWeight: current === c ? 800 : 500 }}>
                <span style={{ width: '44px', color: '#5a5a5a' }}>{hm(c.startTime)}</span>
                <span style={{ flex: 1, minWidth: 0, overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>{c.name}</span>
                {c.room && <span style={{ fontSize: '12px', color: '#a0a0a0' }}>{c.room}</span>}
              </li>
            ))}
          </ol>
        )}
    </div>
  )
}

// PC: 오늘의 시간표 = 지금·다음 한 줄 + 주간표 (누르면 시간표 화면)
function WeekTimetable({ today, nowMinutes }) {
  const navigate = useNavigate()
  if (!today.hasTimetable) return <div className="home-card"><NoTimetable /></div>
  const { current, next, done } = classNowNext(today.courses, nowMinutes)
  const summary = today.courses.length === 0 ? '오늘 수업 없음'
    : done ? '오늘 수업 끝'
    : current ? `지금 ${current.name}${current.room ? ` · ${current.room}` : ''} · ${endsInText(current, nowMinutes)}`
    : `${startsInText(next, nowMinutes)} · ${next.name}${next.room ? ` · ${next.room}` : ''}`
  return (
    <div>
      <p style={{ fontSize: '14px', fontWeight: 700, margin: '0 0 10px' }}>{dateLabel(today)} · {summary}</p>
      <WeekGrid courses={today.weekCourses} onSelect={() => navigate('/timetable')} />
    </div>
  )
}

// 카드 3 / PC 사이드: 내 미팅 (짝 찾는 중·매칭됨·오픈채팅만)
function MyMeetingsBlock({ section, active, nowMs, onRetry }) {
  return (
    <div>
      <p style={cardTitle}>내 미팅</p>
      {section?.error ? <SectionError onRetry={onRetry} /> : <MyMeetingList active={active} nowMs={nowMs} />}
    </div>
  )
}

function MyMeetingList({ active }) {
  return (
    <ul style={{ listStyle: 'none', padding: 0, margin: 0, display: 'grid', gap: '10px' }}>
      {active.map(a => (
        <li key={a.applicationId}>
          <p style={{ fontSize: '13px', fontWeight: 700, margin: '0 0 6px' }}>
            {a.meeting.teamSize}:{a.meeting.teamSize} {a.meeting.kind === 'DEPT' ? '과팅' : '학팅'} · {formatMeetingTime(a.meeting.meetAt)}
          </p>
          <ProgressSteps step={a.step} cancelReason={a.cancelReason} compact />
          <Link to={a.matchId ? `/meetings/matches/${a.matchId}` : '/meetings'} style={{ display: 'inline-block', fontSize: '12px', fontWeight: 700, marginTop: '6px' }}>
            {a.matchId ? '매칭 결과 보기 →' : '미팅 탭에서 보기 →'}
          </Link>
        </li>
      ))}
    </ul>
  )
}

// 바로가기: 실제 있는 화면만
const SHORTCUTS = [
  { to: '/timetable', label: '시간표', icon: 'timetable' },
  { to: '/timetable?view=grades', label: '학점 계산기', icon: 'grades' },
  { to: '/boards', label: '게시판', icon: 'board' },
  { to: '/meetings', label: '과팅', icon: 'meeting' },
  { to: '/meetings?kind=SCHOOL', label: '학팅', icon: 'meeting' },
]

function Shortcuts() {
  return (
    <nav aria-label="바로가기">
      <ul className="home-shortcuts">
        {SHORTCUTS.map(s => (
          <li key={s.to}>
            <Link to={s.to}><span className="home-shortcut-icon"><Icon name={s.icon} /></span>{s.label}</Link>
          </li>
        ))}
      </ul>
    </nav>
  )
}

// 모집 중 미팅: 과팅 2 + 학팅 2 (모바일 가로 스와이프, PC 4열), 기존 미팅 카드 재사용
function OpenMeetings({ data, mine, nowMs }) {
  if (data.deptTotal === 0 && data.schoolTotal === 0) {
    return <p style={{ ...muted, padding: '12px', background: '#f5f5f5' }}>새 미팅은 매주 월요일에 열려요</p>
  }
  const list = [...data.dept.map(m => ({ m, to: '/meetings' })), ...data.school.map(m => ({ m, to: '/meetings?kind=SCHOOL' }))]
  return (
    <div>
      <ul className="home-meetings" aria-label="모집 중인 미팅 목록">
        {list.map(({ m, to }) => (
          <MeetingCard key={m.meetingId} meeting={m} nowMs={nowMs} mine={mine.find(a => a.meeting.meetingId === m.meetingId)} linkTo={to} />
        ))}
      </ul>
      <p style={{ display: 'flex', gap: '16px', fontSize: '12px', fontWeight: 700, margin: '10px 0 0' }}>
        <Link to="/meetings">과팅 {data.deptTotal}개 더 보기 →</Link>
        <Link to="/meetings?kind=SCHOOL">학팅 {data.schoolTotal}개 더 보기 →</Link>
      </p>
    </div>
  )
}

// 우리 학교 게시판 미리보기: 종류마다 "게시판 이름 + 최신 글 제목", 24시간 새 글이 있으면 N
function BoardPreview({ rows }) {
  if (previewEmpty(rows)) {
    return (
      <div style={{ padding: '12px', background: '#f5f5f5' }}>
        <p style={{ ...muted, marginBottom: '10px' }}>첫 글을 남겨 보세요</p>
        <Link to="/boards?scope=SCHOOL" state={{ write: true }} className="btn btn-dark" style={{ fontSize: '13px' }}>글쓰기</Link>
      </div>
    )
  }
  const order = BOARD_TYPES.map(t => t.key)
  const sorted = [...rows].sort((a, b) => order.indexOf(a.boardType) - order.indexOf(b.boardType))
  return (
    <ul className="home-preview">
      {sorted.map(r => (
        <li key={r.boardType} style={{ borderBottom: '1px solid #eee' }}>
          <Link to={r.latest ? `/boards/${r.latest.boardId}` : `/boards?scope=SCHOOL&type=${r.boardType}`}
            style={{ display: 'flex', alignItems: 'center', gap: '10px', minHeight: '48px', color: '#0a0a0a' }}>
            <span style={{ flex: '0 0 72px', fontSize: '13px', fontWeight: 800 }}>{boardTypeLabel(r.boardType)}</span>
            <span style={{ flex: 1, minWidth: 0, fontSize: '14px', overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap', color: r.latest ? '#0a0a0a' : '#a0a0a0' }}>
              {r.latest ? r.latest.title : '아직 글이 없어요'}
            </span>
            {hasNew(r) && (
              <span aria-label={`새 글 ${r.newCount}개`} style={{ flex: '0 0 auto', width: '18px', height: '18px', borderRadius: '50%', background: '#c8102e', color: '#fff', fontSize: '11px', fontWeight: 800, display: 'inline-flex', alignItems: 'center', justifyContent: 'center' }}>N</span>
            )}
          </Link>
        </li>
      ))}
    </ul>
  )
}

// 인기글 3개: 없으면 섹션을 숨김 (오류면 오류 표시)
function PopularSection({ section, onRetry, title, id }) {
  if (!section?.error && !(section?.data?.length > 0)) return null
  return (
    <Section title={title} note="최근 7일" id={id} section={section} onRetry={onRetry}>
      {d => <BoardList boards={d} />}
    </Section>
  )
}

function BoardList({ boards }) {
  return (
    <ol style={{ listStyle: 'none', padding: 0, margin: 0 }}>
      {boards.map((b, i) => (
        <li key={b.boardId} style={{ borderBottom: '1px solid #eee' }}>
          <Link to={`/boards/${b.boardId}`} style={{ display: 'flex', alignItems: 'center', gap: '10px', minHeight: '48px', color: '#0a0a0a' }}>
            <span style={{ fontSize: '14px', fontWeight: 800, width: '14px' }}>{i + 1}</span>
            <span style={{ flex: 1, minWidth: 0 }}>
              <span style={{ display: 'block', fontSize: '14px', fontWeight: 600, overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>{b.title}</span>
              <span style={{ display: 'block', fontSize: '11px', color: '#a0a0a0' }}>
                {b.scope === 'SCHOOL' && `${boardTypeLabel(b.boardType)} · `}{writerName(b)} · ♥ {b.likeCount} · 댓글 {b.commentCount}
              </span>
            </span>
          </Link>
        </li>
      ))}
    </ol>
  )
}

// 로딩 중: 섹션 모양 그대로 회색 블록 (움직임 줄이기 설정이면 깜빡이지 않음)
function HomeSkeleton() {
  const block = (h, w = '100%') => <div className="home-skeleton" style={{ height: h, width: w, marginBottom: '12px' }} />
  return (
    <div aria-busy="true" aria-label="홈 불러오는 중" data-testid="home-skeleton">
      {block('40px', '60%')}
      {block('72px')}
      {block('132px')}
      {block('64px')}
      {block('160px')}
      {block('192px')}
    </div>
  )
}

function AdminHome({ home, onRetry }) {
  return (
    <div className="page">
      <div className="container" style={{ padding: '24px 20px 40px', maxWidth: '720px' }}>
        <p style={{ fontSize: '14px', color: '#5a5a5a', marginBottom: '16px' }}>관리자 계정은 학교가 없어서 전체 게시판 인기글만 보여요.</p>
        <div style={{ marginBottom: '20px' }}>
          <PopularSection section={home.popular} onRetry={onRetry} title="전체 인기글" id="home-popular" />
        </div>
        <Link to="/admin" className="btn btn-dark" style={{ fontSize: '13px' }}>관리자 탭으로</Link>
      </div>
    </div>
  )
}
