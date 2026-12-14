import { useEffect } from 'react'
import { HOURS, joinTime, minuteOptions, splitTime } from '../../utils/timetable'

/**
 * 24시간 시각 고르기 (2026-12-12): 시(00~23)·분(5분 단위) 선택 칸 두 개
 * <input type="time">은 브라우저·휴대폰 언어에 따라 오전/오후로 보여서 바꿈. 값은 "HH:MM" 그대로라 저장·겹침 검사는 같음
 * 값이 비어 있으면 fallback(기본 09:00)을 골라 두고 그 값으로 한 번 맞춤(보이는 값 = 저장할 값)
 */
export default function TimeSelect({ id, label, value, onChange, fallback = '09:00' }) {
  const { h, m } = splitTime(value, fallback)
  useEffect(() => {
    if (!value) onChange(joinTime(h, m))
  }, [value])      // eslint-disable-line react-hooks/exhaustive-deps

  const select = { minHeight: '44px', padding: '0 6px', border: '1px solid rgba(0,0,0,0.12)', borderRadius: '10px', background: 'var(--c-white)', fontSize: '16px' }
  return (
    <span role="group" aria-label={label} className="time-select" style={{ display: 'inline-flex', alignItems: 'center', gap: '2px' }}>
      <label className="sr-only" htmlFor={`${id}-h`}>{label} 시</label>
      <select id={`${id}-h`} value={h} onChange={e => onChange(joinTime(e.target.value, m))} style={select}>
        {HOURS.map(x => <option key={x} value={x}>{x}</option>)}
      </select>
      <span aria-hidden="true">:</span>
      <label className="sr-only" htmlFor={`${id}-m`}>{label} 분</label>
      <select id={`${id}-m`} value={m} onChange={e => onChange(joinTime(h, e.target.value))} style={select}>
        {minuteOptions(m).map(x => <option key={x} value={x}>{x}</option>)}
      </select>
    </span>
  )
}
