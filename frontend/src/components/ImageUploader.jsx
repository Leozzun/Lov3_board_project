import { useState } from 'react'

// 업로드 기준 (서버 S3FileService와 같음. 서버도 다시 검사함)
const MAX_SIZE = 10 * 1024 * 1024
const ALLOWED_TYPES = ['image/jpeg', 'image/png', 'image/webp']
const ALLOWED_EXT = /\.(jpe?g|png|webp)$/i
const HEIC = /\.(heic|heif)$/i

// 파일을 고른 직후 검사. 문제가 있으면 안내 문구, 없으면 null
function checkFile(file) {
  if (HEIC.test(file.name) || /^image\/hei[cf]/.test(file.type)) {
    return 'HEIC는 지원하지 않아요. JPG, PNG, WEBP로 올려주세요.'
  }
  const typeOk = file.type ? ALLOWED_TYPES.includes(file.type) : ALLOWED_EXT.test(file.name)
  if (!typeOk) return 'jpg, png, webp 이미지만 올릴 수 있습니다.'
  if (file.size > MAX_SIZE) return '파일은 10MB 이하만 올릴 수 있습니다.'
  return null
}

// 업로드 실패 이유: 서버 ErrorResDto의 message를 그대로 사용
function errorMessage(err) {
  const message = err.response?.data?.message
  if (message) return message
  // Nginx가 크기 초과로 막으면 JSON이 아닌 HTML 413이 옴
  if (err.response?.status === 413) return '파일은 10MB 이하만 올릴 수 있습니다.'
  return '이미지 업로드에 실패했습니다'
}

// currentImg: 처음 미리보기에 쓸 이미지 URL (서명 URL)
// onUploaded: 업로드 성공 시 S3 키(imageKey)를 넘겨줌 → 폼에 저장해서 등록/수정 요청에 그대로 보냄
export default function ImageUploader({ currentImg, onUploaded, uploadFn }) {
  const [preview, setPreview] = useState(currentImg || '')
  const [uploading, setUploading] = useState(false)

  const handleFile = async (e) => {
    const file = e.target.files[0]
    e.target.value = ''   // 같은 파일을 다시 골라도 onChange가 동작하도록
    if (!file) return
    const problem = checkFile(file)
    if (problem) {
      alert(problem)
      return
    }
    setPreview(URL.createObjectURL(file))
    setUploading(true)
    try {
      const res = await uploadFn(file)
      onUploaded(res.data.imageKey)
    } catch (err) {
      alert(errorMessage(err))
      setPreview(currentImg || '')
    } finally {
      setUploading(false)
    }
  }

  return (
    <div>
      {preview && (
        <div style={{
          width: '100%', height: '160px', marginBottom: '12px',
          background: `url(${preview}) center/cover`,
          border: '1px solid #e8e8e8',
        }} />
      )}
      <label style={{
        display: 'inline-block', padding: '10px 20px',
        border: '1.5px solid #0a0a0a', fontSize: '12px', fontWeight: '700',
        letterSpacing: '0.5px', cursor: 'pointer',
        background: uploading ? '#f0f0f0' : '#fff',
        color: uploading ? '#a0a0a0' : '#0a0a0a',
      }}>
        {uploading ? '업로드 중...' : preview ? '사진 변경' : '사진 선택'}
        <input type="file" accept="image/jpeg,image/png,image/webp,.jpg,.jpeg,.png,.webp" onChange={handleFile} style={{ display: 'none' }} disabled={uploading} />
      </label>
      {preview && !uploading && (
        <span style={{ marginLeft: '12px', fontSize: '12px', color: '#a0a0a0' }}>✓ 업로드 완료</span>
      )}
    </div>
  )
}
