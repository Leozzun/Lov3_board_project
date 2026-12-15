import { useCallback, useEffect, useRef, useState } from 'react'
import { useLocation, useNavigate } from 'react-router-dom'

// 공용 토스트 (2026-12-15): 화면 아래(모바일은 하단 탭 위)에 잠깐. 화면 읽기 프로그램에도 읽힘
export default function Toast({ message }) {
  if (!message) return null
  return <div className="toast" role="status">{message}</div>
}

export const TOAST_MS = 3000

// 토스트 상태 (2026-12-16): show(msg) → TOAST_MS 뒤 반드시 사라짐.
// 타이머는 ref에만 두고 화면 이동·다시 그리기와 묶지 않음 (예전 Navbar는 location이 바뀌면 타이머를 지우고 다시 안 걸어서 계속 떠 있었음).
// 새 토스트가 오면 이전 타이머를 지우고 새로 셈. 컴포넌트가 사라질 때만 정리
export function useToast(duration = TOAST_MS) {
  const [message, setMessage] = useState('')
  const timer = useRef(null)
  const show = useCallback((msg) => {
    clearTimeout(timer.current)
    setMessage(msg)
    timer.current = setTimeout(() => setMessage(''), duration)
  }, [duration])
  useEffect(() => () => clearTimeout(timer.current), [])
  return [message, show]
}

// 다른 화면이 navigate(to, { state: { toast } })로 넘긴 안내를 한 번만 보여줌 (Navbar 한 곳에서만 사용).
// 보여준 뒤 기록(history)의 state에서 toast를 지워서 다른 화면 갔다가 뒤로 와도 다시 뜨지 않게 (state의 다른 값은 유지)
export function usePassedToast(show) {
  const location = useLocation()
  const navigate = useNavigate()
  const passed = location.state?.toast
  useEffect(() => {
    if (!passed) return
    show(passed)
    const { toast, ...rest } = location.state   // eslint-disable-line no-unused-vars
    navigate(location.pathname + location.search + location.hash, { replace: true, state: Object.keys(rest).length ? rest : null })
  }, [location.key])   // eslint-disable-line react-hooks/exhaustive-deps
}
