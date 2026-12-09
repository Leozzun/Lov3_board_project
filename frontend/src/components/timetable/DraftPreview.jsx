import { useState } from 'react'
import { addTimetableCourses } from '../../api/axios'
import { hhmm, periodsToTimes, dayLabel } from '../../utils/timetable'
import CourseFields from './CourseFields'

// 같은 과목인지: 공백은 모두 빼고 대소문자 무시 (서버 TimetableDraftParser와 같음)
const norm = (name) => name.replace(/\s+/g, '').toLowerCase()

// 서버 초안 → 미리보기 상태 (같은 이름이 이미 있으면 "넣기"를 기본으로 끔)
export function toDrafts(courses, existingCourses) {
  const existing = new Set(existingCourses.map(c => norm(c.name)))
  return courses.map((c, i) => ({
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
  }))
}

/**
 * AI 초안 미리보기 → 고치기 → 한 번에 저장 (U4-4 글 붙여넣기·U4-5 사진 공용)
 * - 과목마다 "넣기" 체크 + 요일·시간을 크게(사진에서 요일이 밀리지 않았는지 바로 확인) + 못 읽은 칸 안내 + 과목 입력 칸(CourseFields)
 * - 교시만 있는 과목은 "교시 → 시각" 도우미(1교시 시작·한 교시 길이)
 * - thumbnail: 사진 미리보기 URL (브라우저 메모리에만 있음, 비교용)
 * - 저장은 batch(전부 또는 하나도), 기존 학기에 더함
 */
export default function DraftPreview({ year, term, initialDrafts, notices, source, thumbnail, onBack, backLabel, onSaved }) {
  const [drafts, setDrafts] = useState(initialDrafts)
  const [period, setPeriod] = useState({ start: '09:00', minutes: 60 })
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState('')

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
        source,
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
    <>
      {thumbnail && (
        <details style={{ marginBottom: '12px' }}>
          <summary style={{ fontSize: '13px', cursor: 'pointer', minHeight: '36px', display: 'flex', alignItems: 'center' }}>올린 사진 보기 (저장 안 됨)</summary>
          <img src={thumbnail} alt="올린 시간표 사진" style={{ width: '100%', maxHeight: '50dvh', objectFit: 'contain', background: '#f5f5f5', marginTop: '6px' }} />
        </details>
      )}
      {notices.map(n => <p key={n} role="status" style={{ fontSize: '12px', color: '#8a3b0a', marginBottom: '8px' }}>{n}</p>)}
      {drafts.length === 0 ? (
        <p style={{ fontSize: '14px', padding: '12px 0' }}>과목을 찾지 못했어요. 다시 시도하거나 직접 추가해 주세요.</p>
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
                <div style={{ display: 'flex', gap: '6px', flexWrap: 'wrap', margin: '2px 0 6px' }} aria-label="요일과 시간">
                  {d.form.times.length === 0 ? (
                    <span style={{ fontSize: '14px', color: '#5a5a5a' }}>시간 없음</span>
                  ) : d.form.times.map((t, i) => (
                    <span key={i} style={{ fontSize: '16px', fontWeight: 800, background: '#f0f0f0', padding: '4px 10px' }}>
                      {dayLabel(Number(t.dayOfWeek))} <span style={{ fontWeight: 600 }}>{t.startTime}~{t.endTime}</span>
                    </span>
                  ))}
                </div>
                {d.problems.map(p => <p key={p} style={{ fontSize: '12px', color: '#c8102e', margin: '2px 0' }}>• {p}</p>)}
                {d.periods && (
                  <p style={{ fontSize: '12px', margin: '6px 0', display: 'flex', alignItems: 'center', gap: '8px', flexWrap: 'wrap' }}>
                    교시: {d.periods}
                    <button type="button" className="board-small-btn" style={{ minHeight: '36px' }} onClick={() => fillPeriods(d)}>교시로 시간 채우기</button>
                  </p>
                )}
                <details open={d.problems.length > 0} style={{ marginTop: '6px' }}>
                  <summary style={{ fontSize: '13px', cursor: 'pointer', minHeight: '36px', display: 'flex', alignItems: 'center' }}>요일·시간·내용 고치기</summary>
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
        <button type="button" onClick={onBack} className="btn btn-outline-dark" style={{ fontSize: '12px' }}>{backLabel}</button>
        <button type="button" onClick={handleSave} disabled={saving || chosen.length === 0 || chosen.some(d => !d.form.name.trim())}
          className="btn btn-dark" style={{ fontSize: '12px' }}>
          {saving ? '저장 중...' : `${chosen.length}과목 저장`}
        </button>
      </div>
    </>
  )
}
