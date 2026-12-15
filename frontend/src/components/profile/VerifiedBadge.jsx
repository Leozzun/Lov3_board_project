// 학교 인증 배지: 메인 색(--black) 원 + 흰색 체크 (U2: 본인확인 배지에서 학교 인증 배지로)
// size: 지름(px). 이름 글자 크기에 맞춰 사용 (프로필 상단 22, 작성자 창 18)
// schoolName: 툴팁·스크린리더 "○○대학교 인증"
export default function VerifiedBadge({ size = 16, schoolName }) {
  const label = schoolName ? `${schoolName} 인증` : '학교 인증'
  return (
    <svg width={size} height={size} viewBox="0 0 24 24" role="img" aria-label={label}
      style={{ display: 'inline-block', verticalAlign: '-0.12em', marginLeft: '0.3em', flexShrink: 0 }}>
      <title>{label}</title>
      <circle cx="12" cy="12" r="12" fill="var(--c-text)" />
      <path d="M6.8 12.4l3.4 3.4 7-7.2" fill="none" stroke="var(--c-white)" strokeWidth="2.6" strokeLinecap="round" strokeLinejoin="round" />
    </svg>
  )
}
