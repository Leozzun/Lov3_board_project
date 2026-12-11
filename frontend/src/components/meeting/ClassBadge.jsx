// 공강 표시 (U6-a): 모임 시작부터 2시간 동안 내 수업이 있는지 (서버 classAtMeeting, 내 시간표 기준)
// false → "공강", true → 회색 "수업 있어요", null(그 학기 시간표 없음·관리자) → 표시 없음
export const CLASS_HINT = '공강: 모임 시작부터 2시간 동안 내 수업이 없는 모임이에요. 내 시간표로만 확인하고, 다른 사람에게는 보이지 않아요.'

export default function ClassBadge({ value, small = false }) {
  if (value !== true && value !== false) return null
  const free = value === false
  return (
    <span className="class-badge" title={free ? '모임 시작부터 2시간 동안 내 수업이 없어요' : '모임 시작부터 2시간 안에 내 수업이 있어요'}
      style={{ display: 'inline-block', fontSize: small ? '11px' : '12px', fontWeight: 700, whiteSpace: 'nowrap', padding: small ? '1px 7px' : '3px 8px',
        borderRadius: small ? '6px' : 0, color: free ? '#1b6b3a' : '#5a5a5a', background: free ? '#e6f4ea' : '#f0f0f0' }}>
      {free ? '공강' : '수업 있어요'}
    </span>
  )
}
