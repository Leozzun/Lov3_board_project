import { useEffect, useState } from 'react'
import { useSearchParams } from 'react-router-dom'
import { getTimetables, getTimetable, getTimetableFree, deleteTimetableSemester } from '../api/axios'
import { TERMS, DAYS, semesterLabel, colorOf, toMinutes, hhmm, durationLabel } from '../utils/timetable'
import WeekGrid from '../components/timetable/WeekGrid'
import CourseSheet from '../components/timetable/CourseSheet'

/**
 * 시간표 (U4-1, 모바일 먼저, 나만 보기)
 * - 학기: 주소(?year&term)에 남김. 없으면 서버가 날짜로 정한 기본 학기
 * - 주간 표 + 시간 없는 과목 목록 + 학점 합계, 과목을 누르면 수정 창
 * - 빈 학기: 직접 추가 / 글 붙여넣기(U4-4) / 시간표 사진(U4-5)
 * - 공강 보기(U4-2): 서버가 계산한 내 빈 시간(30분 칸)을 표에 줄무늬로 + 요일별 요약 (주말은 표에 열이 없을 수 있어서 요약으로)
 */
export default function Timetable() {
  const [params, setParams] = useSearchParams()
  const [list, setList] = useState(null)            // { currentYear, currentTerm, semesters }
  const [semester, setSemester] = useState(null)    // { year, term, courses }
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [sheet, setSheet] = useState(null)          // { course } (course 없으면 새 과목)
  const [picking, setPicking] = useState(false)
  const [toast, setToast] = useState('')
  const [showFree, setShowFree] = useState(false)
  const [free, setFree] = useState(null)

  const year = Number(params.get('year')) || list?.currentYear
  const term = TERMS.some(t => t.key === params.get('term')) ? params.get('term') : list?.currentTerm

  const showToast = (msg) => { setToast(msg); setTimeout(() => setToast(''), 3000) }

  const loadList = () => getTimetables().then(r => setList(r.data)).catch(() => setError('시간표를 불러오지 못했어요.'))
  const loadSemester = () => {
    if (!year || !term) return
    setLoading(true)
    getTimetable(year, term)
      .then(r => { setSemester(r.data); setError('') })
      .catch(err => setError(err.response?.data?.message || '시간표를 불러오지 못했어요.'))
      .finally(() => setLoading(false))
  }

  useEffect(() => { loadList() }, [])
  useEffect(() => { loadSemester() }, [year, term])
  // 공강은 켰을 때만, 과목이 바뀌면 다시 계산
  useEffect(() => {
    if (!showFree || !year || !term) { setFree(null); return }
    getTimetableFree(year, term).then(r => setFree(r.data)).catch(() => setFree(null))
  }, [showFree, year, term, semester])

  const choose = (y, t) => { setParams({ year: String(y), term: t }); setPicking(false) }

  const afterSave = (msg) => { setSheet(null); showToast(msg); loadSemester(); loadList() }

  const handleDeleteSemester = async () => {
    if (!window.confirm(`${semesterLabel(year, term)} 시간표를 통째로 지울까요? 되돌릴 수 없어요.`)) return
    try {
      await deleteTimetableSemester(year, term)
      showToast('학기를 지웠어요')
      loadSemester(); loadList()
    } catch (err) {
      showToast(err.response?.data?.message || '지우지 못했어요.')
    }
  }

  if (!list) return <div className="page loading">{error || '불러오는 중'}</div>

  const courses = semester?.courses || []
  const timed = courses.filter(c => c.times.length > 0)
  const untimed = courses.filter(c => c.times.length === 0)
  const credits = courses.reduce((n, c) => n + Number(c.credit), 0)
  const years = Array.from(new Set([list.currentYear + 1, list.currentYear, list.currentYear - 1, list.currentYear - 2, list.currentYear - 3,
    ...list.semesters.map(s => s.year)])).sort((a, b) => b - a)

  return (
    <div className="page">
      <div className="container" style={{ padding: '16px 16px 48px', maxWidth: '800px' }}>
        {/* 학기 */}
        <div style={{ display: 'flex', alignItems: 'center', gap: '8px', marginBottom: '12px', flexWrap: 'wrap' }}>
          <button type="button" onClick={() => setPicking(p => !p)} aria-expanded={picking}
            style={{ minHeight: '44px', padding: '0 4px', border: 'none', background: 'none', fontSize: '20px', fontWeight: 800, cursor: 'pointer' }}>
            {semesterLabel(year, term)} ▾
          </button>
          <span style={{ fontSize: '13px', color: '#5a5a5a' }}>{courses.length}과목 · {credits}학점</span>
          <span style={{ flex: 1 }} />
          <button type="button" onClick={() => setSheet({})} className="btn btn-dark" style={{ fontSize: '12px', padding: '10px 16px', minHeight: '44px' }}>+ 과목</button>
        </div>

        {picking && (
          <div style={{ padding: '12px', background: '#f5f5f5', marginBottom: '16px' }}>
            {list.semesters.length > 0 && (
              <>
                <p style={{ fontSize: '12px', fontWeight: 700, marginBottom: '8px' }}>내 학기</p>
                <div className="board-type-chips" style={{ marginBottom: '12px', flexWrap: 'wrap' }}>
                  {list.semesters.map(s => (
                    <button key={`${s.year}-${s.term}`} type="button" aria-pressed={s.year === year && s.term === term} onClick={() => choose(s.year, s.term)}>
                      {semesterLabel(s.year, s.term)} ({s.courseCount})
                    </button>
                  ))}
                </div>
              </>
            )}
            <p style={{ fontSize: '12px', fontWeight: 700, marginBottom: '8px' }}>다른 학기</p>
            <div style={{ display: 'flex', gap: '8px', flexWrap: 'wrap' }}>
              <label className="sr-only" htmlFor="tt-year">연도</label>
              <select id="tt-year" value={year} onChange={e => choose(Number(e.target.value), term)} style={{ minHeight: '44px', padding: '0 8px' }}>
                {years.map(y => <option key={y} value={y}>{y}년</option>)}
              </select>
              <label className="sr-only" htmlFor="tt-term">학기</label>
              <select id="tt-term" value={term} onChange={e => choose(year, e.target.value)} style={{ minHeight: '44px', padding: '0 8px' }}>
                {TERMS.map(t => <option key={t.key} value={t.key}>{t.label}</option>)}
              </select>
              {(year !== list.currentYear || term !== list.currentTerm) && (
                <button type="button" className="board-small-btn" style={{ minHeight: '44px' }} onClick={() => choose(list.currentYear, list.currentTerm)}>이번 학기로</button>
              )}
            </div>
          </div>
        )}

        {loading ? (
          <div className="loading">불러오는 중</div>
        ) : error ? (
          <p role="alert" style={{ fontSize: '14px', color: '#c8102e' }}>{error}</p>
        ) : courses.length === 0 ? (
          <div style={{ padding: '24px 0' }}>
            <p style={{ fontSize: '15px', fontWeight: 700, marginBottom: '6px' }}>아직 과목이 없어요</p>
            <p style={{ fontSize: '13px', color: '#5a5a5a', marginBottom: '20px' }}>시간표는 나만 볼 수 있어요. 미팅에서는 과목 없이 빈 시간만 쓰여요.</p>
            <div style={{ display: 'grid', gap: '8px' }}>
              <button type="button" className="btn btn-dark" style={{ minHeight: '52px', fontSize: '14px' }} onClick={() => setSheet({})}>직접 추가</button>
              <button type="button" className="btn btn-outline-dark" disabled style={{ minHeight: '52px', fontSize: '14px', opacity: 0.45 }}>글 붙여넣기 (준비 중)</button>
              <button type="button" className="btn btn-outline-dark" disabled style={{ minHeight: '52px', fontSize: '14px', opacity: 0.45 }}>시간표 사진 (준비 중)</button>
            </div>
          </div>
        ) : (
          <>
            <div style={{ display: 'flex', justifyContent: 'flex-end', marginBottom: '8px' }}>
              <button type="button" className="board-small-btn" aria-pressed={showFree} onClick={() => setShowFree(v => !v)}
                style={{ minHeight: '36px', ...(showFree ? { background: '#0a0a0a', color: '#fff', borderColor: '#0a0a0a' } : {}) }}>
                공강 보기
              </button>
            </div>
            {timed.length > 0 && <WeekGrid courses={timed} onSelect={c => setSheet({ course: c })} free={showFree ? free : null} />}
            {showFree && free && <FreeSummary free={free} />}
            {timed.some(c => c.overlapWith.length > 0) && (
              <p role="status" style={{ fontSize: '12px', color: '#8a3b0a', marginTop: '8px' }}>⚠ 표시된 과목은 다른 과목과 시간이 겹쳐요.</p>
            )}
            {untimed.length > 0 && (
              <div style={{ marginTop: '20px' }}>
                <p style={{ fontSize: '12px', fontWeight: 700, color: '#5a5a5a', marginBottom: '8px' }}>시간 없는 과목</p>
                <ul style={{ listStyle: 'none', padding: 0, margin: 0, display: 'grid', gap: '6px' }}>
                  {untimed.map(c => (
                    <li key={c.courseId}>
                      <button type="button" onClick={() => setSheet({ course: c })}
                        style={{ width: '100%', minHeight: '44px', textAlign: 'left', padding: '10px 12px', border: 'none', cursor: 'pointer', background: colorOf(c.colorIndex).bg, color: colorOf(c.colorIndex).fg, fontWeight: 700 }}>
                        {c.name} <span style={{ fontWeight: 400 }}>· {Number(c.credit)}학점{c.major ? ' · 전공' : ''}</span>
                      </button>
                    </li>
                  ))}
                </ul>
              </div>
            )}
            <div style={{ marginTop: '32px', textAlign: 'right' }}>
              <button type="button" className="board-small-btn danger" onClick={handleDeleteSemester}>이 학기 지우기</button>
            </div>
          </>
        )}
      </div>

      {sheet && (
        <CourseSheet year={year} term={term} course={sheet.course} courses={courses}
          onClose={() => setSheet(null)} onSaved={afterSave} />
      )}
      {toast && <div className="toast">{toast}</div>}
    </div>
  )
}

// 요일별 공강 요약 (U4-2). 예: "월 09:00~10:00 (1시간), 11:30~22:00 (10시간 30분)", 수업이 없는 날은 "종일"
function FreeSummary({ free }) {
  const rangeOf = (d) => (d >= 6 ? [free.rules.weekendStart, free.rules.weekendEnd] : [free.rules.weekdayStart, free.rules.weekdayEnd])
  return (
    <div style={{ marginTop: '16px', padding: '12px 14px', background: '#f5f5f5' }}>
      <p style={{ fontSize: '12px', fontWeight: 700, marginBottom: '8px' }}>공강 (평일 {hhmm(free.rules.weekdayStart)}~{hhmm(free.rules.weekdayEnd)}, 주말 {hhmm(free.rules.weekendStart)}~{hhmm(free.rules.weekendEnd)}, {free.rules.unitMinutes}분 단위)</p>
      <ul style={{ listStyle: 'none', padding: 0, margin: 0, fontSize: '13px', lineHeight: 1.8 }}>
        {free.days.map(({ dayOfWeek, free: ranges }) => {
          const [from, to] = rangeOf(dayOfWeek)
          const whole = ranges.length === 1 && hhmm(ranges[0].start) === hhmm(from) && hhmm(ranges[0].end) === hhmm(to)
          return (
            <li key={dayOfWeek}>
              <strong style={{ display: 'inline-block', width: '22px' }}>{DAYS[dayOfWeek - 1]}</strong>
              {ranges.length === 0 ? '없음' : whole ? '종일'
                : ranges.map(r => `${hhmm(r.start)}~${hhmm(r.end)} (${durationLabel(toMinutes(r.end) - toMinutes(r.start))})`).join(', ')}
            </li>
          )
        })}
      </ul>
    </div>
  )
}

