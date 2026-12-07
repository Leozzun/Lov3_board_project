// 장소 카테고리 (서버 Place.CATEGORIES와 같은 값)
export const PLACE_CATEGORIES = [
  { code: 'CAFE', label: '카페' },
  { code: 'FOOD', label: '식당' },
  { code: 'BAR', label: '술집' },
  { code: 'CULTURE', label: '전시·문화' },
  { code: 'ATTRACTION', label: '관광·산책' },
  { code: 'ETC', label: '기타' },
]

export const placeCategoryLabel = (code) => PLACE_CATEGORIES.find(c => c.code === code)?.label || ''
