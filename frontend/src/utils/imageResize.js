// 브라우저에서 사진을 긴 변 maxSide px JPEG로 줄이기 (U4-5 시간표 사진). 원본은 서버로 보내지 않음
// - createImageBitmap의 imageOrientation: 'from-image'로 휴대폰 사진 회전 반영
// - 캔버스로 다시 그려서 저장하므로 위치 같은 사진 정보(EXIF)는 빠짐 (서버도 한 번 더 지움)
// - 브라우저가 못 읽는 형식(HEIC 등)이면 null
export async function resizeToJpeg(file, maxSide = 1600, quality = 0.85) {
  let bitmap
  try {
    bitmap = await createImageBitmap(file, { imageOrientation: 'from-image' })
  } catch {
    return null
  }
  const scale = Math.min(1, maxSide / Math.max(bitmap.width, bitmap.height))
  const canvas = document.createElement('canvas')
  canvas.width = Math.round(bitmap.width * scale)
  canvas.height = Math.round(bitmap.height * scale)
  const ctx = canvas.getContext('2d')
  ctx.fillStyle = '#fff'
  ctx.fillRect(0, 0, canvas.width, canvas.height)
  ctx.drawImage(bitmap, 0, 0, canvas.width, canvas.height)
  bitmap.close?.()
  return new Promise(resolve => canvas.toBlob(blob => resolve(blob), 'image/jpeg', quality))
}
