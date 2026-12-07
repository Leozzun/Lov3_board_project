// Google Places 데이터(이름·주소)를 Google 지도 밖에서 보여줄 때 붙이는 출처 표시
// 규칙(Places API 정책): 문구 "Google Maps" 그대로(번역·대소문자 변경·줄바꿈 금지), 글꼴 Roboto/sans-serif 400, 12~16px, #5E5E5E 등
export default function GoogleMapsAttribution({ style }) {
  return (
    <span translate="no" aria-label="Google Maps"
      style={{ fontFamily: 'Roboto, Arial, sans-serif', fontWeight: 400, fontSize: '12px', letterSpacing: 'normal',
        color: '#5E5E5E', whiteSpace: 'nowrap', ...style }}>
      Google Maps
    </span>
  )
}
