import { useEffect, useState } from 'react'
import { adminGetStats } from '../../api/axios'
import { useAdminViewSchool } from '../../utils/adminView'
import AdminSchoolSelect from '../AdminSchoolSelect'
import StatBars from './StatBars'
import { semesterLabel } from '../../utils/timetable'

const AI_LABEL = { PLACE_EXTRACT: '장소 추출', TIMETABLE_TEXT: '시간표 글 정리', TIMETABLE_IMAGE: '시간표 사진 인식', GROUP_INTRO: '그룹 소개', SAFETY_CHECK: '안전 검사', SELFIE_SCREEN: '셀카 선별' }

const SOURCE_LABEL = { MANUAL: '직접 입력', AI_TEXT: 'AI 글 정리', AI_IMAGE: 'AI 사진 인식', CATALOG: '우리 과 목록에서' }

const md = (iso) => { const [, m, d] = iso.split('-').map(Number); return `${m}/${d}` }
const num = (n) => (n == null ? '–' : n.toLocaleString())
const pct = (n) => (n == null ? '–' : `${n}%`)
const weekName = (w, thisWeek) => (w === thisWeek ? '이번 주' : w > thisWeek ? '다음 주' : `${md(w)} 주`)

function Tile({ label, value, sub }) {
  return (
    <div className="ui-card sm st-tile">
      <dt>{label}</dt>
      <dd>{value}{sub && <span className="ui-meta">{sub}</span>}</dd>
    </div>
  )
}

function Table({ title, note, head, rows, empty }) {
  return (
    <section className="ui-card sm st-chart">
      <header className="st-chart-head"><h3>{title}</h3></header>
      {note && <p className="ui-meta st-note">{note}</p>}
      {rows.length === 0 ? <p className="ui-meta">{empty}</p> : (
        <div className="st-scroll st-table">
          <table>
            <caption className="sr-only">{title}</caption>
            <thead><tr>{head.map(h => <th key={h} scope="col">{h}</th>)}</tr></thead>
            <tbody>{rows.map(([name, ...cells]) => <tr key={name}><th scope="row">{name}</th>{cells.map((c, i) => <td key={head[i + 1]}>{c}</td>)}</tr>)}</tbody>
          </table>
        </div>
      )}
    </section>
  )
}

/**
 * 관리자 지표 (U8): 숫자만, 회원 정보 없음
 * - 볼 학교는 홈·게시판·미팅과 같은 값을 씀. 안 고르면 전체
 * - 탈퇴 수는 학교별로 나눌 수 없고(탈퇴하면 학교를 지움), AI는 학교 구분이 없어서 항상 전체
 * - 우리 과 시간표·과목 목록(U4-6): 이번 학기 보이는 묶음·과목 수, 넣은 방법 비율, 쓰지 않기 회원 수. 학과별 세부는 없음
 */
export default function StatsPanel() {
  const [schoolId] = useAdminViewSchool(true)
  const [stats, setStats] = useState(null)
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(true)
  const [period, setPeriod] = useState('week')

  useEffect(() => {
    let alive = true
    setLoading(true)
    adminGetStats(schoolId)
      .then(r => { if (alive) { setStats(r.data); setError('') } })
      .catch(err => { if (alive) setError(err.response?.data?.message || '지표를 불러오지 못했어요.') })
      .finally(() => { if (alive) setLoading(false) })
    return () => { alive = false }
  }, [schoolId])

  const filters = (
    <div className="st-filters">
      <AdminSchoolSelect id="stats-school" className="st-select" emptyLabel="전체 학교" />
      <div className="ui-seg" role="group" aria-label="기간">
        {[['week', '최근 12주'], ['day', '최근 30일']].map(([k, l]) => (
          <button key={k} type="button" aria-pressed={period === k} onClick={() => setPeriod(k)}>{l}</button>
        ))}
      </div>
    </div>
  )
  if (error) return <div>{filters}<p role="alert" className="ui-error">{error}</p></div>
  if (!stats) return <div>{filters}<div className="loading">불러오는 중</div></div>

  const { members, weeks, days, meetingWeeks, topSchools, ai, thisWeek, timetable } = stats
  const meet = meetingWeeks.find(w => w.weekStart === thisWeek)
  const weekly = period === 'week'
  const every = weekly ? 2 : 7
  const trend = (pick) => (weekly
    ? weeks.map(w => ({ key: w.weekStart, label: md(w.weekStart), name: weekName(w.weekStart, thisWeek), values: pick(w) }))
    : days.map(d => ({ key: d.date, label: md(d.date), name: md(d.date), values: pick(d) })))
  const unit = weekly ? '주별' : '날짜별'
  const meetRows = (kind) => meetingWeeks.map(w => ({
    key: w.weekStart, label: md(w.weekStart), name: weekName(w.weekStart, thisWeek), values: [w[kind].applied, w[kind].matched],
    extra: [['모임', num(w[kind].meetings)], ['성사율', pct(w[kind].matchRate)], ['매칭 후 취소율', pct(w[kind].leaveRate)], ['함께 취소', num(w[kind].otherCanceled)]],
  }))
  const meetMax = Math.max(...meetingWeeks.flatMap(w => [w.dept.applied, w.school.applied]))
  const meetSeries = [{ name: '신청', tone: 'light' }, { name: '매칭', tone: 'dark' }]
  const failCells = (c) => [num(c.calls), num(c.failed), num(c.timeout), num(c.format), pct(c.failRate), num(c.rejected)]

  return (
    <div>
      {filters}
      <div className="st-body" aria-busy={loading}>
        <dl className="st-tiles">
          <Tile label="전체 회원" value={num(members.total)} />
          <Tile label="학교 인증 회원" value={num(members.verified)} />
          <Tile label="이번 주 가입" value={num(members.signupThisWeek)} sub={`오늘 ${num(members.signupToday)}`} />
          <Tile label="이번 주 탈퇴" value={num(members.withdrawThisWeek)} sub={members.withdrawThisWeek == null ? '전체에서만 보여요' : null} />
          <Tile label="이번 주 미팅 신청" value={num(meet.total.applied)} sub={`모임 ${num(meet.total.meetings)}`} />
          <Tile label="이번 주 매칭 성사율" value={pct(meet.total.matchRate)} sub={`과팅 ${pct(meet.dept.matchRate)} · 학팅 ${pct(meet.school.matchRate)}`} />
          <Tile label="이번 주 매칭 후 취소율" value={pct(meet.total.leaveRate)} sub={`함께 취소 ${num(meet.total.otherCanceled)}`} />
          <Tile label="오늘 AI 호출 (전체)" value={num(ai.today.calls)} sub={`실패율 ${pct(ai.today.failRate)}`} />
        </dl>

        <p className="ui-meta st-note">
          {stats.recordedFrom
            ? `${md(stats.recordedFrom)}부터 매일 기록해요. 그 전 숫자는 남아 있던 기록으로 채워서, 이미 지워진 글·댓글·신고는 빠졌을 수 있어요.`
            : '아직 매일 기록을 시작하지 않아서, 남아 있는 기록으로만 세었어요.'}
        </p>

        <div className="st-grid">
          <StatBars title={`${unit} 가입`} rows={trend(r => [r.signup])} series={[{ name: '가입', tone: 'dark' }]} labelEvery={every} />
          <StatBars title={`${unit} 글·댓글`} rows={trend(r => [r.post, r.comment])} series={[{ name: '글', tone: 'dark' }, { name: '댓글', tone: 'light' }]} labelEvery={every} />
          <StatBars title="과팅 신청·매칭" note="만나는 주 기준, 다음 주까지" rows={meetRows('dept')} series={meetSeries} max={meetMax} labelEvery={2} />
          <StatBars title="학팅 신청·매칭" note="만나는 주 기준, 다음 주까지" rows={meetRows('school')} series={meetSeries} max={meetMax} labelEvery={2} />
        </div>
        <p className="ui-meta st-note">
          성사율 = 매칭된 신청 ÷ (신청 − 짝을 찾기 전 본인 취소). 매칭 후 취소율 = 매칭된 신청 중 본인이 취소한 비율이고, 상대 취소나 대표의 링크 미등록으로 같이 취소된 건 "함께 취소"로 따로 세요.
        </p>

        {/* 좌우 세로 열로 따로 쌓아 빈칸이 안 생기게. 1열일 때 순서(경고 → 학교 → AI 호출 → AI 기능별)는 CSS order */}
        <div className="st-cols">
          <div className="st-stack">
            <Table title="경고·노쇼·신고" note="최근 12주" head={['주', '링크 미등록', '늦은 취소', '노쇼 확정', '경고 취소', '노쇼 신고', '게시판 신고']}
              rows={[...weeks].reverse().map(w => [weekName(w.weekStart, thisWeek), num(w.warningLinkMissed), num(w.warningLateCancel), num(w.warningNoShow), num(w.warningCanceled), num(w.noShowReport), num(w.report)])} />
            <StatBars title="날짜별 AI 호출" note="최근 30일. 학교 구분 없이 전체" series={[{ name: '호출', tone: 'dark' }]} labelEvery={7}
              rows={ai.days.map(d => ({ key: d.date, label: md(d.date), name: md(d.date), values: [d.count.calls],
                extra: [['실패', num(d.count.failed + d.count.timeout + d.count.format)], ['거절', num(d.count.rejected)]] }))} />
          </div>
          <div className="st-stack">
            <Table title="회원이 많은 학교" note="상위 10곳. 고른 학교와 상관없이 보여요" head={['학교', '회원']} empty="학교를 인증한 회원이 아직 없어요"
              rows={topSchools.map(s => [s.schoolName, num(s.members)])} />
            <Table title="AI 기능별" empty="최근 30일 호출이 없어요" head={['기능', '호출', '실패', '시간 초과', '형식 오류', '실패율', '거절']}
              note={`최근 30일 합계. 거절(한도 초과)은 실패율에 안 들어가요${ai.failTrackedFrom ? `. 실패는 ${md(ai.failTrackedFrom)}부터 세요` : ''}`}
              rows={ai.features.length ? [...ai.features.map(f => [AI_LABEL[f.feature] || f.feature, ...failCells(f.count)]), ['합계', ...failCells(ai.last30Days)]] : []} />
          </div>
        </div>

        {timetable && (
          <section className="st-timetable" aria-labelledby="st-timetable-title">
            <h3 id="st-timetable-title" className="st-section-title">우리 과 시간표·과목 목록 · {semesterLabel(timetable.year, timetable.term)}</h3>
            <dl className="st-tiles">
              <Tile label="회원 목록에 보이는 시간표" value={num(timetable.visibleBundles)} />
              <Tile label="회원 목록에 보이는 과목" value={num(timetable.visibleCourses)} />
              <Tile label="쓰지 않기를 켠 회원" value={num(timetable.excluded)} />
            </dl>
            <Table title="과목을 넣은 방법" note="이번 학기 회원 시간표의 과목. 관리자 등록분은 빼고 세요" head={['방법', '과목', '비율']}
              rows={timetable.sources.map(s => [SOURCE_LABEL[s.source] || s.source, num(s.courses), pct(s.rate)])} />
          </section>
        )}
      </div>
    </div>
  )
}
