import { getFeatures } from '../api/axios'

// 켜고 꺼진 기능 (서버 GET /features, 한 번만 받아서 재사용). 못 받으면 전부 꺼진 것으로
// 예: identityVerification — 본인확인(셀카)·사진 변경 확인 (U2부터 기본 꺼짐)
let cached = null

export function loadFeatures() {
  if (!cached) {
    cached = getFeatures().then(r => r.data).catch(() => {
      cached = null
      return { identityVerification: false }
    })
  }
  return cached
}
