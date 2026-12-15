import { useState } from 'react'
import CourseFields from './CourseFields'
import { addTimetableCourse, updateTimetableCourse, deleteTimetableCourse } from '../../api/axios'
import { hhmm, overlapsOthers, semesterLabel } from '../../utils/timetable'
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
 * - withoutTime: 학점 화면에서 이전 학기 과목을 넣을 때 시간 칸 없이 시작 (성적은 학점 화면에서만 입력, 이 창에는 성적 칸 없음)
 */
export default function CourseSheet({ year, term, course, courses, onClose, onSaved, withoutTime }) {
  const [confirmEl, confirm] = useConfirm()
  const [form, setForm] = useState(() => toForm(course, withoutTime))
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState('')
  const overlap = overlapsOthers(form.times, courses, course?.courseId)

  const handleSubmit = async (e) => {
    e.preventDefault()
    setSaving(true)
    setError('')
    const body = {
      name: form.name, professor: form.professor, room: form.room,
      credit: form.credit === '' ? null : Number(form.credit), major: form.major,
      ...(form.colorIndex != null ? { colorIndex: form.colorIndex } : {}),
      times: form.times,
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
          <CourseFields value={form} onChange={setForm} />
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
