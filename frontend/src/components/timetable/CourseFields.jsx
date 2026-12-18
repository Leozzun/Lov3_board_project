import { DAYS, PALETTE } from '../../utils/timetable'
import TimeSelect from './TimeSelect'

/**
 * 과목 입력 칸 (U4-1). 직접 추가·수정 창과 나중 AI 미리보기(U4-4·U4-5)의 각 줄에서 같이 씀
 * value: { name, professor, room, credit, major, colorIndex, times: [{ dayOfWeek, startTime, endTime }] }
 * nameInput: 이름 칸을 바꿔 끼울 때 (id) => 요소 (과목 추가 창의 자동완성)
 * idPrefix: 한 화면에 여러 개를 놓을 때 label 연결용
 * plain: 전공·색상 칸 없이 (관리자 시간표 등록)
 */
export default function CourseFields({ value, onChange, idPrefix = 'course', nameInput, plain }) {
  const set = (key, v) => onChange({ ...value, [key]: v })
  const setTime = (i, key, v) => set('times', value.times.map((t, j) => (j === i ? { ...t, [key]: v } : t)))
  const id = (name) => `${idPrefix}-${name}`

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: '16px' }}>
      <div className="form-group">
        <label htmlFor={id('name')}>과목 이름</label>
        {nameInput ? nameInput(id('name'))
          : <input id={id('name')} value={value.name} maxLength={50} onChange={e => set('name', e.target.value)} placeholder="예: 자료구조" />}
      </div>
      <div style={{ display: 'grid', gridTemplateColumns: 'repeat(2, minmax(0, 1fr))', gap: '12px' }}>
        <div className="form-group">
          <label htmlFor={id('professor')}>교수 (선택)</label>
          <input id={id('professor')} value={value.professor} maxLength={30} onChange={e => set('professor', e.target.value)} />
        </div>
        <div className="form-group">
          <label htmlFor={id('room')}>강의실 (선택)</label>
          <input id={id('room')} value={value.room} maxLength={30} onChange={e => set('room', e.target.value)} />
        </div>
      </div>
      <div style={{ display: 'flex', gap: '16px', alignItems: 'flex-end', flexWrap: 'wrap' }}>
        <div className="form-group" style={{ width: '96px' }}>
          <label htmlFor={id('credit')}>학점</label>
          <input id={id('credit')} type="number" inputMode="decimal" min="0" max="10" step="0.5" value={value.credit} onChange={e => set('credit', e.target.value)} />
        </div>
        {!plain && (
          <label className="board-check" style={{ minHeight: '44px' }}>
            <input type="checkbox" checked={value.major} onChange={e => set('major', e.target.checked)} />
            전공
          </label>
        )}
      </div>

      {!plain && <fieldset style={{ border: 'none', padding: 0, margin: 0 }}>
        <legend style={{ fontSize: '12px', fontWeight: 700, marginBottom: '8px' }}>색상</legend>
        <div style={{ display: 'flex', gap: '6px', flexWrap: 'wrap' }}>
          {PALETTE.map((c, i) => (
            <button key={i} type="button" onClick={() => set('colorIndex', i)} aria-label={`색상 ${i + 1}`} aria-pressed={value.colorIndex === i}
              style={{ width: '32px', height: '32px', borderRadius: '50%', background: c.bg, cursor: 'pointer',
                border: value.colorIndex === i ? `3px solid ${c.fg}` : '1px solid rgba(0,0,0,0.12)' }} />
          ))}
        </div>
      </fieldset>}

      <fieldset style={{ border: 'none', padding: 0, margin: 0 }}>
        <legend style={{ fontSize: '12px', fontWeight: 700, marginBottom: '8px' }}>시간 (온라인 강의처럼 시간이 없으면 비워 둬도 돼요)</legend>
        {value.times.map((t, i) => (
          <div key={i} className="tt-time-row" style={{ display: 'flex', gap: '6px', alignItems: 'center', flexWrap: 'wrap', marginBottom: '8px' }}>
            <label className="sr-only" htmlFor={id(`day-${i}`)}>요일</label>
            <select id={id(`day-${i}`)} value={t.dayOfWeek} onChange={e => setTime(i, 'dayOfWeek', Number(e.target.value))}
              style={{ minHeight: '44px', padding: '0 8px', border: '1px solid rgba(0,0,0,0.12)', borderRadius: '10px', background: 'var(--c-white)' }}>
              {DAYS.map((d, j) => <option key={d} value={j + 1}>{d}</option>)}
            </select>
            <TimeSelect id={id(`start-${i}`)} label="시작" value={t.startTime} fallback="09:00" onChange={v => setTime(i, 'startTime', v)} />
            <span className="tt-time-end" style={{ display: 'inline-flex', alignItems: 'center', gap: '6px' }}>
            <span aria-hidden="true">~</span>
            <TimeSelect id={id(`end-${i}`)} label="끝" value={t.endTime} fallback="10:15" onChange={v => setTime(i, 'endTime', v)} />
            <button type="button" className="ui-btn soft sm" aria-label={`${i + 1}번째 시간 지우기`}
              onClick={() => set('times', value.times.filter((_, j) => j !== i))} style={{ minHeight: '44px' }}>×</button>
            </span>
          </div>
        ))}
        {value.times.length < 7 && (
          <button type="button" className="ui-btn soft sm" style={{ minHeight: '44px' }}
            onClick={() => set('times', [...value.times, { dayOfWeek: 1, startTime: '09:00', endTime: '10:15' }])}>
            + 시간 추가
          </button>
        )}
      </fieldset>
    </div>
  )
}
