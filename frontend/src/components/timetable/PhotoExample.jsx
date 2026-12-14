/**
 * 사진 창 "이렇게 찍으면 잘 돼요" 예시 (2026-12-10, 2026-12-15 흑백). 실제 캡처 대신 가짜 과목·교수로 직접 그린 작은 격자형 시간표 + 목록형 한 줄
 */
const DAYS = ['월', '화', '수', '목', '금']
const ROWS = ['1\n09:00', '2\n10:00', '3\n11:00']
// [행, 요일 열, 줄들]
const CELLS = [
  [0, 0, ['자료구조', '김교수', '공학관 101']],
  [1, 0, ['자료구조', '김교수', '공학관 101']],
  [1, 2, ['통계학', '이교수', '인문관 203']],
  [2, 3, ['영어회화', '박교수', '어학관 3층']],
]

export default function PhotoExample() {
  const timeW = 40, colW = 58, headH = 20, rowH = 46
  const w = timeW + colW * DAYS.length, h = headH + rowH * ROWS.length
  return (
    <div style={{ background: 'var(--c-shade)', borderRadius: '12px', padding: '12px 14px', marginBottom: '12px' }}>
      <p style={{ fontSize: '13px', fontWeight: 700, marginBottom: '6px' }}>이렇게 찍으면 잘 돼요</p>
      <svg viewBox={`0 0 ${w} ${h}`} width="100%" style={{ maxWidth: '340px', display: 'block', background: '#FFFFFF', borderRadius: '6px' }}
        role="img" aria-label="예시 시간표: 머리글에 시간과 월~금이 보이고, 칸마다 과목·교수·강의실이 선명하게 보이는 표">
        <rect x="0.5" y="0.5" width={w - 1} height={headH} fill="#F2F2F2" />
        {['시간', ...DAYS].map((d, i) => (
          <text key={d} x={i === 0 ? timeW / 2 : timeW + colW * (i - 1) + colW / 2} y={14} fontSize="10" fontWeight="700" textAnchor="middle" fill="#111111">{d}</text>
        ))}
        {ROWS.map((r, i) => r.split('\n').map((line, j) => (
          <text key={`${i}-${j}`} x={timeW / 2} y={headH + rowH * i + 18 + j * 12} fontSize="9" textAnchor="middle" fill="#3A3A3C">{line}</text>
        )))}
        {CELLS.map(([row, col, lines]) => (
          <g key={`${row}-${col}`}>
            <rect x={timeW + colW * col + 2} y={headH + rowH * row + 2} width={colW - 4} height={rowH - 4} fill="#E5E8EB" />
            {lines.map((line, j) => (
              <text key={line} x={timeW + colW * col + colW / 2} y={headH + rowH * row + 14 + j * 11} fontSize="8.5" textAnchor="middle" fill="#111111">{line}</text>
            ))}
          </g>
        ))}
        {[...Array(DAYS.length + 2)].map((_, i) => {
          const x = i === 0 ? 0.5 : Math.min(timeW + colW * (i - 1), w - 0.5)
          return <line key={`v${i}`} x1={x} y1="0" x2={x} y2={h} stroke="#C7C7CC" strokeWidth="1" />
        })}
        {[...Array(ROWS.length + 2)].map((_, i) => {
          const y = i === 0 ? 0.5 : Math.min(headH + rowH * (i - 1), h - 0.5)
          return <line key={`h${i}`} x1="0" y1={y} x2={w} y2={y} stroke="#C7C7CC" strokeWidth="1" />
        })}
      </svg>
      <p style={{ fontSize: '12px', color: 'var(--c-sub1)', margin: '8px 0 2px' }}>목록형 예시 (한 줄 = 한 과목)</p>
      <p style={{ fontSize: '12px', fontFamily: 'monospace', background: 'var(--c-white)', border: '1px solid rgba(0,0,0,0.08)', borderRadius: '6px', padding: '4px 6px', overflowX: 'auto', whiteSpace: 'nowrap' }}>
        자료구조 | 김교수 | 3 | 월(1-2) 공학관 101
      </p>
      <ul style={{ fontSize: '13px', color: 'var(--c-sub1)', lineHeight: 1.6, margin: '8px 0 0', paddingLeft: '18px' }}>
        <li>표 전체가 잘린 데 없이 나오게</li>
        <li>글씨가 선명하게 (확대해서 캡처)</li>
        <li>가능하면 목록형 화면이나 글 붙여넣기</li>
      </ul>
    </div>
  )
}
