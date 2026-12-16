import { useState } from 'react'
import { checkImageFile, uploadErrorMessage, IMAGE_ACCEPT } from '../utils/imageFile'

// currentImg: 처음 미리보기에 쓸 이미지 URL (서명 URL)
// onUploaded: 업로드 성공 시 S3 키(imageKey)를 넘겨줌 → 폼에 저장해서 등록/수정 요청에 그대로 보냄
export default function ImageUploader({ currentImg, onUploaded, uploadFn, inputId }) {
  const [error, setError] = useState('')
  const [preview, setPreview] = useState(currentImg || '')
  const [uploading, setUploading] = useState(false)

  const handleFile = async (e) => {
    const file = e.target.files[0]
    e.target.value = ''   // 같은 파일을 다시 골라도 onChange가 동작하도록
    if (!file) return
    const problem = checkImageFile(file)
    setError('')
    if (problem) {
      setError(problem)
      return
    }
    setPreview(URL.createObjectURL(file))
    setUploading(true)
    try {
      const res = await uploadFn(file)
      onUploaded(res.data.imageKey)
    } catch (err) {
      setError(uploadErrorMessage(err))   // 2026-12-16 alert 대신 아래 글자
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
          borderRadius: 'var(--r-md)', boxShadow: 'inset 0 0 0 1px rgba(0,0,0,0.06)',
        }} />
      )}
      <label className="ui-btn soft sm" style={{ cursor: uploading ? 'default' : 'pointer', opacity: uploading ? 0.45 : 1 }}>
        {uploading ? '업로드 중...' : preview ? '사진 변경' : '사진 선택'}
        <input id={inputId} type="file" accept={IMAGE_ACCEPT} onChange={handleFile} style={{ display: 'none' }} disabled={uploading} />
      </label>
      {preview && !uploading && !error && (
        <span className="ui-meta" style={{ marginLeft: '12px' }}>업로드 완료</span>
      )}
      {error && <p role="alert" className="ui-error" style={{ margin: '8px 0 0' }}>{error}</p>}
    </div>
  )
}
