// 본인확인 배지: LOV3 메인 색(--black) 원 + 흰색 체크 (관리자가 포즈 셀카와 프로필 사진을 비교해 승인)
// size: 지름(px). 이름 글자 크기에 맞춰 사용 (프로필 상단 22, 작성자·신청자 창 18)
export default function VerifiedBadge({ size = 16 }) {
  return (
    <svg width={size} height={size} viewBox="0 0 24 24" role="img" aria-label="본인확인 완료"
      style={{ display: 'inline-block', verticalAlign: '-0.12em', marginLeft: '0.3em', flexShrink: 0 }}>
      <title>본인확인 완료</title>
      <circle cx="12" cy="12" r="12" fill="var(--black, #0a0a0a)" />
      <path d="M6.8 12.4l3.4 3.4 7-7.2" fill="none" stroke="#fff" strokeWidth="2.6" strokeLinecap="round" strokeLinejoin="round" />
    </svg>
  )
}
