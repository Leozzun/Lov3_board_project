import { describe, test, expect, vi, afterEach } from 'vitest'
import { render, screen, cleanup, fireEvent, within } from '@testing-library/react'
import { useState } from 'react'
import TimeSelect from './TimeSelect'
import CourseFields from './CourseFields'

// 24시간 시간 고르기 (2026-12-12): 오전/오후 없이 시 00~23·분 5분 단위
describe('TimeSelect', () => {
  afterEach(() => cleanup())

  test('선택지는 00~23시·00~55분(5분), 오전/오후 글자 없음, "15:30"이면 15·30이 골라짐', () => {
    render(<TimeSelect id="t" label="시작" value="15:30" onChange={() => {}} />)
    const hour = screen.getByLabelText('시작 시')
    const minute = screen.getByLabelText('시작 분')
    expect([...hour.options].map(o => o.textContent)).toEqual(Array.from({ length: 24 }, (_, i) => String(i).padStart(2, '0')))
    expect([...minute.options].map(o => o.textContent)).toEqual(['00', '05', '10', '15', '20', '25', '30', '35', '40', '45', '50', '55'])
    expect(hour.value).toBe('15')
    expect(minute.value).toBe('30')
    expect(screen.getByRole('group', { name: '시작' }).textContent).not.toMatch(/오전|오후|AM|PM/)
  })

  test('시·분을 바꾸면 "HH:MM" 24시간 값으로', () => {
    const onChange = vi.fn()
    render(<TimeSelect id="t" label="끝" value="15:30" onChange={onChange} />)
    fireEvent.change(screen.getByLabelText('끝 분'), { target: { value: '45' } })
    expect(onChange).toHaveBeenLastCalledWith('15:45')
    fireEvent.change(screen.getByLabelText('끝 시'), { target: { value: '07' } })
    expect(onChange).toHaveBeenLastCalledWith('07:30')
  })

  test('값이 비어 있으면 fallback(09:00)을 골라 두고 그 값으로 맞춤, 목록 순서는 00부터 그대로', () => {
    const onChange = vi.fn()
    render(<TimeSelect id="t" label="시작" value="" fallback="09:00" onChange={onChange} />)
    expect(screen.getByLabelText('시작 시').value).toBe('09')
    expect(screen.getByLabelText('시작 시').options[0].textContent).toBe('00')
    expect(onChange).toHaveBeenCalledWith('09:00')
  })

  test('5분 단위 밖 값(10:52)도 사라지지 않고 보임', () => {
    render(<TimeSelect id="t" label="시작" value="10:52" onChange={() => {}} />)
    expect(screen.getByLabelText('시작 분').value).toBe('52')
  })
})

describe('CourseFields 시간 줄', () => {
  afterEach(() => cleanup())

  function Harness({ initial, onValue }) {
    const [v, setV] = useState(initial)
    return <CourseFields value={v} onChange={(n) => { setV(n); onValue(n) }} />
  }
  const base = { name: '자료구조', professor: '', room: '', credit: '3', major: false, colorIndex: 0, times: [] }

  test('시간 추가 → 09:00~10:15, 끝 시를 15로 바꾸면 times가 "15:15"', () => {
    const onValue = vi.fn()
    render(<Harness initial={base} onValue={onValue} />)
    fireEvent.click(screen.getByRole('button', { name: '+ 시간 추가' }))
    const start = screen.getByRole('group', { name: '시작' })
    expect(within(start).getByLabelText('시작 시').value).toBe('09')
    expect(screen.getByLabelText('끝 분', { selector: 'select' }).value).toBe('15')
    fireEvent.change(screen.getByLabelText('끝 시'), { target: { value: '15' } })
    expect(onValue).toHaveBeenLastCalledWith(expect.objectContaining({ times: [{ dayOfWeek: 1, startTime: '09:00', endTime: '15:15' }] }))
    expect(document.querySelector('input[type="time"]')).toBeNull()
  })
})
