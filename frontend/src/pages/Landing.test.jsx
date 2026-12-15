import { test, expect } from 'vitest'
import { render, screen } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import Landing from './Landing'

// 시작 페이지 (2026-12-16 B안): 첫 화면·맨 아래는 검은 유리 블록, 기능 카드는 유리(가운데만 검정), 그림은 흑백
test('검은 유리 첫 화면, 기능 카드 3개(가운데만 검정), 노란색 없음', () => {
  const { container } = render(<MemoryRouter><Landing /></MemoryRouter>)
  expect(screen.getByRole('heading', { level: 1 }).closest('section').classList.contains('ui-card-dark')).toBe(true)
  const cards = [...container.querySelectorAll('.landing-features > div')]
  expect(cards.map(c => c.className)).toEqual(['ui-card', 'ui-card-dark', 'ui-card'])
  expect(container.innerHTML).not.toMatch(/#f5c542/i)
  expect(screen.getAllByRole('link', { name: '가입하기' })).toHaveLength(2)
})
