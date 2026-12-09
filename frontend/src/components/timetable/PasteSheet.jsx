import { useEffect, useState } from 'react'
import { parseTimetableText, getTimetableParseUsage, addTimetableCourses } from '../../api/axios'
import { hhmm, periodsToTimes, semesterLabel } from '../../utils/timetable'
import CourseFields from './CourseFields'

const norm = (name) => name.trim().toLowerCase().replace(/\s+/g, ' ')

/**
 * 시간표 글 붙여넣기 → AI 초안 → 미리보기에서 고치기 → 한 번에 저장 (U4-4)
 * - 붙여넣은 글은 AI 정리에만 쓰고 저장하지 않음 (서버가 메일·전화번호·학번을 가리고 보냄), 회원당 하루 10번, 3000자까지
 * - 초안은 과목마다 "넣기" 체크 + 과목 입력 칸(CourseFields). 이 학기에 같은 이름이 있으면 "넣기"를 기본으로 꺼 둠
 * - 교시만 있는 과목은 "교시 → 시각" 도우미(1교시 시작·한 교시 길이)로 시간을 채움
 * - 저장은 batch(전부 또는 하나도), 기존 학기에 더함. 실패하면 붙여넣은 글은 그대로 두고 직접 추가 안내
 */
export default function PasteSheet({ year, term, existingCourses, onClose, onSaved, onDirect }) {
  const [step, setStep] = useState('input')        // input | loading | preview
  const [text, setText] = useState('')
  const [usage, setUsage] = useState(null)
  const [error, setError] = useState('')
  const [drafts, setDrafts] = useState([])
  const [notices, setNotices] = useState([])
  const [period, setPeriod] = useState({ start: '09:00', minutes: 60 })
  const [saving, setSaving] = useState(false)
  const maxChars = usage?.maxChars || 3000

  useEffect(() => { getTimetableParseUsage().then(r => setUsage(r.data)).catch(() => {}) }, [])

  const existing = new Set(existingCourses.map(c => norm(c.name)))

  const handleParse = async () => {
    setStep('loading')
    setError('')
    try {
      const res = await parseTimetableText(text)
      setUsage(u => (u ? { ...u, remainingToday: res.data.remainingToday } : u))
      setNotices(res.data.notices)
      setDrafts(res.data.courses.map((c, i) => ({
        key: i,
        include: !existing.has(norm(c.name)),
        duplicate: existing.has(norm(c.name)),
        periods: c.periods,
        problems: c.problems,
        form: {
          name: c.name, professor: c.professor || '', room: c.room || '', credit: c.credit != null ? String(Number(c.credit)) : '',
          major: false, colorIndex: null,
          times: c.times.map(t => ({ dayOfWeek: t.dayOfWeek, startTime: hhmm(t.startTime), endTime: hhmm(t.endTime) })),
        },
      })))
      setStep('preview')
    } catch (err) {
      setError(err.response?.data?.message || '지금은 정리할 수 없어요. 직접 입력해 주세요.')
      setStep('input')
      getTimetableParseUsage().then(r => setUsage(r.data)).catch(() => {})
    }
  }

  const update = (key, changes) => setDrafts(list => list.map(d => (d.key === key ? { ...d, ...changes } : d)))
  const fillPeriods = (d) => {
    const times = periodsToTimes(d.periods, period.start, period.minutes)
    if (times.length) update(d.key, { form: { ...d.form, times } })
  }

  const chosen = drafts.filter(d => d.include)

  const handleSave = async () => {
    setSaving(true)
    setError('')
    try {
      await addTimetableCourses(year, term, {
        source: 'AI_TEXT',
        courses: chosen.map(d => ({
          name: d.form.name, professor: d.form.professor, room: d.form.room,
          credit: d.form.credit === '' ? null : Number(d.form.credit), major: d.form.major,
          ...(d.form.colorIndex != null ? { colorIndex: d.form.colorIndex } : {}),
          times: d.form.times,
        })),
      })
      onSaved(`${chosen.length}과목을 넣었어요`)
    } catch (err) {
      setError((err.response?.data?.message || '저장하지 못했어요.') + ' (번호는 "넣기"를 켠 과목 순서예요)')
    } finally {
      setSaving(false)
    }
  }

  return (
    <div className="modal-overlay tt-sheet-overlay" onClick={step === 'loading' ? undefined : onClose}>
      <div className="modal tt-sheet" role="dialog" aria-modal="true" aria-labelledby="paste-title" onClick={e => e.stopPropagation()}>
        <h2 id="paste-title" className="modal-title" style={{ marginBottom: '6px' }}>글 붙여넣기</h2>
        <p style={{ fontSize: '12px', color: '#5a5a5a', marginBottom: '16px' }}>{semesterLabel(year, term)}에 더해요</p>

        {step !== 'preview' ? (
          <>
            <p style={{ fontSize: '12px', color: '#5a5a5a', lineHeight: 1.6, background: '#f5f5f5', padding: '10px 12px', marginBottom: '12px' }}>
              학교 포털의 시간표 화면을 복사해서 붙여넣어 주세요. 붙여넣은 글은 AI(해외 리전에서 처리될 수 있음)로 과목만 뽑고 저장하지 않아요.
              이름·학번은 지우고 붙여넣어 주세요. (메일·전화번호·학번 같은 긴 숫자는 보내기 전에 가려요)
            </p>
            {usage && (usage.remainingToday > 0 ? (
              <p role="status" style={{ fontSize: '14px', fontWeight: 600, color: '#0a0a0a', background: '#eef4ff', border: '1px solid #c7d7f5', padding: '10px 12px', marginBottom: '10px', lineHeight: 1.5 }}>
                AI 정리는 하루 {usage.dailyLimit}번까지 쓸 수 있어요 · 오늘 <strong>{usage.remainingToday}번</strong> 남았어요
              </p>
            ) : (
              <div role="alert" style={{ fontSize: '14px', fontWeight: 600, color: '#c8102e', background: '#fff1f1', border: '1px solid #f3c2c2', padding: '10px 12px', marginBottom: '10px', lineHeight: 1.5 }}>
                <p>오늘은 다 썼어요. 내일 다시 쓸 수 있어요. (하루 {usage.dailyLimit}번)</p>
                <p style={{ fontWeight: 500, color: '#0a0a0a', marginTop: '4px' }}>과목은 직접 추가로 지금 바로 넣을 수 있어요.</p>
                <button type="button" className="board-small-btn" style={{ minHeight: '44px', marginTop: '8px' }} onClick={onDirect}>직접 추가</button>
              </div>
            ))}
            <label className="sr-only" htmlFor="paste-text">시간표 글</label>
            <textarea id="paste-text" value={text} maxLength={maxChars} onChange={e => setText(e.target.value)} disabled={step === 'loading'}
              placeholder={'예)\n자료구조 김교수 월 09:00-10:15 수 09:00-10:15 공학관101 3학점\n운영체제 화 1-2교시'}
              style={{ width: '100%', minHeight: '180px', padding: '10px 12px', fontSize: '14px', border: '1.5px solid #e8e8e8', resize: 'vertical', fontFamily: 'inherit' }} />
            <p style={{ textAlign: 'right', fontSize: '12px', color: '#5a5a5a', margin: '4px 0 12px' }}>{text.length} / {maxChars}자</p>
            {error && (
              <div role="alert" style={{ fontSize: '13px', color: '#c8102e', marginBottom: '12px' }}>
                <p>{error}</p>
                <button type="button" className="board-small-btn" style={{ minHeight: '40px', marginTop: '6px' }} onClick={onDirect}>직접 추가</button>
              </div>
            )}
            <div style={{ display: 'flex', gap: '8px', justifyContent: 'flex-end' }}>
              <button type="button" onClick={onClose} disabled={step === 'loading'} className="btn btn-outline-dark" style={{ fontSize: '12px' }}>취소</button>
              <button type="button" onClick={handleParse} disabled={step === 'loading' || text.trim().length < 10 || usage?.remainingToday === 0}
                className="btn btn-dark" style={{ fontSize: '12px' }}>
                {step === 'loading' ? '정리하는 중… (최대 30초)' : 'AI로 정리'}
              </button>
            </div>
          </>
        ) : (
          <>
            {notices.map(n => <p key={n} role="status" style={{ fontSize: '12px', color: '#8a3b0a', marginBottom: '8px' }}>{n}</p>)}
            {drafts.length === 0 ? (
              <p style={{ fontSize: '14px', padding: '12px 0' }}>과목을 찾지 못했어요. 글을 확인하거나 직접 추가해 주세요.</p>
            ) : (
              <>
                {drafts.some(d => d.periods) && (
                  <div style={{ display: 'flex', gap: '8px', alignItems: 'flex-end', flexWrap: 'wrap', padding: '10px 12px', background: '#f5f5f5', marginBottom: '12px' }}>
                    <p style={{ fontSize: '12px', fontWeight: 700, width: '100%' }}>교시 → 시각 (학교마다 달라요)</p>
                    <div className="form-group">
                      <label htmlFor="period-start" style={{ fontSize: '12px' }}>1교시 시작</label>
                      <input id="period-start" type="time" step="300" value={period.start} onChange={e => setPeriod(p => ({ ...p, start: e.target.value }))} style={{ minHeight: '44px' }} />
                    </div>
                    <div className="form-group" style={{ width: '110px' }}>
                      <label htmlFor="period-minutes" style={{ fontSize: '12px' }}>한 교시(분)</label>
                      <input id="period-minutes" type="number" min="10" max="180" step="5" value={period.minutes} onChange={e => setPeriod(p => ({ ...p, minutes: e.target.value }))} style={{ minHeight: '44px' }} />
                    </div>
                  </div>
                )}
                <ul style={{ listStyle: 'none', padding: 0, margin: 0, display: 'grid', gap: '10px' }}>
                  {drafts.map(d => (
                    <li key={d.key} style={{ border: `1.5px solid ${d.include ? '#0a0a0a' : '#e8e8e8'}`, padding: '10px 12px', opacity: d.include ? 1 : 0.6 }}>
                      <label className="board-check" style={{ fontSize: '14px', fontWeight: 700, minHeight: '44px' }}>
                        <input type="checkbox" checked={d.include} onChange={e => update(d.key, { include: e.target.checked })} />
                        넣기 · {d.form.name || '(이름 없음)'}
                        {d.duplicate && <span style={{ fontSize: '11px', fontWeight: 600, color: '#8a3b0a' }}> 이미 있어요</span>}
                      </label>
                      {d.problems.map(p => <p key={p} style={{ fontSize: '12px', color: '#c8102e', margin: '2px 0' }}>• {p}</p>)}
                      {d.periods && (
                        <p style={{ fontSize: '12px', margin: '6px 0', display: 'flex', alignItems: 'center', gap: '8px', flexWrap: 'wrap' }}>
                          교시: {d.periods}
                          <button type="button" className="board-small-btn" style={{ minHeight: '36px' }} onClick={() => fillPeriods(d)}>교시로 시간 채우기</button>
                        </p>
                      )}
                      <details open={d.problems.length > 0} style={{ marginTop: '6px' }}>
                        <summary style={{ fontSize: '12px', cursor: 'pointer', minHeight: '32px', display: 'flex', alignItems: 'center' }}>내용 고치기</summary>
                        <div style={{ paddingTop: '8px' }}>
                          <CourseFields value={d.form} onChange={form => update(d.key, { form })} idPrefix={`draft-${d.key}`} />
                        </div>
                      </details>
                    </li>
                  ))}
                </ul>
              </>
            )}
            {error && <p role="alert" style={{ fontSize: '13px', color: '#c8102e', marginTop: '12px' }}>{error}</p>}
            <div style={{ display: 'flex', gap: '8px', justifyContent: 'flex-end', marginTop: '16px', flexWrap: 'wrap' }}>
              <button type="button" onClick={() => { setStep('input'); setError('') }} className="btn btn-outline-dark" style={{ fontSize: '12px' }}>다시 붙여넣기</button>
              <button type="button" onClick={handleSave} disabled={saving || chosen.length === 0 || chosen.some(d => !d.form.name.trim())}
                className="btn btn-dark" style={{ fontSize: '12px' }}>
                {saving ? '저장 중...' : `${chosen.length}과목 저장`}
              </button>
            </div>
          </>
        )}
      </div>
    </div>
  )
}
