import { useEffect, useState } from 'react'

/**
 * 인증 코드 남은 시간 (가입·학교 인증 공용)
 * - 서버가 보낸 남은 초(expiresInSeconds)를 받은 순간부터 셈. 폰 시계(Date) 대신 performance.now라 폰 시계가 틀려도 맞음
 * - start(seconds)를 다시 부르면 새로 셈. seconds가 없으면(예전 서버) 타이머를 안 보여 줌
 * - 반환: { left: 남은 초 | null, expired, start, stop }
 */
export function useCodeTimer() {
  const [deadline, setDeadline] = useState(null)
  const [now, setNow] = useState(() => performance.now())

  useEffect(() => {
    if (deadline == null) return
    const id = setInterval(() => setNow(performance.now()), 250)
    return () => clearInterval(id)
  }, [deadline])

  const left = deadline == null ? null : Math.max(0, Math.ceil((deadline - now) / 1000))
  return {
    left,
    expired: left === 0,
    start: (seconds) => {
      const t = performance.now()
      setNow(t)
      setDeadline(Number.isFinite(seconds) && seconds > 0 ? t + seconds * 1000 : null)
    },
    stop: () => setDeadline(null),
  }
}

export const formatLeft = (s) => `${Math.floor(s / 60)}:${String(s % 60).padStart(2, '0')}`

// 코드 입력 줄 아래 한 줄. 만료되면 빨간 안내로 바뀜 (매초 읽어 주지 않게 남은 시간은 aria-live 없음)
export default function CodeTimer({ left }) {
  if (left == null) return null
  if (left === 0) {
    return <span role="alert" className="code-timer expired">코드가 만료됐어요. 다시 받아 주세요</span>
  }
  return <span className="code-timer">코드 입력 남은 시간 {formatLeft(left)}</span>
}
