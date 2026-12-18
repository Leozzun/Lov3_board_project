import { useEffect, useState } from 'react'
import { adminGetSchools, getTimetables, adminGetTimetables, adminCreateTimetable, adminUpdateTimetable, adminDeleteTimetable, adminHideCatalog, adminUnhideCatalog } from '../../api/axios'
import { TERMS, semesterLabel } from '../../utils/timetable'
import { timesText, courseInfo } from '../../utils/timetableCatalog'
import { useConfirm } from '../ui/ConfirmDialog'
import TimetableEditor from './TimetableEditor'

// 이번 학기 앞 1개 ~ 뒤 2개 (화면 순서: 1학기 → 여름 → 2학기 → 겨울)
export function semesterOptions(year, term) {
  const i = TERMS.findIndex(t => t.key === term)
  return [-1, 0, 1, 2].map(d => {
    const n = i + d
    const y = year + Math.floor(n / TERMS.length)
    return { year: y, term: TERMS[((n % TERMS.length) + TERMS.length) % TERMS.length].key }
  })
}

/**
 * 관리자 시간표 탭 (U4-6 5단계, SPEC 7-6)
 * - 학교·학기·학과를 고르고 보기 → ① 관리자 등록분(묶음·과목 목록) 등록·수정·삭제 ② 회원 목록에 지금 보이는 묶음·과목 숨기기 ③ 숨긴 것 해제
 * - 학과를 비우면 과목은 학교 전체로 보고, 등록·묶음은 학과를 넣어야 함
 * - 회원 정보·인원수는 서버가 보내지 않고 화면에도 없음
 */
export default function TimetableManager({ showToast }) {
  const [confirmEl, confirm] = useConfirm()
  const [schools, setSchools] = useState([])
  const [semesters, setSemesters] = useState([])
  const [form, setForm] = useState({ schoolId: '', semester: '', department: '' })
  const [where, setWhere] = useState(null)              // 마지막으로 본 조건 { schoolId, year, term, department }
  const [data, setData] = useState(null)
  const [loading, setLoading] = useState(false)
  const [loadError, setLoadError] = useState('')
  const [editor, setEditor] = useState(null)            // { kind: 'bundle'|'courses', entry? }
  const [busy, setBusy] = useState(false)

  useEffect(() => {
    adminGetSchools().then(r => setSchools(r.data.filter(s => s.active !== false))).catch(() => showToast('학교 목록을 불러오지 못했어요'))
    getTimetables().then(r => {
      const options = semesterOptions(r.data.currentYear, r.data.currentTerm)
      setSemesters(options)
      setForm(f => ({ ...f, semester: `${r.data.currentYear}-${r.data.currentTerm}` }))
    }).catch(() => showToast('학기를 불러오지 못했어요'))
  }, [])

  const load = async (w = where) => {
    if (!w) return
    setLoading(true)
    setLoadError('')
    try {
      const res = await adminGetTimetables({ schoolId: w.schoolId, year: w.year, term: w.term, ...(w.department ? { department: w.department } : {}) })
      setData(res.data)
    } catch (err) {
      setData(null)
      setLoadError(err.response?.data?.message || '불러오지 못했어요. 다시 시도해 주세요.')
    } finally {
      setLoading(false)
    }
  }

  const handleView = (e) => {
    e.preventDefault()
    const [year, term] = form.semester.split('-')
    const w = { schoolId: Number(form.schoolId), year: Number(year), term, department: form.department.trim() }
    setWhere(w)
    load(w)
  }

  const schoolName = schools.find(s => s.schoolId === where?.schoolId)?.schoolName || ''
  const whereText = where ? [schoolName, semesterLabel(where.year, where.term), data?.department].filter(Boolean).join(' · ') : ''

  const run = async (action, done) => {
    setBusy(true)
    try {
      await action()
      showToast(done)
      await load()
    } catch (err) {
      showToast(err.response?.data?.message || '처리하지 못했어요. 다시 시도해 주세요.')
    } finally {
      setBusy(false)
    }
  }

  // 창에서 저장: 성공하면 닫고 다시 불러옴, 실패하면 메시지를 창에 돌려줌
  const handleSave = async (payload) => {
    try {
      if (editor.entry) await adminUpdateTimetable(editor.entry.id, payload)
      else await adminCreateTimetable({ schoolId: where.schoolId, year: where.year, term: where.term, department: data.department, ...payload })
      setEditor(null)
      showToast('저장했어요. 회원 목록에 바로 보여요')
      load()
      return null
    } catch (err) {
      return err.response?.data?.message || '저장하지 못했어요. 다시 시도해 주세요.'
    }
  }

  const handleDelete = async (entry) => {
    if (!(await confirm({ title: `'${entry.title}'을(를) 지울까요?`, message: '회원 목록에서 바로 빠져요. 이미 넣은 회원의 시간표는 그대로예요.', confirmLabel: '삭제', danger: true }))) return
    run(() => adminDeleteTimetable(entry.id), '지웠어요')
  }

  const handleHide = async (kind, key, label) => {
    const message = kind === 'COURSE' ? '회원 목록·자동완성에서 바로 빠지고, 이 과목이 든 시간표도 같이 안 보여요. 이미 넣은 회원의 시간표는 그대로예요.'
      : '이 학과의 시간표 목록에서 바로 빠져요. 이미 넣은 회원의 시간표는 그대로예요.'
    if (!(await confirm({ title: `'${label}'을(를) 숨길까요?`, message, confirmLabel: '숨기기' }))) return
    run(() => adminHideCatalog({ schoolId: where.schoolId, year: where.year, term: where.term, department: data.department, kind, key }), '숨겼어요')
  }

  const handleUnhide = (h) => run(() => adminUnhideCatalog(h.id), '숨김을 해제했어요')

  const courseList = data?.entries.find(e => e.courseList)
  const bundles = data?.entries.filter(e => !e.courseList) || []

  return (
    <section className="att">
      {confirmEl}
      <p className="ui-meta" style={{ marginBottom: '16px', lineHeight: 1.6 }}>
        우리 과 시간표·과목 목록을 관리해요. 관리자가 등록한 것은 바로 회원 목록에 보이고, 회원이 넣은 것은 여러 회원이 같게 넣었을 때만 보여요. 누가 넣었는지는 보이지 않아요.
      </p>

      <form className="att-filter" onSubmit={handleView}>
        <div className="form-group">
          <label htmlFor="att-school">학교</label>
          <select id="att-school" value={form.schoolId} onChange={e => setForm(f => ({ ...f, schoolId: e.target.value }))} required>
            <option value="">학교 고르기</option>
            {schools.map(s => <option key={s.schoolId} value={s.schoolId}>{s.schoolName}</option>)}
          </select>
        </div>
        <div className="form-group">
          <label htmlFor="att-semester">학기</label>
          <select id="att-semester" value={form.semester} onChange={e => setForm(f => ({ ...f, semester: e.target.value }))} required>
            {semesters.map(s => <option key={`${s.year}-${s.term}`} value={`${s.year}-${s.term}`}>{semesterLabel(s.year, s.term)}</option>)}
          </select>
        </div>
        <div className="form-group">
          <label htmlFor="att-dept">학과 <span className="ui-meta">(비우면 학교 전체 과목)</span></label>
          <input id="att-dept" list="att-dept-list" value={form.department} maxLength={30} onChange={e => setForm(f => ({ ...f, department: e.target.value }))} placeholder="예: 컴퓨터공학과" />
          <datalist id="att-dept-list">{(data?.departments || []).map(d => <option key={d} value={d} />)}</datalist>
        </div>
        <button type="submit" className="ui-btn primary" disabled={!form.schoolId || !form.semester || loading}>{loading ? '불러오는 중…' : '보기'}</button>
      </form>

      {loadError && <p role="alert" className="ui-warn" style={{ marginTop: '16px' }}>{loadError}</p>}

      {data && (
        <div className="att-body">
          <p className="att-where" aria-live="polite">{whereText}</p>

          <section className="att-section" aria-labelledby="att-entries">
            <div className="att-section-head">
              <h3 id="att-entries">관리자 등록</h3>
              {data.department && (
                <div className="att-buttons">
                  <button type="button" className="ui-btn primary sm" onClick={() => setEditor({ kind: 'bundle' })}>시간표 등록</button>
                  <button type="button" className="ui-btn soft sm" onClick={() => setEditor({ kind: 'courses' })}>과목 등록</button>
                </div>
              )}
            </div>
            {!data.department ? <p className="ts-none">학과를 넣고 보기를 누르면 그 학과에 등록할 수 있어요.</p>
              : !data.entries.length ? <p className="ts-none">아직 등록한 시간표·과목이 없어요.</p>
              : (
                <ul className="att-list">
                  {[...(courseList ? [courseList] : []), ...bundles].map(e => (
                    <li key={e.id} className="att-entry">
                      <div className="att-item-head">
                        <strong>{e.courseList ? `과목 목록 (${e.courses.length}과목)` : `${e.title} (${e.courses.length}과목)`}</strong>
                        <div className="att-buttons">
                          <button type="button" className="ui-btn soft sm" disabled={busy} onClick={() => setEditor({ kind: e.courseList ? 'courses' : 'bundle', entry: e })}>수정</button>
                          <button type="button" className="ui-btn quiet sm" disabled={busy} onClick={() => handleDelete(e)}>삭제</button>
                        </div>
                      </div>
                      <ul className="att-courses">
                        {e.courses.map((c, i) => (
                          <li key={i}><span className="att-name">{c.name}</span> <span className="ui-meta">{[timesText(c.times), courseInfo(c)].filter(Boolean).join(' · ')}</span></li>
                        ))}
                      </ul>
                    </li>
                  ))}
                </ul>
              )}
          </section>

          {data.department && (
            <section className="att-section" aria-labelledby="att-bundles">
              <h3 id="att-bundles">회원 목록에 보이는 시간표</h3>
              {!data.bundles.length ? <p className="ts-none">지금 보이는 시간표가 없어요.</p> : (
                <ul className="att-list">
                  {data.bundles.map(b => {
                    const label = b.titles.length ? b.titles.join(', ') : b.courseNames.slice(0, 3).join(', ')
                    return (
                      <li key={b.key} className="att-row">
                        <div>
                          <strong>{b.titles.length ? b.titles.join(', ') : `${b.courseNames.length}과목 시간표`}</strong>
                          {b.official && <span className="ui-badge free">관리자 등록</span>}
                          <p className="ui-meta">{b.courseNames.join(', ')}</p>
                        </div>
                        <button type="button" className="ui-btn soft sm" disabled={busy} onClick={() => handleHide('BUNDLE', b.key, label)}>숨기기</button>
                      </li>
                    )
                  })}
                </ul>
              )}
            </section>
          )}

          <section className="att-section" aria-labelledby="att-catalog">
            <h3 id="att-catalog">{data.department ? '회원 목록에 보이는 과목' : '회원 목록에 보이는 과목 (학교 전체)'}</h3>
            {!data.courses.length ? <p className="ts-none">지금 보이는 과목이 없어요.</p> : (
              <ul className="att-list">
                {data.courses.map(c => (
                  <li key={c.key} className="att-row">
                    <div>
                      <strong>{c.name}</strong>
                      {c.official && <span className="ui-badge free">관리자 등록</span>}
                      <p className="ui-meta">{[timesText(c.times), courseInfo(c)].filter(Boolean).join(' · ')}</p>
                    </div>
                    <button type="button" className="ui-btn soft sm" disabled={busy} onClick={() => handleHide('COURSE', c.key, c.name)}>숨기기</button>
                  </li>
                ))}
              </ul>
            )}
          </section>

          <section className="att-section" aria-labelledby="att-hidden">
            <h3 id="att-hidden">숨긴 것</h3>
            <p className="ui-meta">과목은 학교 전체에서, 시간표는 이 학과에서 숨겨요. 해제하지 않으면 1년 뒤 기록이 지워져요.</p>
            {!data.hidden.length ? <p className="ts-none">숨긴 것이 없어요.</p> : (
              <ul className="att-list">
                {data.hidden.map(h => (
                  <li key={h.id} className="att-row">
                    <div>
                      <span className="ui-badge class">{h.kind === 'COURSE' ? '과목' : '시간표'}</span>
                      <strong>{h.summary}</strong>
                      <p className="ui-meta">{h.hiddenDate} 숨김</p>
                    </div>
                    <button type="button" className="ui-btn soft sm" disabled={busy} onClick={() => handleUnhide(h)}>해제</button>
                  </li>
                ))}
              </ul>
            )}
          </section>
        </div>
      )}

      {editor && (
        <TimetableEditor kind={editor.kind} entry={editor.entry} where={whereText}
          onClose={() => setEditor(null)} onSave={handleSave} />
      )}
    </section>
  )
}
