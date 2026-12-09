import { useEffect, useRef, useState } from 'react'
import { Link } from 'react-router-dom'
import { parseTimetableImage, getTimetablePhotoUsage, consentTimetablePhoto } from '../../api/axios'
import { semesterLabel } from '../../utils/timetable'
import { resizeToJpeg } from '../../utils/imageResize'
import DraftPreview, { toDrafts } from './DraftPreview'
import PhotoExample from './PhotoExample'

/**
 * 시간표 사진 → AI 인식 → 미리보기 → 한 번에 저장 (U4-5, SPEC 7-2)
 * - 처음 한 번 동의: "동의하고 계속"을 누르면 바로 기록(체크박스 없음), "자세히 보기"는 /privacy. 매번 "이름·학번은 가리고" 안내 (가리기 도구는 없음)
 * - 브라우저에서 긴 변 1600px JPEG로 줄여서 올림 (서버도 한 번 더 줄이고 사진 정보를 지움). 사진은 어디에도 저장 안 됨
 * - 회원당 하루 3번(글 붙여넣기와 따로). 다 쓰면 빨간 안내 + 직접 추가
 * - 미리보기 위에 올린 사진 썸네일(브라우저 메모리에서만, 창을 닫으면 사라짐)
 * - 사진을 고르기 전에는 "이렇게 찍으면 잘 돼요" 예시(PhotoExample, 가짜 과목으로 그린 그림)
 * - 안내: 글 붙여넣기가 더 정확하다는 것, 목록형(수강신청 내역) 화면이 더 정확하다는 것. 과목을 못 찾으면 미리보기에서 글 붙여넣기·직접 추가 버튼
 */
export default function PhotoSheet({ year, term, existingCourses, onClose, onSaved, onDirect, onPaste }) {
  const [step, setStep] = useState('select')       // consent | select | loading | preview
  const [usage, setUsage] = useState(null)
  const [error, setError] = useState('')
  const [blob, setBlob] = useState(null)
  const [thumb, setThumb] = useState(null)
  const [result, setResult] = useState(null)
  const fileRef = useRef(null)

  const loadUsage = () => getTimetablePhotoUsage().then(r => {
    setUsage(r.data)
    if (!r.data.consented) setStep(s => (s === 'select' ? 'consent' : s))
  }).catch(() => {})
  useEffect(() => { loadUsage() }, [])
  useEffect(() => () => { if (thumb) URL.revokeObjectURL(thumb) }, [thumb])

  const handleConsent = async () => {
    try {
      await consentTimetablePhoto()
      setUsage(u => ({ ...u, consented: true }))
      setStep('select')
    } catch (err) {
      setError(err.response?.data?.message || '동의를 저장하지 못했어요.')
    }
  }

  const handleFile = async (e) => {
    const file = e.target.files?.[0]
    e.target.value = ''
    if (!file) return
    setError('')
    if (usage && file.size > usage.maxBytes) { setError('사진은 10MB 이하만 올릴 수 있어요.'); return }
    const resized = await resizeToJpeg(file, 1600)
    if (!resized) { setError('이 사진은 읽을 수 없어요. JPG·PNG로 올려 주세요. (아이폰은 사진 앱에서 "호환성 우선"이면 JPG로 올라가요)'); return }
    if (thumb) URL.revokeObjectURL(thumb)
    setBlob(resized)
    setThumb(URL.createObjectURL(resized))
  }

  const handleParse = async () => {
    setStep('loading')
    setError('')
    try {
      const res = await parseTimetableImage(blob)
      setUsage(u => (u ? { ...u, remainingToday: res.data.remainingToday } : u))
      setResult({ drafts: toDrafts(res.data.courses, existingCourses), notices: res.data.notices, checkDays: res.data.checkDays })
      setStep('preview')
    } catch (err) {
      setError(err.response?.data?.message || '지금은 사진을 읽을 수 없어요. 글 붙여넣기나 직접 입력을 써 주세요.')
      setStep('select')
      loadUsage()
    }
  }

  const left = usage?.remainingToday

  return (
    <div className="modal-overlay tt-sheet-overlay" onClick={step === 'loading' ? undefined : onClose}>
      <div className="modal tt-sheet" role="dialog" aria-modal="true" aria-labelledby="photo-title" onClick={e => e.stopPropagation()}>
        <h2 id="photo-title" className="modal-title" style={{ marginBottom: '6px' }}>시간표 사진</h2>
        <p style={{ fontSize: '12px', color: '#5a5a5a', marginBottom: '16px' }}>{semesterLabel(year, term)}에 더해요</p>

        {step === 'consent' && (
          <>
            <div style={{ fontSize: '14px', lineHeight: 1.7, background: '#f5f5f5', padding: '12px 14px', marginBottom: '12px' }}>
              <p style={{ fontWeight: 700, marginBottom: '6px' }}>처음 한 번만 확인해 주세요</p>
              <p>시간표 사진을 AI로 읽어서 과목만 뽑아요. 사진은 저장하지 않고 바로 지워요.</p>
              <p style={{ fontSize: '13px', marginTop: '6px' }}>
                "동의하고 계속"을 누르면 동의한 것으로 기록돼요.{' '}
                <Link to="/privacy" target="_blank" rel="noopener noreferrer" style={{ textDecoration: 'underline' }}>자세히 보기</Link>
              </p>
            </div>
            {error && <p role="alert" style={{ fontSize: '13px', color: '#c8102e', marginTop: '8px' }}>{error}</p>}
            <div style={{ display: 'flex', gap: '8px', justifyContent: 'flex-end', marginTop: '12px' }}>
              <button type="button" onClick={onClose} className="btn btn-outline-dark" style={{ fontSize: '12px' }}>취소</button>
              <button type="button" onClick={handleConsent} className="btn btn-dark" style={{ fontSize: '12px', minHeight: '44px' }}>동의하고 계속</button>
            </div>
          </>
        )}

        {(step === 'select' || step === 'loading') && (
          <>
            {usage && (left > 0 ? (
              <p role="status" style={{ fontSize: '14px', fontWeight: 600, color: '#0a0a0a', background: '#eef4ff', border: '1px solid #c7d7f5', padding: '10px 12px', marginBottom: '10px', lineHeight: 1.5 }}>
                사진 인식은 하루 {usage.dailyLimit}번까지 쓸 수 있어요 · 오늘 <strong>{left}번</strong> 남았어요
              </p>
            ) : (
              <div role="alert" style={{ fontSize: '14px', fontWeight: 600, color: '#c8102e', background: '#fff1f1', border: '1px solid #f3c2c2', padding: '10px 12px', marginBottom: '10px', lineHeight: 1.5 }}>
                <p>오늘은 다 썼어요. 내일 다시 쓸 수 있어요. (하루 {usage.dailyLimit}번)</p>
                <p style={{ fontWeight: 500, color: '#0a0a0a', marginTop: '4px' }}>글 붙여넣기나 직접 추가는 지금 바로 쓸 수 있어요.</p>
                <div style={{ display: 'flex', gap: '6px', marginTop: '8px', flexWrap: 'wrap' }}>
                  <button type="button" className="board-small-btn" style={{ minHeight: '44px' }} onClick={onPaste}>글 붙여넣기</button>
                  <button type="button" className="board-small-btn" style={{ minHeight: '44px' }} onClick={onDirect}>직접 추가</button>
                </div>
              </div>
            ))}
            <p style={{ fontSize: '14px', fontWeight: 600, color: '#8a3b0a', background: '#fff4e5', padding: '10px 12px', marginBottom: '12px', lineHeight: 1.5 }}>
              이름·학번이 보이면 가리고(잘라서) 올려 주세요.
            </p>
            <ul style={{ fontSize: '13px', color: '#3a3a3a', lineHeight: 1.6, margin: '0 0 12px', paddingLeft: '18px' }}>
              <li>포털에서 시간표 글을 복사할 수 있으면 '글 붙여넣기'가 더 정확해요.</li>
              <li>수강신청 내역처럼 과목이 줄로 나열된 화면이 있으면 그 화면을 찍는 게 더 정확해요.</li>
            </ul>
            {!thumb && <PhotoExample />}
            <input ref={fileRef} type="file" accept="image/jpeg,image/png,image/webp,image/*" onChange={handleFile} className="sr-only" id="photo-file" />
            {thumb ? (
              <div style={{ marginBottom: '12px' }}>
                <img src={thumb} alt="올릴 시간표 사진" style={{ width: '100%', maxHeight: '40dvh', objectFit: 'contain', background: '#f5f5f5' }} />
                <button type="button" className="board-small-btn" style={{ minHeight: '40px', marginTop: '6px' }} disabled={step === 'loading'} onClick={() => fileRef.current?.click()}>다른 사진 고르기</button>
              </div>
            ) : (
              <button type="button" className="btn btn-outline-dark" style={{ width: '100%', minHeight: '64px', fontSize: '14px', marginBottom: '12px' }}
                disabled={left === 0} onClick={() => fileRef.current?.click()}>사진 고르기 (카메라·앨범)</button>
            )}
            {error && (
              <div role="alert" style={{ fontSize: '13px', color: '#c8102e', marginBottom: '12px' }}>
                <p>{error}</p>
                <div style={{ display: 'flex', gap: '6px', marginTop: '6px', flexWrap: 'wrap' }}>
                  <button type="button" className="board-small-btn" style={{ minHeight: '40px' }} onClick={onPaste}>글 붙여넣기</button>
                  <button type="button" className="board-small-btn" style={{ minHeight: '40px' }} onClick={onDirect}>직접 추가</button>
                </div>
              </div>
            )}
            <div style={{ display: 'flex', gap: '8px', justifyContent: 'flex-end' }}>
              <button type="button" onClick={onClose} disabled={step === 'loading'} className="btn btn-outline-dark" style={{ fontSize: '12px' }}>취소</button>
              <button type="button" onClick={handleParse} disabled={step === 'loading' || !blob || left === 0} className="btn btn-dark" style={{ fontSize: '12px' }}>
                {step === 'loading' ? '사진 읽는 중… (최대 30초)' : 'AI로 읽기'}
              </button>
            </div>
          </>
        )}

        {step === 'preview' && result && (
          <DraftPreview year={year} term={term} initialDrafts={result.drafts} notices={result.notices} source="AI_IMAGE" thumbnail={thumb} checkDays={result.checkDays}
            onBack={() => { setStep('select'); setError('') }} backLabel="다른 사진" onSaved={onSaved} onPaste={onPaste} onDirect={onDirect} />
        )}
      </div>
    </div>
  )
}
