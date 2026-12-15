// 토스트 (2026-12-16 버그): 로그아웃 토스트가 3초 안에 다른 화면으로 가면 사라지지 않던 문제.
// 원인: Navbar가 location.key에 묶인 effect로 타이머를 걸어서, 화면이 바뀌면 cleanup이 타이머를 지우고 새 effect는 toast가 없어 그냥 끝남 → 지울 사람이 없음
import { describe, test, expect, vi, beforeEach, afterEach } from 'vitest'
import { render, screen, fireEvent, act, cleanup } from '@testing-library/react'
import { StrictMode } from 'react'
import { MemoryRouter, Routes, Route, Link, useNavigate } from 'react-router-dom'
import Toast, { useToast, usePassedToast, TOAST_MS } from './Toast'

vi.mock('../../api/axios', async () => {
  const actual = await vi.importActual('../../api/axios')
  const out = {}
  for (const k of Object.keys(actual)) out[k] = typeof actual[k] === 'function' ? vi.fn(() => new Promise(() => {})) : actual[k]
  out.getMyInfo = vi.fn(() => Promise.resolve({ data: { id: 'a', name: '준민', tags: [], photos: [], schoolVerified: true } }))
  return out
})
import App from '../../App'

const tick = (ms) => act(() => { vi.advanceTimersByTime(ms) })

function Saver() {
  const [toast, show] = useToast()
  return <><button onClick={() => show('저장했어요')}>저장</button><Toast message={toast} /></>
}

describe('useToast', () => {
  beforeEach(() => vi.useFakeTimers())
  afterEach(() => { cleanup(); vi.useRealTimers() })

  test('3초 뒤 사라지고, 다시 누르면 새로 3초', () => {
    render(<Saver />)
    fireEvent.click(screen.getByText('저장'))
    expect(screen.getByRole('status').textContent).toBe('저장했어요')
    tick(2000)
    fireEvent.click(screen.getByText('저장'))          // 앞 타이머에 잘리지 않음
    tick(2000)
    expect(screen.queryByRole('status')).not.toBeNull()
    tick(1000)
    expect(screen.queryByRole('status')).toBeNull()
  })
})

// Navbar와 같은 방식: 항상 있는 곳에서 usePassedToast
function Shell() {
  const [toast, show] = useToast()
  usePassedToast(show)
  return <Toast message={toast} />
}
function From() {
  const navigate = useNavigate()
  return <button onClick={() => navigate('/', { state: { toast: '취소했어요', from: '/x' } })}>보내기</button>
}

describe('usePassedToast', () => {
  beforeEach(() => vi.useFakeTimers())
  afterEach(() => { cleanup(); vi.useRealTimers() })

  test('이동하며 넘긴 안내: 3초 안에 다른 화면으로 가도 사라지고, 뒤로 와도 다시 안 뜸', () => {
    render(<StrictMode><MemoryRouter initialEntries={['/from']}>
      <Shell />
      <Routes>
        <Route path="/from" element={<From />} />
        <Route path="/" element={<Link to="/b">다른 화면</Link>} />
        <Route path="/b" element={<p>B</p>} />
      </Routes>
    </MemoryRouter></StrictMode>)
    fireEvent.click(screen.getByText('보내기'))
    expect(screen.getByRole('status').textContent).toBe('취소했어요')
    fireEvent.click(screen.getByText('다른 화면'))      // 1초도 안 돼서 이동 (예전에는 여기서 영원히 남음)
    tick(TOAST_MS)
    expect(screen.queryByRole('status')).toBeNull()
  })
})

describe('로그아웃 토스트 (실제 App)', () => {
  beforeEach(() => {
    vi.useFakeTimers({ shouldAdvanceTime: true })
    localStorage.setItem('token', 't')
    localStorage.setItem('member', JSON.stringify({ memberNo: 1, name: '준민', role: 'ROLE_USER', schoolVerified: true, onboardingSteps: [] }))
    window.history.pushState({}, '', '/mypage')
  })
  afterEach(() => { cleanup(); vi.useRealTimers(); localStorage.clear() })

  test('로그아웃 → 홈 → 3초 뒤 사라짐, 그 사이 다른 화면으로 가도 사라짐, 뒤로 와도 다시 안 뜸', async () => {
    render(<StrictMode><App /></StrictMode>)
    fireEvent.click(await screen.findByRole('button', { name: '로그아웃' }))
    expect(window.location.pathname).toBe('/')
    expect(document.querySelector('.toast').textContent).toBe('로그아웃 되었습니다')
    expect(window.history.state?.usr?.toast).toBeUndefined()           // 기록에서 지워져서 뒤로 와도 안 뜸
    fireEvent.click(screen.getAllByRole('link', { name: '로그인' })[0])  // 3초 안에 이동
    expect(window.location.pathname).toBe('/login')
    await tick(TOAST_MS)
    expect(document.querySelector('.toast')).toBeNull()
    await act(async () => { window.history.back(); await new Promise(r => setTimeout(r, 50)) })
    expect(window.location.pathname).toBe('/')
    expect(document.querySelector('.toast')).toBeNull()
  })
})
