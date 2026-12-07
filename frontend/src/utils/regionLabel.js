// 지역 표시 (서버 RegionResDto.name: "서울 성동구", 시/도 단위는 "부산"·"경남")
// 비수도권은 시/도 단위 한 줄 (sigungu = '전체', V18)
export const WHOLE_SIDO = '전체'

// 시/도 버튼·그룹 이름: 그 시/도 첫 지역의 짧은 이름 ("서울", "부산", "경남")
export const sidoShortName = (regions, sido) => {
  const first = regions.find(r => r.sido === sido)
  return first ? first.name.split(' ')[0] : sido
}

// 그룹(시/도) 안에서 보이는 이름: 시/군/구, 시/도 단위는 "○○ 전체"
export const regionOptionLabel = (r) => r.sigungu === WHOLE_SIDO ? `${r.name} 전체` : r.sigungu
