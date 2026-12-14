import { useEffect, useRef, useState } from 'react'
import { useSearchParams } from 'react-router-dom'
import { getTimetables, getTimetable, deleteTimetableSemester } from '../api/axios'
import { TERMS, semesterLabel, colorOf } from '../utils/timetable'
import WeekGrid from '../components/timetable/WeekGrid'
import CourseSheet from '../components/timetable/CourseSheet'
import GradesView from '../components/timetable/GradesView'
import PasteSheet from '../components/timetable/PasteSheet'
import PhotoSheet from '../components/timetable/PhotoSheet'
import Icon from '../components/Icon'

/**
 * 시간표 (U4-1, 모바일 먼저, 나만 보기)
 * - 학기: 주소(?year&term)에 남김. 없으면 서버가 날짜로 정한 기본 학기
 * - 주간 표 + 시간 없는 과목 목록 + 학점 합계, 과목을 누르면 수정 창
 * - 빈 학기: 직접 추가 / 글 붙여넣기(U4-4) / 시간표 사진(U4-5) — AI 초안 → 미리보기 → 한 번에 저장
 * - 위쪽 "시간표 | 학점" 전환 (?view=grades): 학점 계산기(U4-3)
 */
// 시간표 위 버튼(붙여넣기·사진·+ 과목 + 휴지통): 모바일에서도 한 줄에 들어가게 작게 (높이 36px, 글자 12px)
const TOOL_BTN = { fontSize: '12px', padding: '0 10px', height: '36px', minHeight: '36px', whiteSpace: 'nowrap', letterSpacing: 0, gap: '3px' }

export default function Timetable() {
  const [params, setParams] = useSearchParams()
  const [list, setList] = useState(null)            // { currentYear, currentTerm, semesters }
  const [semester, setSemester] = useState(null)    // { year, term, courses }
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [sheet, setSheet] = useState(null)          // { course } (course 없으면 새 과목)
  const [picking, setPicking] = useState(false)
  const [pasting, setPasting] = useState(false)
  const [photo, setPhoto] = useState(false)
  const [toast, setToast] = useState('')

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
  // 학점 화면에서 과목을 넣고 시간표로 돌아오면 다시 불러옴
  const viewParam = params.get('view')
  const prevView = useRef(viewParam)
  useEffect(() => {
    if (prevView.current === 'grades' && viewParam !== 'grades') { loadList(); loadSemester() }
    prevView.current = viewParam
  }, [viewParam])

  const view = params.get('view') === 'grades' ? 'grades' : 'timetable'
  const setView = (v) => setParams(v === 'grades' ? { view: 'grades' } : (params.get('year') ? { year: params.get('year'), term: params.get('term') } : {}))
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
        <div className="board-type-chips" role="tablist" aria-label="시간표·학점" style={{ marginBottom: '12px' }}>
          {[{ key: 'timetable', label: '시간표' }, { key: 'grades', label: '학점' }].map(v => (
            <button key={v.key} type="button" role="tab" aria-selected={view === v.key} aria-pressed={view === v.key} onClick={() => setView(v.key)}
              style={{ minHeight: '44px', padding: '0 20px' }}>{v.label}</button>
          ))}
        </div>

        {view === 'grades' ? (
          <GradesView currentYear={list.currentYear} currentTerm={list.currentTerm} showToast={showToast} />
        ) : (<>
        {/* 학기 + 버튼: 좁은 화면은 버튼 셋이 한 묶음으로 다음 줄로 (버튼끼리는 절대 안 나뉨, 2026-12-10) */}
        <div style={{ display: 'flex', alignItems: 'center', columnGap: '8px', rowGap: '6px', marginBottom: '12px', flexWrap: 'wrap' }}>
          <div style={{ display: 'flex', alignItems: 'center', gap: '8px', minWidth: 0 }}>
            <button type="button" onClick={() => setPicking(p => !p)} aria-expanded={picking}
              style={{ minHeight: '44px', padding: '0 4px', border: 'none', background: 'none', fontSize: '20px', fontWeight: 800, cursor: 'pointer', whiteSpace: 'nowrap' }}>
              {semesterLabel(year, term)} ▾
            </button>
            <span style={{ fontSize: '13px', color: '#5a5a5a', whiteSpace: 'nowrap' }}>{courses.length}과목 · {credits}학점</span>
          </div>
          <div style={{ display: 'flex', gap: '6px', flexWrap: 'nowrap', marginLeft: 'auto' }}>
            <button type="button" onClick={() => setPasting(true)} className="btn btn-outline-dark" style={TOOL_BTN}>붙여넣기</button>
            <button type="button" onClick={() => setPhoto(true)} className="btn btn-outline-dark" style={TOOL_BTN}>사진<span style={{ fontSize: '10px', fontWeight: 700, color: '#8a3b0a', background: '#fff1dc', border: '1px solid #f5c98a', padding: '0 3px', lineHeight: '14px' }}>베타</span></button>
            <button type="button" onClick={() => setSheet({})} className="btn btn-dark" style={TOOL_BTN}>+ 과목</button>
            {courses.length > 0 && (
              <button type="button" onClick={handleDeleteSemester} aria-label="이 학기 지우기" title="이 학기 지우기"
                style={{ width: '36px', height: '36px', minWidth: '36px', marginLeft: '8px', padding: 0, display: 'inline-flex', alignItems: 'center', justifyContent: 'center', border: '1px solid #e8a5ad', background: '#fff', color: '#c8102e', borderRadius: '2px', cursor: 'pointer' }}>
                <Icon name="trash" size={18} />
              </button>
            )}
          </div>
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
            <p style={{ fontSize: '13px', color: '#5a5a5a', marginBottom: '20px' }}>시간표는 나만 볼 수 있어요. 미팅에서는 모임 시각에 내 수업이 있는지만 확인해요.</p>
            <div style={{ display: 'grid', gap: '8px' }}>
              <button type="button" className="btn btn-dark" style={{ minHeight: '52px', fontSize: '14px' }} onClick={() => setSheet({})}>직접 추가</button>
              <button type="button" className="btn btn-outline-dark" style={{ minHeight: '52px', fontSize: '14px' }} onClick={() => setPasting(true)}>글 붙여넣기 (AI로 정리)</button>
              <button type="button" className="btn btn-outline-dark" style={{ minHeight: '52px', fontSize: '14px' }} onClick={() => setPhoto(true)}>시간표 사진 (AI로 읽기)<span style={{ fontSize: '10px', fontWeight: 700, color: '#8a3b0a', background: '#fff1dc', border: '1px solid #f5c98a', padding: '1px 4px', marginLeft: '4px', verticalAlign: 'middle' }}>베타</span></button>
            </div>
          </div>
        ) : (
          <>
            {timed.length > 0 && <WeekGrid courses={timed} onSelect={c => setSheet({ course: c })} />}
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
          </>
        )}
        </>)}
      </div>

      {sheet && (
        <CourseSheet year={year} term={term} course={sheet.course} courses={courses}
          onClose={() => setSheet(null)} onSaved={afterSave} />
      )}
      {pasting && (
        <PasteSheet year={year} term={term} existingCourses={courses}
          onClose={() => setPasting(false)} onSaved={(msg) => { setPasting(false); afterSave(msg) }}
          onDirect={() => { setPasting(false); setSheet({}) }} />
      )}
      {photo && (
        <PhotoSheet year={year} term={term} existingCourses={courses}
          onClose={() => setPhoto(false)} onSaved={(msg) => { setPhoto(false); afterSave(msg) }}
          onDirect={() => { setPhoto(false); setSheet({}) }} onPaste={() => { setPhoto(false); setPasting(true) }} />
      )}
      {toast && <div className="toast">{toast}</div>}
    </div>
  )
}
