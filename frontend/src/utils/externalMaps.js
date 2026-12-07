// 지도 검색 링크 (API·키 없음). 저장된 이름(+지역)으로만 검색 — Google 주소·좌표는 넘기지 않음
// - 카카오: 공식 "지도 URL" https://map.kakao.com/link/search/검색어 (PC·모바일 웹으로 자동 연결)
// - 네이버: https://map.naver.com/p/search/검색어 (네이버 지도 웹 주소 형식. 공식 문서화된 웹 링크는 없음)
// - Google(수동 장소, place_id 없음): 공식 Maps URLs 검색 https://www.google.com/maps/search/?api=1&query=검색어
//   (Google 장소는 place_id 링크 mapsUrl을 씀)
const searchText = (place) => [place.regionName, place.placeName].filter(Boolean).join(' ')

export const kakaoMapSearchUrl = (place) => `https://map.kakao.com/link/search/${encodeURIComponent(searchText(place))}`
export const naverMapSearchUrl = (place) => `https://map.naver.com/p/search/${encodeURIComponent(searchText(place))}`
export const googleMapSearchUrl = (place) => `https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(searchText(place))}`
