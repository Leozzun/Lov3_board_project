// 장소 상세 Google 정보(주소)를 이 브라우저 탭의 메모리에서만 10분 재사용
// - JS 변수에만 둠: 새로고침·탭 닫기로 사라짐. localStorage·sessionStorage·서버·DB에는 저장하지 않음
// - 성공한 응답만 재사용 (한도·오류로 대체 표시된 응답은 다음에 다시 시도)
const TTL_MS = 10 * 60 * 1000
const memory = new Map()   // placeId → { data, at }

export function recallPlaceGoogle(placeId) {
  const hit = memory.get(placeId)
  if (!hit) return null
  if (Date.now() - hit.at > TTL_MS) {
    memory.delete(placeId)
    return null
  }
  return hit.data
}

export function rememberPlaceGoogle(placeId, data) {
  if (data?.available) memory.set(placeId, { data, at: Date.now() })
}
