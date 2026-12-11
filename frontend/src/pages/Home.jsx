import { useCallback, useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { getHome } from '../api/axios'
import { useAuth } from '../contexts/AuthContext'
import Icon from '../components/Icon'
import LeaderLinkBanner from '../components/meeting/LeaderLinkBanner'
import MatchGuide from '../components/meeting/MatchGuide'
import ClassBadge from '../components/meeting/ClassBadge'
import { STEPS } from '../components/meeting/ProgressSteps'
import MiniWeekGrid from '../components/home/MiniWeekGrid'
import { BOARD_TYPES, boardTypeLabel } from '../utils/board'
import { dateBlock, deadlineLabel, formatMeetingTime, parseServerTime } from '../utils/meeting'
import { activeMeetings, classNowNext, endsInText, hasNew, hm, nextClassLine, previewEmpty, startsInText } from '../utils/home'

const DAY_NAMES = ['월', '화', '수', '목', '금', '토', '일']

/**
 * 홈 (U6, SPEC 10). GET /home 한 번 (섹션마다 { data, error }, 실패한 섹션만 "불러오지 못했어요")
 * 시안(2026-12-10) 기준
 * 모바일(1023px 이하): 대표 링크 띠 → 제한 띠 → 헤더(768px 이하만: 학교·검색·프로필) → 프로필 줄 → 스와이프 카드(어두운 지금·다음 수업 /
 *   오늘의 수업 / 내 미팅 작은 카드) → 바로가기 → 모집 중 미팅(작은 카드 2열) → 우리 학교 게시판 → 인기글
 * PC(1024px 이상) 2단 카드: 왼쪽 = 오늘의 시간표(압축 주간표 + 다음 수업 한 줄) / 모집 중 미팅 4열 / 게시판 2×2,
 *   오른쪽 = 프로필(프로필·학점 계산 버튼) / 내 미팅 / 인기글. 바로가기 줄은 없음(위쪽 메뉴·프로필 카드가 대신)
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

  // 서버(서울) 벽시계를 브라우저 Date로 옮긴 값 → getHours()가 서울 시각 (브라우저 시간대와 상관없음)
  const serverNow = new Date(nowMs + offset)
  const nowMinutes = serverNow.getHours() * 60 + serverNow.getMinutes()
  const mine = home.myMeetings?.data || []
  const active = activeMeetings(mine)
  const restriction = home.openMeetings?.data?.restriction
  const showMyMeetings = !!home.myMeetings?.error || active.length > 0
  const admin = !!home.admin
  const popularTitle = admin ? '전체 인기글' : '인기글'

  return (
    <Page>
      <MatchGuide mine={mine} />
      <LeaderLinkBanner mine={mine} />
      {restriction?.restrictedUntil && (
        <Link to="/meetings" role="alert" style={{ display: 'block', padding: '12px 14px', marginBottom: '12px', background: '#fdecee', border: '1px solid #c8102e', borderRadius: '12px', color: '#c8102e', fontSize: '14px', fontWeight: 700 }}>
          {formatMeetingTime(restriction.restrictedUntil)}까지 미팅 신청 제한 · 경고 {restriction.total}회 →
        </Link>
      )}
      <HomeHeader profile={home.profile} admin={admin} />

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

          {/* null = 이 회원에게 없는 섹션(관리자) → 그리지 않음. 실패는 { error }라서 따로 "불러오지 못했어요" */}
          {home.openMeetings && (
            <Section title="모집 중인 미팅" id="home-open-meetings" section={home.openMeetings} onRetry={load} more={{ to: '/meetings', label: '더 보기' }}>
              {d => <OpenMeetings data={d} mine={mine} nowMs={nowMs + offset} />}
            </Section>
          )}

          {home.boardPreview && (
            <Section title="우리 학교 게시판" id="home-board-preview" section={home.boardPreview} onRetry={load} more={{ to: '/boards?scope=SCHOOL', label: '더 보기' }}>
              {d => <BoardPreview rows={d} />}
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
            {showMyMeetings && (
              <Section title="내 미팅" id="home-my-meetings-pc" section={home.myMeetings} onRetry={load} more={{ to: '/meetings', label: '미팅 탭' }}>
                {() => <MyMeetingList active={active} />}
              </Section>
            )}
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
      <div className="container" style={{ padding: '0 16px 32px', maxWidth: '1240px' }}>{children}</div>
    </div>
  )
}

// 섹션: 제목 줄 + 내용. PC에서는 섹션 전체가 카드(home-section)
function Section({ title, note, id, section, onRetry, more, children }) {
  return (
    <section aria-labelledby={id} className="home-section">
      <div className="home-section-head">
        <h2 id={id}>{title}</h2>
        {note && <span style={{ fontSize: '12px', color: '#5a5a5a' }}>{note}</span>}
        {more && !section?.error && <Link to={more.to} className="home-more">{more.label}</Link>}
      </div>
      {!section || section.error ? <SectionError onRetry={onRetry} /> : children(section.data)}
    </section>
  )
}

function SectionError({ onRetry, dark }) {
  return (
    <div role="status" style={{ display: 'flex', alignItems: 'center', gap: '10px', padding: dark ? 0 : '12px', background: dark ? 'transparent' : '#f5f5f5', borderRadius: '8px', fontSize: '13px', color: dark ? '#fff' : '#5a5a5a' }}>
      <span style={{ flex: 1 }}>불러오지 못했어요</span>
      <button type="button" className={dark ? 'btn btn-outline-white' : 'btn btn-outline-dark'} style={{ fontSize: '12px' }} onClick={onRetry}>다시 시도</button>
    </div>
  )
}

const muted = { fontSize: '13px', color: '#5a5a5a', margin: 0 }

const dateLabel = (today) => {
  const [, m, d] = today.date.split('-').map(Number)
  return `${m}월 ${d}일 (${DAY_NAMES[today.dayOfWeek - 1]})`
}

// 헤더: 모바일 = 학교 이니셜 배지 + 학교 이름 + 검색(우리 학교 게시판 검색창) + 프로필 / 769px 이상 = 학교 풀네임 제목만 (배지·아이콘은 CSS로 숨김, 검색·프로필은 위쪽 바)
// 학교 이름: /home profile.schoolName → 없으면 로그인 응답 schoolName (API 추가 호출 없음). 관리자는 "UNIV3 관리자"
function HomeHeader({ profile, admin }) {
  const { member } = useAuth()
  const schoolName = admin ? 'UNIV3 관리자' : (profile?.data?.schoolName || member?.schoolName || 'UNIV3')
  return (
    <header className="home-header">
      <span aria-hidden="true" className="home-header-badge" style={{ width: '28px', height: '28px', borderRadius: '8px', background: '#0a0a0a', color: '#fff', display: 'inline-flex', alignItems: 'center', justifyContent: 'center', fontSize: '14px', fontWeight: 800 }}>
        {schoolName.trim().charAt(0)}
      </span>
      <h1>{schoolName}</h1>
      <Link to={admin ? '/boards?scope=ALL' : '/boards?scope=SCHOOL'} state={{ search: true }} className="home-icon-btn" aria-label="게시판 검색"><Icon name="search" /></Link>
      <Link to="/mypage" className="home-icon-btn" aria-label="프로필"><Icon name="my" /></Link>
    </header>
  )
}

const profileSub = (p, admin) => `${p.department || '학과 미입력'} · ${admin ? '관리자' : p.schoolVerified ? '학교 인증됨' : '학교 인증 전'}`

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
    <Link to="/mypage" aria-label={`내 프로필: ${p.name || ''}`} style={{ display: 'flex', alignItems: 'center', gap: '10px', color: '#0a0a0a' }}>
      <Avatar url={p.photoUrl} size={36} />
      <span style={{ flex: 1, minWidth: 0 }}>
        <span style={{ display: 'block', fontSize: '14px', fontWeight: 700 }}>{p.name}님</span>
        <span style={{ display: 'block', fontSize: '12px', color: '#5a5a5a' }}>{profileSub(p, admin)}</span>
      </span>
      <span style={{ color: '#a0a0a0', display: 'inline-flex' }}><Icon name="chevron" size={18} /></span>
    </Link>
  )
}

// PC 프로필 카드: 아바타·이름님·학과 · 학교 인증됨 + 프로필 / 학점 계산 버튼
function ProfileCard({ section, admin, onRetry }) {
  return (
    <section aria-label="내 프로필" className="home-section">
      {!section || section.error ? <SectionError onRetry={onRetry} /> : (
        <>
          <div style={{ display: 'flex', alignItems: 'center', gap: '10px' }}>
            <Avatar url={section.data.photoUrl} size={40} />
            <div style={{ minWidth: 0 }}>
              <p style={{ fontSize: '14px', fontWeight: 700, margin: 0 }}>{section.data.name}님</p>
              <p style={{ fontSize: '12px', color: '#5a5a5a', margin: 0 }}>{profileSub(section.data, admin)}</p>
            </div>
          </div>
          <div style={{ display: 'flex', gap: '6px', marginTop: '10px' }}>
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
      <p style={{ ...muted, color: dark ? 'rgba(255,255,255,0.75)' : '#5a5a5a', marginBottom: '10px' }}>이번 학기 시간표가 아직 없어요</p>
      <Link to="/timetable" className={dark ? 'btn btn-outline-white' : 'btn btn-dark'} style={{ fontSize: '12px' }}>시간표 넣기</Link>
    </div>
  )
}

// 스와이프 1장 (어두운 카드): 수업명 / "29분 후 수업 시작" / 아래 시각 · 장소. 수업 없음·끝·시간표 없음도 같은 크기
function ClassCard({ section, nowMinutes, onRetry }) {
  const big = { fontSize: '15px', fontWeight: 700, margin: 0, overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }
  const sub = { fontSize: '12px', opacity: 0.75, margin: '2px 0 0' }
  const foot = { fontSize: '12px', opacity: 0.75, margin: 'auto 0 0' }
  let body
  if (!section || section.error) body = <SectionError onRetry={onRetry} dark />
  else {
    const today = section.data
    const { current, next, done } = classNowNext(today.courses, nowMinutes)
    if (!today.hasTimetable) body = <NoTimetable dark />
    else if (today.courses.length === 0) body = <><p style={big}>오늘 수업 없음</p><p style={sub}>{dateLabel(today)}</p><Link to="/timetable" style={foot}>시간표 보기 →</Link></>
    else if (done) body = <><p style={big}>오늘 수업 끝</p><p style={sub}>{today.courses.length}과목 들었어요</p><Link to="/timetable" style={foot}>시간표 보기 →</Link></>
    else if (current) body = <><p style={big}>{current.name}</p><p style={sub}>수업 중 · {endsInText(current, nowMinutes)}</p><p style={foot}>{hm(current.startTime)}~{hm(current.endTime)}{current.room ? ` · ${current.room}` : ''}</p></>
    else body = <><p style={big}>{next.name}</p><p style={sub}>{startsInText(next, nowMinutes)}</p><p style={foot}>{hm(next.startTime)}{next.room ? ` · ${next.room}` : ''}</p></>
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
      <p style={{ fontSize: '14px', fontWeight: 700, margin: 0 }}>오늘의 수업</p>
      <p style={{ fontSize: '12px', color: '#5a5a5a', margin: '2px 0 0' }}>{dateLabel(today)}</p>
      {!today.hasTimetable ? <p style={{ ...muted, fontSize: '12px', marginTop: '10px' }}>시간표 없음</p>
        : today.courses.length === 0 ? <p style={{ ...muted, fontSize: '12px', marginTop: '10px' }}>오늘 수업 없음</p>
        : (
          <ol style={{ listStyle: 'none', padding: 0, margin: '8px 0 0', fontSize: '12px', lineHeight: 1.6 }}>
            {shown.map((c, i) => (
              <li key={`${c.courseId}-${i}`} style={{ whiteSpace: 'nowrap', overflow: 'hidden', textOverflow: 'ellipsis' }}>
                <span style={{ color: '#5a5a5a', marginRight: '6px' }}>{hm(c.startTime)}</span>{c.name}
              </li>
            ))}
            {today.courses.length > shown.length && <li style={{ color: '#a0a0a0' }}>+{today.courses.length - shown.length}과목</li>}
          </ol>
        )}
    </li>
  )
}

// 스와이프 3장 (작은 회색 카드): 내 미팅 / 신청 중 N → 미팅 탭
function MyMeetingMini({ section, active }) {
  return (
    <li className="home-card-mini">
      <Link to="/meetings" style={{ display: 'block', height: '100%', fontSize: '12px', color: '#5a5a5a', lineHeight: 1.5 }}>
        내 미팅<br />{section?.error ? '불러오지 못했어요' : `신청 중 ${active.length}`}
      </Link>
    </li>
  )
}

// PC: 압축 주간표 + 다음 수업 한 줄 + 온라인 과목 수
function WeekTimetable({ today, nowMinutes }) {
  if (!today.hasTimetable) return <NoTimetable />
  const { current, next } = classNowNext(today.courses, nowMinutes)
  const target = current || next
  const online = (today.weekCourses || []).filter(c => !c.times || c.times.length === 0).length
  return (
    <div>
      <MiniWeekGrid weekCourses={today.weekCourses} todayDow={today.dayOfWeek}
        highlight={target ? { courseId: target.courseId, startTime: target.startTime } : null} />
      <p style={{ fontSize: '12px', color: '#5a5a5a', margin: '8px 0 0' }} data-testid="next-class-line">
        {nextClassLine(today.courses, nowMinutes)}{online > 0 && ` · 온라인 ${online}과목`}
      </p>
    </div>
  )
}

// PC 내 미팅: "과팅 3:3 · 12/18" + 단계 표시
function MyMeetingList({ active }) {
  return (
    <ul style={{ listStyle: 'none', padding: 0, margin: 0 }}>
      {active.map(a => (
        <li key={a.applicationId}>
          <Link to={a.matchId ? `/meetings/matches/${a.matchId}` : '/meetings'} className="home-row" style={{ justifyContent: 'space-between' }}>
            <span>{a.meeting.kind === 'DEPT' ? '과팅' : '학팅'} {a.meeting.teamSize}:{a.meeting.teamSize} · {dateBlock(a.meeting.meetAt).date}</span>
            <span className="home-pill">{STEPS[a.step - 1]}</span>
          </Link>
        </li>
      ))}
    </ul>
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
    return <p style={{ ...muted, padding: '12px', background: '#f5f5f5', borderRadius: '12px' }}>새 미팅은 매주 월요일에 열려요</p>
  }
  const list = [...data.dept.map(m => ({ m, to: '/meetings' })), ...data.school.map(m => ({ m, to: '/meetings?kind=SCHOOL' }))]
  return (
    <ul className="home-meetings" aria-label="모집 중인 미팅 목록">
      {list.map(({ m, to }) => {
        const b = dateBlock(m.meetAt)
        const kind = m.kind === 'DEPT' ? '과팅' : '학팅'
        const deadline = deadlineLabel(m.applyEnd, nowMs).text
        const applied = mine.some(a => a.meeting.meetingId === m.meetingId && a.step > 0)
        const classText = m.classAtMeeting === false ? ', 공강' : m.classAtMeeting === true ? ', 수업 있어요' : ''
        return (
          <li key={m.meetingId}>
            <Link to={to} className="home-meeting" aria-label={`${kind} ${m.teamSize}:${m.teamSize}, ${formatMeetingTime(m.meetAt)}, ${deadline}${classText}${applied ? ', 신청함' : ''}`}>
              <span className="home-meeting-date" aria-hidden="true"><span>{b.day}</span><strong>{b.date}</strong></span>
              <span className="home-meeting-info" aria-hidden="true">
                <strong>{kind} {m.teamSize}:{m.teamSize}</strong>
                <span>{deadline}</span>
                <ClassBadge value={m.classAtMeeting} small />
                {applied && <span className="home-pill" style={{ marginTop: '2px', display: 'inline-block' }}>신청함</span>}
              </span>
            </Link>
          </li>
        )
      })}
    </ul>
  )
}

// 우리 학교 게시판 미리보기: 종류마다 이름 + 최신 글 제목(익명이면 "익명 · "), 24시간 새 글이 있으면 N
function BoardPreview({ rows }) {
  if (previewEmpty(rows)) {
    return (
      <div style={{ padding: '12px', background: '#f5f5f5', borderRadius: '12px' }}>
        <p style={{ ...muted, marginBottom: '10px' }}>첫 글을 남겨 보세요</p>
        <Link to="/boards?scope=SCHOOL" state={{ write: true }} className="btn btn-dark" style={{ fontSize: '13px' }}>글쓰기</Link>
      </div>
    )
  }
  const order = BOARD_TYPES.map(t => t.key)
  const sorted = [...rows].sort((a, b) => order.indexOf(a.boardType) - order.indexOf(b.boardType))
  return (
    <div className="home-box">
      <ul className="home-preview">
        {sorted.map(r => (
          <li key={r.boardType}>
            <Link to={r.latest ? `/boards/${r.latest.boardId}` : `/boards?scope=SCHOOL&type=${r.boardType}`} className="home-row">
              <span style={{ flex: '0 0 62px', fontWeight: 700 }}>{boardTypeLabel(r.boardType)}</span>
              <span className="home-row-title" style={r.latest ? undefined : { color: '#a0a0a0' }}>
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

// 인기글 3개: 제목 왼쪽, 공감 수 오른쪽. 없으면 섹션을 숨김 (오류면 오류 표시)
function PopularSection({ section, onRetry, title, id }) {
  if (!section?.error && !(section?.data?.length > 0)) return null
  return (
    <Section title={title} id={id} section={section} onRetry={onRetry}>
      {d => (
        <div className="home-box">
          <ol style={{ listStyle: 'none', padding: 0, margin: 0 }}>
            {d.map(b => (
              <li key={b.boardId}>
                <Link to={`/boards/${b.boardId}`} className="home-row" style={{ justifyContent: 'space-between' }}>
                  <span style={{ flex: 1, minWidth: 0, overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>{b.title}</span>
                  <span style={{ flex: '0 0 auto', fontSize: '12px', color: '#5a5a5a' }}>공감 {b.likeCount}</span>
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
    <div aria-busy="true" aria-label="홈 불러오는 중" data-testid="home-skeleton" style={{ paddingTop: '12px' }}>
      {block('36px', '60%')}
      {block('44px')}
      {block('112px')}
      {block('64px')}
      {block('120px')}
      {block('180px')}
    </div>
  )
}

