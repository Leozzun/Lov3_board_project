import { useEffect, useRef, useState } from 'react'
import { useSearchParams } from 'react-router-dom'
import { getTimetables, getTimetable, deleteTimetableSemester, getTimetableShare, updateTimetableShare, getSharedTimetables } from '../api/axios'
import { TERMS, semesterLabel, colorOf } from '../utils/timetable'
import { CONSENT, isShareable } from '../utils/timetableShare'
import { useAuth } from '../contexts/AuthContext'
import WeekGrid from '../components/timetable/WeekGrid'
import CourseSheet from '../components/timetable/CourseSheet'
import GradesView from '../components/timetable/GradesView'
import PasteSheet from '../components/timetable/PasteSheet'
import PhotoSheet from '../components/timetable/PhotoSheet'
import ShareBar from '../components/timetable/ShareBar'
import SharedSheet from '../components/timetable/SharedSheet'
import Icon from '../components/Icon'
import Segmented from '../components/ui/Segmented'
import Toast, { useToast } from '../components/ui/Toast'
import { useConfirm } from '../components/ui/ConfirmDialog'

/**
 * 시간표 (U4-1, 모바일 먼저)
 * - 학기: 주소(?year&term)에 남김. 없으면 서버가 날짜로 정한 기본 학기
 * - 주간 표 + 시간 없는 과목 목록 + 학점 합계, 과목을 누르면 수정 창
 * - 빈 학기: 직접 추가 / 글 붙여넣기(U4-4) / 시간표 사진(U4-5) — AI 초안 → 미리보기 → 한 번에 저장
 * - 위쪽 "시간표 | 학점" 세그먼트 (?view=grades): 학점 계산기(U4-3)
 * - 공유(U4-6): 이번 학기부터만. 빈 학기는 맨 위 "우리 과 시간표 가져오기", 과목이 있으면 버튼 아래 한 줄(ShareBar). 동의 창은 아직 안 물어본 회원에게 과목이 있을 때 한 번. 관리자는 학교가 없어서 안 보임
 * - 2026-12-15 B안: 주간 표는 유리 카드 하나, 과목 칸은 파스텔(흑백의 예외) + 테두리, 이번 학기면 오늘 지금(없으면 다음) 수업 칸만 검정
 */
// 시간표 위 버튼(붙여넣기·사진·+ 과목 + 휴지통): 모바일에서도 한 줄에 들어가게 작게 (높이 36px)
const TOOL_BTN = { padding: '0 10px', whiteSpace: 'nowrap', gap: '4px' }

export default function Timetable() {
  const [confirmEl, confirm] = useConfirm()
  const [params, setParams] = useSearchParams()
  const [list, setList] = useState(null)            // { currentYear, currentTerm, semesters }
  const [semester, setSemester] = useState(null)    // { year, term, courses }
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [sheet, setSheet] = useState(null)          // { course } (course 없으면 새 과목)
  const [picking, setPicking] = useState(false)
  const [pasting, setPasting] = useState(false)
  const [photo, setPhoto] = useState(false)
  const [toast, showToast] = useToast()
  const { isAdmin } = useAuth()
  const [share, setShare] = useState(null)          // 공유 상태 (못 불러오면 null → 공유 칸만 안 보임)
  const [sharedCount, setSharedCount] = useState(null)
  const [sharing, setSharing] = useState(false)     // 스위치 저장 중
  const [browsing, setBrowsing] = useState(false)   // 우리 과 시간표 창
  const asked = useRef(false)
  const mounted = useRef(true)
  useEffect(() => { mounted.current = true; return () => { mounted.current = false } }, [])

  const year = Number(params.get('year')) || list?.currentYear
  const term = TERMS.some(t => t.key === params.get('term')) ? params.get('term') : list?.currentTerm
  const shareable = !!list && !isAdmin && isShareable(year, term, list.currentYear, list.currentTerm)

  const loadList = () => getTimetables().then(r => setList(r.data)).catch(() => setError('시간표를 불러오지 못했어요.'))
  const loadSemester = () => {
    if (!year || !term) return
    setLoading(true)
    getTimetable(year, term)
      .then(r => { setSemester(r.data); setError('') })
      .catch(err => setError(err.response?.data?.message || '시간표를 불러오지 못했어요.'))
      .finally(() => setLoading(false))
  }

  // 공유 상태와 우리 과 시간표 개수. 실패해도 시간표는 그대로 보임
  const semesterKey = useRef('')
  semesterKey.current = `${year}-${term}`
  const loadShare = () => {
    if (!shareable) return
    getTimetableShare().then(r => setShare(r.data)).catch(() => {})
    loadSharedCount()
  }
  const loadSharedCount = () => {
    const key = semesterKey.current
    getSharedTimetables(year, term).then(r => r.data.timetables.length).catch(() => null)
      .then(n => { if (semesterKey.current === key) setSharedCount(n) })
  }

  useEffect(() => { loadList() }, [])
  useEffect(() => { setSharedCount(null); loadShare() }, [year, term, shareable])
  useEffect(() => { loadSemester() }, [year, term])
  // 학점 화면에서 과목을 넣고 시간표로 돌아오면 다시 불러옴
  const viewParam = params.get('view')
  const prevView = useRef(viewParam)
  useEffect(() => {
    if (prevView.current === 'grades' && viewParam !== 'grades') { loadList(); loadSemester(); loadShare() }
    prevView.current = viewParam
  }, [viewParam])

  const view = params.get('view') === 'grades' ? 'grades' : 'timetable'
  const setView = (v) => setParams(v === 'grades' ? { view: 'grades' } : (params.get('year') ? { year: params.get('year'), term: params.get('term') } : {}))
  const choose = (y, t) => { setParams({ year: String(y), term: t }); setPicking(false) }

  const reload = () => { loadSemester(); loadList(); loadShare() }
  const afterSave = (msg) => { setSheet(null); showToast(msg); reload() }

  const saveShare = async (shared, message = shared ? '공유를 켰어요' : '공유를 껐어요') => {
    setSharing(true)
    try {
      setShare((await updateTimetableShare(shared)).data)
      showToast(message)
      loadSharedCount()
    } catch (err) {
      showToast(err.response?.data?.message || '바꾸지 못했어요. 다시 시도해 주세요.')
    } finally {
      setSharing(false)
    }
  }
  // 아직 안 물어본 회원은 켜기 전에 동의 창. "안 할래요"(Esc·바깥 누르기 포함)도 저장해서 다시 묻지 않음.
  // 답하지 않고 다른 화면으로 나간 것은 답이 아니므로 저장하지 않음 (다음에 다시 물어봄)
  const askShare = async () => {
    asked.current = true
    const ok = await confirm(CONSENT)
    if (!mounted.current) return
    await saveShare(ok, ok ? undefined : '공유하지 않아요. 여기서 언제든 켤 수 있어요')
  }
  const toggleShare = (on) => (on && share?.shared === null ? askShare() : saveShare(on))

  const canAsk = view === 'timetable' && shareable && !loading && share?.shared === null && semester?.courses.length > 0
    && !sheet && !pasting && !photo && !browsing
  useEffect(() => { if (canAsk && !asked.current) askShare() }, [canAsk])

  const handleDeleteSemester = async () => {
    if (!(await confirm({ title: `${semesterLabel(year, term)} 시간표를 지울까요?`, message: '이 학기 과목이 모두 지워지고 되돌릴 수 없어요.', confirmLabel: '삭제', danger: true }))) return
    try {
      await deleteTimetableSemester(year, term)
      showToast('학기를 지웠어요')
      reload()
    } catch (err) {
      showToast(err.response?.data?.message || '지우지 못했어요.')
    }
  }

  if (!list) return <div className="page loading">{error || '불러오는 중'}</div>

  const courses = semester?.courses || []
  const shareItem = share?.semesters.find(s => s.year === year && s.term === term)
  const timed = courses.filter(c => c.times.length > 0)
  const untimed = courses.filter(c => c.times.length === 0)
  const credits = courses.reduce((n, c) => n + Number(c.credit), 0)
  const years = Array.from(new Set([list.currentYear + 1, list.currentYear, list.currentYear - 1, list.currentYear - 2, list.currentYear - 3,
    ...list.semesters.map(s => s.year)])).sort((a, b) => b - a)

  return (
    <div className="page">
      {confirmEl}
      <div className="container tt-page">
        <Segmented label="시간표·학점" items={[{ key: 'timetable', label: '시간표' }, { key: 'grades', label: '학점' }]} value={view} onChange={setView} />

        {view === 'grades' ? (
          <GradesView currentYear={list.currentYear} currentTerm={list.currentTerm} showToast={showToast} />
        ) : (<>
        {/* 학기 + 버튼: 좁은 화면은 버튼 셋이 한 묶음으로 다음 줄로 (버튼끼리는 절대 안 나뉨, 2026-12-10) */}
        <div style={{ display: 'flex', alignItems: 'center', columnGap: '8px', rowGap: '6px', flexWrap: 'wrap' }}>
          <div style={{ display: 'flex', alignItems: 'center', gap: '8px', minWidth: 0 }}>
            <button type="button" onClick={() => setPicking(p => !p)} aria-expanded={picking}
              style={{ minHeight: '44px', padding: '0 4px', border: 'none', background: 'none', fontSize: 'var(--fs-20)', fontWeight: 'var(--fw-title)', color: 'var(--c-text)', cursor: 'pointer', whiteSpace: 'nowrap' }}>
              {semesterLabel(year, term)} <span aria-hidden="true" style={{ fontSize: 'var(--fs-14)', color: 'var(--c-sub2)' }}>▾</span>
            </button>
            <span className="ui-meta" style={{ whiteSpace: 'nowrap' }}>{courses.length}과목 · {credits}학점</span>
          </div>
          <div style={{ display: 'flex', gap: '6px', flexWrap: 'nowrap', marginLeft: 'auto' }}>
            <button type="button" onClick={() => setPasting(true)} className="ui-btn soft sm" style={TOOL_BTN}>붙여넣기</button>
            <button type="button" onClick={() => setPhoto(true)} className="ui-btn soft sm" style={TOOL_BTN}>사진<span className="tt-beta">베타</span></button>
            <button type="button" onClick={() => setSheet({})} className="ui-btn primary sm" style={TOOL_BTN}><Icon name="plus" size={16} />과목</button>
            {courses.length > 0 && (
              <button type="button" onClick={handleDeleteSemester} aria-label="이 학기 지우기" title="이 학기 지우기"
                className="ui-btn soft sm" style={{ width: '36px', padding: 0, color: 'var(--c-sub1)' }}>
                <Icon name="trash" size={18} />
              </button>
            )}
          </div>
        </div>

        {shareable && share && !loading && !error && courses.length > 0 && (
          <ShareBar share={share} item={shareItem} count={sharedCount} onOpen={() => setBrowsing(true)} onToggle={toggleShare} busy={sharing} />
        )}

        {picking && (
          <div className="ui-card" style={{ padding: '16px' }}>
            {list.semesters.length > 0 && (
              <>
                <p style={{ fontSize: 'var(--fs-13)', fontWeight: 'var(--fw-strong)', margin: '0 0 8px' }}>내 학기</p>
                <div className="ui-chips" style={{ marginBottom: '14px', flexWrap: 'wrap' }}>
                  {list.semesters.map(s => (
                    <button key={`${s.year}-${s.term}`} type="button" className="ui-chip" aria-pressed={s.year === year && s.term === term} onClick={() => choose(s.year, s.term)}>
                      {semesterLabel(s.year, s.term)} ({s.courseCount})
                    </button>
                  ))}
                </div>
              </>
            )}
            <p style={{ fontSize: 'var(--fs-13)', fontWeight: 'var(--fw-strong)', margin: '0 0 8px' }}>다른 학기</p>
            <div style={{ display: 'flex', gap: '8px', flexWrap: 'wrap' }}>
              <label className="sr-only" htmlFor="tt-year">연도</label>
              <select id="tt-year" className="tt-select" value={year} onChange={e => choose(Number(e.target.value), term)}>
                {years.map(y => <option key={y} value={y}>{y}년</option>)}
              </select>
              <label className="sr-only" htmlFor="tt-term">학기</label>
              <select id="tt-term" className="tt-select" value={term} onChange={e => choose(year, e.target.value)}>
                {TERMS.map(t => <option key={t.key} value={t.key}>{t.label}</option>)}
              </select>
              {(year !== list.currentYear || term !== list.currentTerm) && (
                <button type="button" className="ui-btn soft" onClick={() => choose(list.currentYear, list.currentTerm)}>이번 학기로</button>
              )}
            </div>
          </div>
        )}

        {loading ? (
          <div className="loading">불러오는 중</div>
        ) : error ? (
          <p role="alert" className="ui-error">{error}</p>
        ) : courses.length === 0 ? (
          <>
          <div className="ui-card" style={{ padding: '20px 16px' }}>
            <p style={{ fontSize: 'var(--fs-16)', fontWeight: 'var(--fw-title)', margin: '0 0 6px' }}>아직 과목이 없어요</p>
            <p className="ui-meta" style={{ margin: '0 0 20px', lineHeight: 1.6 }}>공유를 켜지 않으면 나만 볼 수 있어요. 미팅에서는 모임 시각에 내 수업이 있는지만 확인해요.</p>
            <div style={{ display: 'grid', gap: '8px' }}>
              {shareable && (
                <button type="button" className={`ui-btn lg ${sharedCount ? 'primary' : 'soft'}`} onClick={() => setBrowsing(true)}>우리 과 시간표 가져오기{sharedCount > 0 && ` (${sharedCount}개)`}</button>
              )}
              <button type="button" className={`ui-btn lg ${sharedCount ? 'soft' : 'primary'}`} onClick={() => setSheet({})}>직접 추가</button>
              <button type="button" className="ui-btn soft lg" onClick={() => setPasting(true)}>글 붙여넣기 (AI로 정리)</button>
              <button type="button" className="ui-btn soft lg" onClick={() => setPhoto(true)}>시간표 사진 (AI로 읽기)<span className="tt-beta">베타</span></button>
            </div>
          </div>
          {shareable && share && <ShareBar share={share} onToggle={toggleShare} busy={sharing} />}
          </>
        ) : (
          <>
            {timed.length > 0 && <div className="ui-card tt-card"><WeekGrid courses={timed} onSelect={c => setSheet({ course: c })} /></div>}
            {timed.some(c => c.overlapWith.length > 0) && (
              <p role="status" className="ui-meta" style={{ margin: 0, padding: '0 4px', color: 'var(--c-text)', fontWeight: 'var(--fw-strong)' }}>⚠ 표시된 과목은 다른 과목과 시간이 겹쳐요.</p>
            )}
            {untimed.length > 0 && (
              <div>
                <p className="ui-meta" style={{ fontWeight: 'var(--fw-strong)', margin: '0 4px 8px' }}>시간 없는 과목</p>
                <ul style={{ listStyle: 'none', padding: 0, margin: 0, display: 'grid', gap: '6px' }}>
                  {untimed.map(c => (
                    <li key={c.courseId}>
                      <button type="button" onClick={() => setSheet({ course: c })}
                        className="tt-untimed" style={{ background: colorOf(c.colorIndex).bg, color: colorOf(c.colorIndex).fg }}>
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
      {browsing && (
        <SharedSheet year={year} term={term} shared={share?.shared === true} onShare={() => toggleShare(true)}
          onClose={() => setBrowsing(false)} onImported={reload} showToast={showToast} />
      )}
      <Toast message={toast} />
    </div>
  )
}
