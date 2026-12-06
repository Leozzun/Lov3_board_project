// 사진 파일 검사·오류 문구 (서버 S3FileService와 같은 기준. 서버도 다시 검사함)
export const MAX_IMAGE_SIZE = 10 * 1024 * 1024
export const IMAGE_ACCEPT = 'image/jpeg,image/png,image/webp,.jpg,.jpeg,.png,.webp'
const ALLOWED_TYPES = ['image/jpeg', 'image/png', 'image/webp']
const ALLOWED_EXT = /\.(jpe?g|png|webp)$/i
const HEIC = /\.(heic|heif)$/i

// 파일을 고른 직후 검사. 문제가 있으면 안내 문구, 없으면 null
export function checkImageFile(file) {
  if (HEIC.test(file.name) || /^image\/hei[cf]/.test(file.type)) {
    return 'HEIC는 지원하지 않아요. JPG, PNG, WEBP로 올려주세요.'
  }
  const typeOk = file.type ? ALLOWED_TYPES.includes(file.type) : ALLOWED_EXT.test(file.name)
  if (!typeOk) return 'jpg, png, webp 이미지만 올릴 수 있습니다.'
  if (file.size > MAX_IMAGE_SIZE) return '파일은 10MB 이하만 올릴 수 있습니다.'
  return null
}

// 업로드 실패 이유: 서버 ErrorResDto의 message를 그대로 사용
export function uploadErrorMessage(err) {
  const message = err.response?.data?.message
  if (message) return message
  // Nginx가 크기 초과로 막으면 JSON이 아닌 HTML 413이 옴
  if (err.response?.status === 413) return '파일은 10MB 이하만 올릴 수 있습니다.'
  return '이미지 업로드에 실패했습니다'
}
