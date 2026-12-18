import { useState } from 'react'
import { parseTimetableText } from '../../api/axios'
import { hhmm } from '../../utils/timetable'
import CourseFields from '../timetable/CourseFields'

const emptyForm = () => ({ name: '', professor: '', room: '', credit: '', major: false, colorIndex: null, times: [{ dayOfWeek: 1, startTime: '09:00', endTime: '10:15' }] })

// 서버 과목(등록분·AI 초안) → 입력 칸 값. 등록분이면 key를 originKey로 들고 있다가 수정할 때 보냄(숨김이 과목을 따라감)
export const toForm = (c) => ({
  ...(c.key ? { originKey: c.key } : {}),
  name: c.name || '', professor: c.professor || '', room: c.room || '', credit: c.credit != null ? String(Number(c.credit)) : '',
  major: false, colorIndex: null,
  times: (c.times || []).map(t => ({ dayOfWeek: t.dayOfWeek, startTime: hhmm(t.startTime), endTime: hhmm(t.endTime) })),
})

const toCourse = (f) => ({ ...(f.originKey ? { originKey: f.originKey } : {}), name: f.name, professor: f.professor, room: f.room, credit: f.credit === '' ? null : Number(f.credit), times: f.times })

/**
 * 관리자 시간표 등록·수정 창 (U4-6 5단계)
 * - kind 'bundle': 제목("1학년 A반") + 과목들 = 묶음 하나. 'courses': 그 학과 "과목 목록"에 더하거나(새로) 통째로 고침(수정)
 * - 직접 입력(CourseFields, 전공·색 없음) + 글 붙여넣기 AI 정리(회원과 같은 API, 관리자 하루 한도). AI로 채운 과목이 있으면 source AI_TEXT
 * - onSave(payload) → 부모가 API 호출. 실패 메시지는 부모가 돌려줌
 */
export default function TimetableEditor({ kind, entry, where, onClose, onSave }) {
  const editing = !!entry
  const [title, setTitle] = useState(entry?.courseList ? '' : entry?.title || '')
  const [forms, setForms] = useState(() => (entry ? entry.courses.map(toForm) : [emptyForm()]))
  const [ai, setAi] = useState(false)
  const [text, setText] = useState('')
  const [parsing, setParsing] = useState(false)
  const [usedAi, setUsedAi] = useState(false)
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState('')
  const bundle = kind === 'bundle'
  const heading = editing ? (bundle ? '시간표 수정' : '과목 목록 수정') : (bundle ? '시간표 등록' : '과목 등록')

  const handleParse = async () => {
    setParsing(true)
    setError('')
    try {
      const res = await parseTimetableText(text)
      if (!res.data.courses.length) { setError('과목을 찾지 못했어요. 직접 입력해 주세요.'); return }
      const added = res.data.courses.map(toForm)
      setForms(list => [...list.filter(f => f.name.trim()), ...added])
      setUsedAi(true)
      setAi(false)
      setText('')
    } catch (err) {
      setError(err.response?.data?.message || '지금은 정리할 수 없어요. 직접 입력해 주세요.')
    } finally {
      setParsing(false)
    }
  }

  const handleSave = async (e) => {
    e.preventDefault()
    setSaving(true)
    setError('')
    const message = await onSave({ title: bundle ? title : null, source: usedAi ? 'AI_TEXT' : 'MANUAL', courses: forms.map(toCourse) })
    setSaving(false)
    if (message) setError(message)
  }

  return (
    <div className="modal-overlay tt-sheet-overlay" onClick={saving ? undefined : onClose}>
      <form className="modal tt-sheet att-editor" role="dialog" aria-modal="true" aria-labelledby="att-editor-title" onClick={e => e.stopPropagation()} onSubmit={handleSave}>
        <h2 id="att-editor-title" className="modal-title" style={{ marginBottom: '4px' }}>{heading}</h2>
        <p className="ui-meta" style={{ marginBottom: '16px' }}>{where}</p>

        {bundle && (
          <div className="form-group" style={{ marginBottom: '16px' }}>
            <label htmlFor="att-title">시간표 제목</label>
            <input id="att-title" value={title} maxLength={30} onChange={e => setTitle(e.target.value)} placeholder="예: 1학년 A반" />
          </div>
        )}

        <div className="att-ai">
          {ai ? (
            <>
              <label htmlFor="att-paste" className="att-ai-label">글 붙여넣기 AI 정리</label>
              <p className="ui-meta">학교 포털·수강편람의 시간표 글을 붙여넣으면 과목을 뽑아 아래에 더해요. 붙여넣은 글은 저장하지 않아요.</p>
              <textarea id="att-paste" value={text} maxLength={3000} onChange={e => setText(e.target.value)} disabled={parsing} />
              <div className="ts-actions">
                <button type="button" className="ui-btn soft sm" onClick={() => setAi(false)} disabled={parsing}>닫기</button>
                <button type="button" className="ui-btn primary sm" onClick={handleParse} disabled={parsing || text.trim().length < 10}>
                  {parsing ? '정리하는 중… (최대 30초)' : 'AI로 정리'}
                </button>
              </div>
            </>
          ) : (
            <button type="button" className="ui-btn soft sm" onClick={() => setAi(true)}>글 붙여넣기 AI 정리</button>
          )}
        </div>

        <ol className="att-forms">
          {forms.map((f, i) => (
            <li key={i}>
              <div className="att-form-head">
                <strong>{i + 1}번째 과목</strong>
                {forms.length > 1 && (
                  <button type="button" className="ui-btn quiet sm" aria-label={`${i + 1}번째 과목 빼기`}
                    onClick={() => setForms(list => list.filter((_, j) => j !== i))}>빼기</button>
                )}
              </div>
              <CourseFields plain idPrefix={`att-${i}`} value={f} onChange={v => setForms(list => list.map((x, j) => (j === i ? v : x)))} />
            </li>
          ))}
        </ol>
        <button type="button" className="ui-btn soft sm" onClick={() => setForms(list => [...list, emptyForm()])}>+ 과목 추가</button>

        <div className="ts-foot">
          {error && <p role="alert" className="ui-warn" style={{ marginBottom: '8px' }}>{error}</p>}
          <div className="ts-actions">
            <button type="button" className="ui-btn soft" onClick={onClose} disabled={saving}>취소</button>
            <button type="submit" className="ui-btn primary" disabled={saving || (bundle && !title.trim())}>
              {saving ? '저장하는 중…' : `${forms.length}과목 저장`}
            </button>
          </div>
        </div>
      </form>
    </div>
  )
}
