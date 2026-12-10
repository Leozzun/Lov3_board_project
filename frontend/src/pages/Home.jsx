import { useCallback, useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { getHome } from '../api/axios'
import { useAuth } from '../contexts/AuthContext'
import LeaderLinkBanner from '../components/meeting/LeaderLinkBanner'
import MatchGuide from '../components/meeting/MatchGuide'
import ProgressSteps from '../components/meeting/ProgressSteps'
import { boardTypeLabel, writerName } from '../utils/board'
import { dateBlock, deadlineLabel, formatMeetingTime, parseServerTime } from '../utils/meeting'
import { activeMeetings, classNowNext, hm } from '../utils/home'

/**
 * 홈 (U6, SPEC 10). GET /home 한 번으로 섹션을 받음 (섹션마다 { data, error }, 실패한 섹션만 "불러오지 못했어요")
 * 순서: 대표 링크 띠 → 신청 제한 띠 → 오늘 시간표 → 내 미팅 → 모집 중 과팅·학팅 → 우리 학교 인기글 → 우리 학교 최신글
 * - 내 미팅은 /home 응답으로 링크 띠·매칭 안내 창에 넘김 (홈에서 /meetings/my를 따로 부르지 않음)
 * - 관리자(학교 없음): 전체 인기글 + 관리자 탭 바로가기
 */
export default function Home() {
  const { member } = useAuth()
  const [home, setHome] = useState(null)
  const [failed, setFailed] = useState(false)
  const [offset, setOffset] = useState(0)          // 서버 시각 - 브라우저 시각 (ms)
  const [nowMs, setNowMs] = useState(Date.now())

  const load = useCallback(() => {
    setFailed(false)
    getHome()
      .then(r => {
        setHome(r.data)
        setOffset(parseServerTime(r.data.now).getTime() - Date.now())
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
  if (!home) return <Page><p style={{ color: '#a0a0a0', fontSize: '14px' }}>불러오는 중…</p></Page>

  const serverNowMs = nowMs + offset
  if (home.admin) return <AdminHome home={home} onRetry={load} />

  const mine = home.myMeetings?.data || []
  const restriction = home.openMeetings?.data?.restriction
  return (
    <Page>
      <MatchGuide mine={mine} />
      <LeaderLinkBanner mine={mine} />
      {restriction?.restrictedUntil && (
        <Link to="/meetings" role="alert" style={{ display: 'block', padding: '12px 14px', marginBottom: '16px', background: '#fdecee', border: '1px solid #c8102e', color: '#c8102e', fontSize: '14px', fontWeight: 700 }}>
          {formatMeetingTime(restriction.restrictedUntil)}까지 미팅 신청 제한 · 경고 {restriction.total}회 →
        </Link>
      )}
      {member?.schoolName && <p style={{ fontSize: '12px', fontWeight: 700, letterSpacing: '1px', color: '#a0a0a0', marginBottom: '16px' }}>{member.schoolName}</p>}

      <Section title="오늘 시간표" id="home-timetable" section={home.timetable} onRetry={load}>
        {d => <TodayTimetable today={d} serverNow={new Date(serverNowMs)} />}
      </Section>

      {(home.myMeetings?.error || activeMeetings(mine).length > 0) && (
        <Section title="내 미팅" id="home-my-meetings" section={home.myMeetings} onRetry={load} more={{ to: '/meetings', label: '미팅 탭' }}>
          {d => <MyMeetings mine={activeMeetings(d)} nowMs={serverNowMs} />}
        </Section>
      )}

      <Section title="모집 중 과팅·학팅" id="home-open-meetings" section={home.openMeetings} onRetry={load}>
        {d => <OpenMeetings data={d} nowMs={serverNowMs} />}
      </Section>

      {(home.popular?.error || home.popular?.data?.length > 0) && (
        <Section title="우리 학교 인기글" note="최근 7일" id="home-popular" section={home.popular} onRetry={load}>
          {d => <BoardList boards={d} numbered />}
        </Section>
      )}

      <Section title="우리 학교 최신글" id="home-latest" section={home.latest} onRetry={load}
        more={home.latest?.data?.length > 0 ? { to: '/boards?scope=SCHOOL', label: '게시판 더 보기' } : null}>
        {d => d.length > 0 ? <BoardList boards={d} /> : (
          <div style={{ padding: '8px 0' }}>
            <p style={{ fontSize: '14px', color: '#5a5a5a', marginBottom: '10px' }}>첫 글을 남겨 보세요</p>
            <Link to="/boards?scope=SCHOOL" state={{ write: true }} className="btn btn-dark" style={{ fontSize: '13px' }}>글쓰기</Link>
          </div>
        )}
      </Section>
    </Page>
  )
}

function Page({ children }) {
  return (
    <div className="page">
      <div className="container" style={{ padding: '24px 20px 40px', maxWidth: '720px' }}>{children}</div>
    </div>
  )
}

// 섹션 틀: 실패면 그 자리만 오류, 아니면 children(data)
function Section({ title, note, id, section, onRetry, more, children }) {
  return (
    <section aria-labelledby={id} style={{ marginBottom: '28px' }}>
      <div style={{ display: 'flex', alignItems: 'baseline', gap: '8px', marginBottom: '10px' }}>
        <h2 id={id} style={{ fontSize: '15px', fontWeight: 800, margin: 0 }}>{title}</h2>
        {note && <span style={{ fontSize: '12px', color: '#a0a0a0' }}>{note}</span>}
        {more && !section?.error && <Link to={more.to} style={{ marginLeft: 'auto', fontSize: '12px', fontWeight: 700 }}>{more.label} →</Link>}
      </div>
      {section?.error || !section ? (
        <div role="status" style={{ display: 'flex', alignItems: 'center', gap: '10px', padding: '12px', background: '#f5f5f5', fontSize: '13px', color: '#5a5a5a' }}>
          <span style={{ flex: 1 }}>불러오지 못했어요</span>
          <button type="button" className="btn btn-outline-dark" style={{ fontSize: '12px' }} onClick={onRetry}>다시 시도</button>
        </div>
      ) : children(section.data)}
    </section>
  )
}

function TodayTimetable({ today, serverNow }) {
  if (!today.hasTimetable) {
    return (
      <div style={{ padding: '12px', background: '#f5f5f5' }}>
        <p style={{ fontSize: '14px', color: '#5a5a5a', marginBottom: '10px' }}>이번 학기 시간표가 아직 없어요</p>
        <Link to="/timetable" className="btn btn-dark" style={{ fontSize: '13px' }}>시간표 넣기</Link>
      </div>
    )
  }
  if (today.courses.length === 0) {
    return <p style={{ padding: '12px', background: '#f5f5f5', fontSize: '14px', color: '#5a5a5a', margin: 0 }}>오늘 수업 없음</p>
  }
  // serverNow는 서버(서울) 벽시계를 브라우저 Date로 옮긴 값 → getHours()가 서울 시각 (브라우저 시간대와 상관없음)
  const nowMinutes = serverNow.getHours() * 60 + serverNow.getMinutes()
  const { current, next, done } = classNowNext(today.courses, nowMinutes)
  if (done) return <p style={{ padding: '12px', background: '#f5f5f5', fontSize: '14px', color: '#5a5a5a', margin: 0 }}>오늘 수업 끝 · {today.courses.length}과목</p>
  return (
    <ul style={{ listStyle: 'none', padding: 0, margin: 0, display: 'grid', gap: '8px' }}>
      {current && <ClassRow label="지금" course={current} strong />}
      {next && <ClassRow label="다음" course={next} />}
    </ul>
  )
}

function ClassRow({ label, course, strong }) {
  return (
    <li style={{ display: 'flex', alignItems: 'center', gap: '12px', padding: '12px', border: strong ? '2px solid #0a0a0a' : '1px solid #e0e0e0' }}>
      <span style={{ fontSize: '12px', fontWeight: 800, color: strong ? '#c8102e' : '#5a5a5a', width: '28px' }}>{label}</span>
      <span style={{ flex: 1, minWidth: 0 }}>
        <span style={{ display: 'block', fontSize: '15px', fontWeight: 700 }}>{course.name}</span>
        <span style={{ display: 'block', fontSize: '12px', color: '#5a5a5a' }}>{hm(course.startTime)}~{hm(course.endTime)}{course.room ? ` · ${course.room}` : ''}</span>
      </span>
    </li>
  )
}

function MyMeetings({ mine, nowMs }) {
  return (
    <ul style={{ listStyle: 'none', padding: 0, margin: 0, display: 'grid', gap: '8px' }}>
      {mine.map(a => {
        const deadline = a.status === 'WAITING' ? deadlineLabel(a.meeting.applyEnd, nowMs) : null
        return (
          <li key={a.applicationId} style={{ padding: '12px', background: '#f5f5f5' }}>
            <p style={{ fontSize: '13px', fontWeight: 700, marginBottom: '8px' }}>
              {a.meeting.teamSize}:{a.meeting.teamSize} {a.meeting.kind === 'DEPT' ? '과팅' : '학팅'} · {formatMeetingTime(a.meeting.meetAt)}
              {deadline && <span style={{ fontWeight: 400, color: '#8a3b0a' }}> · {deadline.text}</span>}
            </p>
            <ProgressSteps step={a.step} cancelReason={a.cancelReason} compact />
            {a.matchId && <Link to={`/meetings/matches/${a.matchId}`} style={{ display: 'inline-block', fontSize: '12px', fontWeight: 700, marginTop: '8px' }}>매칭 결과 보기 →</Link>}
          </li>
        )
      })}
    </ul>
  )
}

function OpenMeetings({ data, nowMs }) {
  if (data.deptTotal === 0 && data.schoolTotal === 0) {
    return <p style={{ padding: '12px', background: '#f5f5f5', fontSize: '14px', color: '#5a5a5a', margin: 0 }}>새 미팅은 매주 월요일에 열려요</p>
  }
  return (
    <div style={{ display: 'grid', gap: '14px' }}>
      <KindList label="과팅" list={data.dept} total={data.deptTotal} to="/meetings" nowMs={nowMs} />
      <KindList label="학팅" list={data.school} total={data.schoolTotal} to="/meetings?kind=SCHOOL" nowMs={nowMs} />
    </div>
  )
}

function KindList({ label, list, total, to, nowMs }) {
  return (
    <div>
      <div style={{ display: 'flex', alignItems: 'baseline', marginBottom: '6px' }}>
        <h3 style={{ fontSize: '13px', fontWeight: 700, margin: 0 }}>{label} <span style={{ color: '#a0a0a0', fontWeight: 400 }}>{total}개</span></h3>
        {total > 0 && <Link to={to} style={{ marginLeft: 'auto', fontSize: '12px', fontWeight: 700 }}>{label} 더 보기 →</Link>}
      </div>
      {total === 0 ? <p style={{ fontSize: '13px', color: '#a0a0a0', margin: 0 }}>모집 중인 {label}이 없어요</p> : (
        <ul style={{ listStyle: 'none', padding: 0, margin: 0, display: 'grid', gap: '6px' }}>
          {list.map(m => {
            const block = dateBlock(m.meetAt)
            const deadline = deadlineLabel(m.applyEnd, nowMs)
            return (
              <li key={m.meetingId}>
                <Link to={to} style={{ display: 'flex', alignItems: 'center', gap: '12px', padding: '10px 12px', border: '1px solid #e0e0e0', color: '#0a0a0a', minHeight: '44px' }}>
                  <span style={{ fontSize: '13px', fontWeight: 800, width: '76px' }}>{block.date}({block.day}) {block.time}</span>
                  <span style={{ flex: 1, fontSize: '14px', fontWeight: 700 }}>
                    {m.teamSize}:{m.teamSize}{m.kind === 'SCHOOL' && m.schools ? ` · ${m.schools.map(s => s.schoolName).join(' × ')}` : ''}
                  </span>
                  <span style={{ fontSize: '12px', fontWeight: 700, color: deadline.urgent ? '#c8102e' : '#8a3b0a' }}>{deadline.text}</span>
                </Link>
              </li>
            )
          })}
        </ul>
      )}
    </div>
  )
}

function BoardList({ boards, numbered }) {
  return (
    <ol style={{ listStyle: 'none', padding: 0, margin: 0 }}>
      {boards.map((b, i) => (
        <li key={b.boardId} style={{ borderBottom: '1px solid #eee' }}>
          <Link to={`/boards/${b.boardId}`} style={{ display: 'flex', alignItems: 'center', gap: '10px', minHeight: '48px', color: '#0a0a0a' }}>
            {numbered && <span style={{ fontSize: '14px', fontWeight: 800, width: '14px' }}>{i + 1}</span>}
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

function AdminHome({ home, onRetry }) {
  return (
    <Page>
      <p style={{ fontSize: '14px', color: '#5a5a5a', marginBottom: '16px' }}>관리자 계정은 학교가 없어서 전체 게시판 인기글만 보여요.</p>
      {(home.popular?.error || home.popular?.data?.length > 0) && (
        <Section title="전체 인기글" note="최근 7일" id="home-popular" section={home.popular} onRetry={onRetry}>
          {d => <BoardList boards={d} numbered />}
        </Section>
      )}
      <Link to="/admin" className="btn btn-dark" style={{ fontSize: '13px' }}>관리자 탭으로</Link>
    </Page>
  )
}
