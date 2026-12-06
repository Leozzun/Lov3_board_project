import { useState } from 'react'
import { checkImageFile, uploadErrorMessage, IMAGE_ACCEPT } from '../utils/imageFile'

// currentImg: 처음 미리보기에 쓸 이미지 URL (서명 URL)
// onUploaded: 업로드 성공 시 S3 키(imageKey)를 넘겨줌 → 폼에 저장해서 등록/수정 요청에 그대로 보냄
export default function ImageUploader({ currentImg, onUploaded, uploadFn }) {
  const [preview, setPreview] = useState(currentImg || '')
  const [uploading, setUploading] = useState(false)

  const handleFile = async (e) => {
    const file = e.target.files[0]
    e.target.value = ''   // 같은 파일을 다시 골라도 onChange가 동작하도록
    if (!file) return
    const problem = checkImageFile(file)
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
      alert(uploadErrorMessage(err))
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
        <input type="file" accept={IMAGE_ACCEPT} onChange={handleFile} style={{ display: 'none' }} disabled={uploading} />
      </label>
      {preview && !uploading && (
        <span style={{ marginLeft: '12px', fontSize: '12px', color: '#a0a0a0' }}>✓ 업로드 완료</span>
      )}
    </div>
  )
}
