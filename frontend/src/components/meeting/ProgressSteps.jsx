// 미팅 진행 단계 (SPEC 9-5-0): 신청 → 짝 찾는 중 → 매칭됨 → 오픈채팅 → 모임
// step: 1~5 (지금 단계 강조, 지난 단계 체크). 0이면 막대 대신 이유 한 줄
export const STEPS = ['신청', '짝 찾는 중', '매칭됨', '오픈채팅', '모임']

const REASONS = {
  USER: '신청을 취소했어요.',
  NO_MATCH: '마감까지 짝이 생기지 않아 신청이 끝났어요. 다음 주에 다시 신청해 주세요.',
  MEETING_CANCELED: '관리자가 모임을 취소해서 신청이 취소됐어요.',
}

export const cancelReasonText = (reason) => REASONS[reason] || '신청이 취소됐어요.'

export default function ProgressSteps({ step, cancelReason, compact = false }) {
  if (!step) {
    return <p role="status" style={{ fontSize: '12px', color: '#5a5a5a', margin: 0 }}>{cancelReasonText(cancelReason)}</p>
  }
  return (
    <div>
      <ol aria-label={`진행 단계: ${STEPS[step - 1]}`} style={{ display: 'flex', listStyle: 'none', padding: 0, margin: 0, gap: '3px' }}>
        {STEPS.map((label, i) => {
          const n = i + 1
          const done = n < step
          const current = n === step
          return (
            <li key={label} aria-current={current ? 'step' : undefined} style={{ flex: 1, minWidth: 0 }}>
              <div style={{ height: '4px', background: done || current ? '#0a0a0a' : '#e0e0e0', opacity: done ? 0.45 : 1 }} />
              {!compact && (
                <span style={{ display: 'block', fontSize: '10px', marginTop: '4px', textAlign: 'center', whiteSpace: 'nowrap', overflow: 'hidden', textOverflow: 'ellipsis',
                  fontWeight: current ? 800 : 400, color: current ? '#0a0a0a' : '#a0a0a0' }}>{done ? '✓ ' : ''}{label}</span>
              )}
            </li>
          )
        })}
      </ol>
      {compact && <p style={{ fontSize: '12px', fontWeight: 700, margin: '6px 0 0' }}>{STEPS[step - 1]}</p>}
    </div>
  )
}
