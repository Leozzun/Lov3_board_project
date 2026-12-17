import { useRef, useState } from 'react'
import CourseFields from './CourseFields'
import CourseNameInput from './CourseNameInput'
import { addTimetableCourse, updateTimetableCourse, deleteTimetableCourse } from '../../api/axios'
import { hhmm, overlapsOthers, semesterLabel } from '../../utils/timetable'
import { CREDIT_UNKNOWN, timesText } from '../../utils/timetableCatalog'
import { useConfirm } from '../ui/ConfirmDialog'

// 서버 응답 과목 → 입력 칸 값 (새 과목이면 기본값)
function toForm(course, withoutTime) {
  if (!course) return { name: '', professor: '', room: '', credit: '3', major: false, colorIndex: null, times: withoutTime ? [] : [{ dayOfWeek: 1, startTime: '09:00', endTime: '10:15' }] }
  return {
    name: course.name, professor: course.professor || '', room: course.room || '', credit: String(course.credit),
    major: course.major, colorIndex: course.colorIndex,
    times: course.times.map(t => ({ dayOfWeek: t.dayOfWeek, startTime: hhmm(t.startTime), endTime: hhmm(t.endTime) })),
  }
}

/**
 * 과목 추가·수정 창 (U4-1, 모바일은 아래에서 올라오는 창)
 * - 저장 전에 같은 학기 다른 과목과 시간이 겹치면 경고만 (저장은 됨, 서버도 overlapWith로 알려줌)
 * - 새 과목은 색을 안 고르면 서버가 안 쓴 색으로 정함
 * - catalog: 새 과목이면 이름 칸에 자동완성(U4-6). 고르면 채우고, 직접 적은 시간이 있으면 바꿀지 물어봄. 이름을 그대로 두면 source=CATALOG로 저장
 * - withoutTime: 학점 화면에서 이전 학기 과목을 넣을 때 시간 칸 없이 시작 (성적은 학점 화면에서만 입력, 이 창에는 성적 칸 없음)
 */
export default function CourseSheet({ year, term, course, courses, onClose, onSaved, withoutTime, catalog }) {
  const [confirmEl, confirm] = useConfirm()
  const [form, setForm] = useState(() => toForm(course, withoutTime))
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState('')
  const [picked, setPicked] = useState(null)        // 자동완성에서 고른 과목
  const auto = useRef(form)                          // 화면이 채운 값 (기본값이나 고른 과목). 이것과 다르면 직접 적은 것
  const overlap = overlapsOthers(form.times, courses, course?.courseId)

  const pick = async (c) => {
    const times = c.times.map(t => ({ dayOfWeek: t.dayOfWeek, startTime: hhmm(t.startTime), endTime: hhmm(t.endTime) }))
    const same = (a, b) => JSON.stringify(a) === JSON.stringify(b)
    const typed = form.times.length > 0 && !same(form.times, auto.current.times) && !same(form.times, times)
    // 모르는 값(null)은 직접 적은 것이면 두고, 앞에서 고른 과목이 채운 것이면 비움
    const fill = (key, value, empty) => value ?? (form[key] === auto.current[key] ? empty : form[key])
    const next = {
      ...form, name: c.name, professor: fill('professor', c.professor, ''), room: fill('room', c.room, ''),
      credit: String(fill('credit', c.credit == null ? null : Number(c.credit), '3')), times: typed ? form.times : times,
    }
    auto.current = { ...next, times }
    setForm(next)
    setPicked(c)
    if (typed && times.length > 0 && await confirm({ title: '적어 둔 시간을 바꿀까요?', message: `${timesText(form.times)}\n→ ${timesText(times)}`, confirmLabel: '바꾸기', cancelLabel: '그대로 두기' })) {
      setForm(f => ({ ...f, times }))
    }
  }

  const handleSubmit = async (e) => {
    e.preventDefault()
    setSaving(true)
    setError('')
    const body = {
      name: form.name, professor: form.professor, room: form.room,
      credit: form.credit === '' ? null : Number(form.credit), major: form.major,
      ...(form.colorIndex != null ? { colorIndex: form.colorIndex } : {}),
      times: form.times,
      ...(picked && form.name.trim() === picked.name ? { source: 'CATALOG' } : {}),
    }
    try {
      const res = course ? await updateTimetableCourse(course.courseId, body) : await addTimetableCourse(year, term, body)
      onSaved(res.data.overlapWith?.length > 0 ? '저장했어요. 다른 과목과 시간이 겹쳐요' : '저장했어요')
    } catch (err) {
      setError(err.response?.data?.message || '저장하지 못했어요.')
    } finally {
      setSaving(false)
    }
  }

  const handleDelete = async () => {
    if (!(await confirm({ title: `'${course.name}' 과목을 지울까요?`, confirmLabel: '삭제', danger: true }))) return
    try {
      await deleteTimetableCourse(course.courseId)
      onSaved('지웠어요')
    } catch (err) {
      setError(err.response?.data?.message || '지우지 못했어요.')
    }
  }

  return (
    <div className="modal-overlay tt-sheet-overlay" onClick={onClose}>
      <div className="modal tt-sheet" role="dialog" aria-modal="true" aria-labelledby="course-sheet-title" onClick={e => e.stopPropagation()}>
        {confirmEl}
        <h2 id="course-sheet-title" className="modal-title" style={{ marginBottom: '20px' }}>{course ? '과목 수정' : '과목 추가'}</h2>
        {!course && withoutTime && <p style={{ fontSize: '12px', color: 'var(--c-sub2)', marginTop: '-12px', marginBottom: '16px' }}>{semesterLabel(year, term)} · 성적은 저장한 뒤 학점 화면에서 골라요</p>}
        <form onSubmit={handleSubmit} noValidate style={{ display: 'flex', flexDirection: 'column', gap: '16px' }}>
          <CourseFields value={form} onChange={setForm} nameInput={catalog && !course ? id => (
            <CourseNameInput id={id} year={year} term={term} value={form.name} onChange={name => setForm(f => ({ ...f, name }))} onPick={pick} />
          ) : undefined} />
          {picked && picked.credit == null && form.name.trim() === picked.name && Number(form.credit) === 3 && <p role="status" className="ui-meta" style={{ margin: 0 }}>{CREDIT_UNKNOWN}</p>}
          {overlap && <p role="status" className="ui-warn" style={{ fontSize: 'var(--fs-14)', fontWeight: 'var(--fw-strong)', margin: 0 }}>⚠ 다른 과목과 시간이 겹쳐요 (저장은 돼요)</p>}
          {error && <p role="alert" className="ui-error" style={{ margin: 0 }}>{error}</p>}
          <div style={{ display: 'flex', gap: '8px' }}>
            {course && <button type="button" onClick={handleDelete} className="ui-btn danger-soft">삭제</button>}
            <span style={{ flex: 1 }} />
            <button type="button" onClick={onClose} className="ui-btn soft">취소</button>
            <button type="submit" disabled={saving || !form.name.trim()} className="ui-btn primary">{saving ? '저장 중...' : '저장'}</button>
          </div>
        </form>
      </div>
    </div>
  )
}
