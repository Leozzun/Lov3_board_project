import { describe, test, expect, vi, afterEach } from 'vitest'
import { render, screen, cleanup, fireEvent } from '@testing-library/react'
import ClassBadge from '../meeting/ClassBadge'
import ProgressSteps from '../meeting/ProgressSteps'
import Segmented from './Segmented'

// 공용 조각 (2026-12-15 시안): 공강 배지 명암, 진행 단계, 세그먼트
describe('공용 조각', () => {
  afterEach(() => cleanup())

  test('공강 배지: false → 검정(free), true → 옅은 유리(class), null → 없음', () => {
    const { container, rerender } = render(<ClassBadge value={false} />)
    expect(container.querySelector('.class-badge').className).toMatch(/\bfree\b/)
    expect(container.textContent).toBe('공강')
    rerender(<ClassBadge value={true} small />)
    expect(container.querySelector('.class-badge').className).toMatch(/\bclass\b/)
    expect(container.textContent).toBe('수업 있어요')
    rerender(<ClassBadge value={null} />)
    expect(container.querySelector('.class-badge')).toBeNull()
  })

  test('진행 단계: 지난·지금·남은 단계 구분, 지금 단계는 aria-current', () => {
    const { container } = render(<ProgressSteps step={2} />)
    expect([...container.querySelectorAll('li')].map(li => li.className)).toEqual(['done', 'current', 'todo', 'todo', 'todo'])
    expect(container.querySelector('[aria-current="step"]').textContent).toBe('짝 찾는 중')
    expect(screen.getByRole('list', { name: '진행 단계: 짝 찾는 중' })).toBeTruthy()
  })

  test('세그먼트: 선택된 칸은 aria-selected, 누르면 onChange', () => {
    const onChange = vi.fn()
    render(<Segmented label="모임 종류" items={[{ key: 'DEPT', label: '과팅' }, { key: 'SCHOOL', label: '학팅' }]} value="DEPT" onChange={onChange} />)
    expect(screen.getByRole('tab', { name: '과팅' }).getAttribute('aria-selected')).toBe('true')
    fireEvent.click(screen.getByRole('tab', { name: '학팅' }))
    expect(onChange).toHaveBeenCalledWith('SCHOOL')
  })
})
