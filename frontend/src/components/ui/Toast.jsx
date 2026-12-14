// 공용 토스트 (2026-12-15): 화면 아래(모바일은 하단 탭 위)에 잠깐. 화면 읽기 프로그램에도 읽힘
export default function Toast({ message }) {
  if (!message) return null
  return <div className="toast" role="status">{message}</div>
}
