import { useEffect, useState } from 'react'
import { parseTimetableText, getTimetableParseUsage } from '../../api/axios'
import { semesterLabel } from '../../utils/timetable'
import DraftPreview, { toDrafts } from './DraftPreview'

/**
 * 시간표 글 붙여넣기 → AI 초안 → 미리보기에서 고치기 → 한 번에 저장 (U4-4)
 * - 붙여넣은 글은 AI 정리에만 쓰고 저장하지 않음 (서버가 메일·전화번호·학번을 가리고 보냄), 회원당 하루 10번, 3000자까지
 * - 미리보기·저장은 DraftPreview (사진 인식과 공용). 실패하면 붙여넣은 글은 그대로 두고 직접 추가 안내
 */
export default function PasteSheet({ year, term, existingCourses, onClose, onSaved, onDirect }) {
  const [step, setStep] = useState('input')        // input | loading | preview
  const [text, setText] = useState('')
  const [usage, setUsage] = useState(null)
  const [error, setError] = useState('')
  const [drafts, setDrafts] = useState([])
  const [notices, setNotices] = useState([])
  const maxChars = usage?.maxChars || 3000

  useEffect(() => { getTimetableParseUsage().then(r => setUsage(r.data)).catch(() => {}) }, [])

  const handleParse = async () => {
    setStep('loading')
    setError('')
    try {
      const res = await parseTimetableText(text)
      setUsage(u => (u ? { ...u, remainingToday: res.data.remainingToday } : u))
      setNotices(res.data.notices)
      setDrafts(toDrafts(res.data.courses, existingCourses))
      setStep('preview')
    } catch (err) {
      setError(err.response?.data?.message || '지금은 정리할 수 없어요. 직접 입력해 주세요.')
      setStep('input')
      getTimetableParseUsage().then(r => setUsage(r.data)).catch(() => {})
    }
  }

  return (
    <div className="modal-overlay tt-sheet-overlay" onClick={step === 'loading' ? undefined : onClose}>
      <div className="modal tt-sheet" role="dialog" aria-modal="true" aria-labelledby="paste-title" onClick={e => e.stopPropagation()}>
        <h2 id="paste-title" className="modal-title" style={{ marginBottom: '6px' }}>글 붙여넣기</h2>
        <p style={{ fontSize: '12px', color: '#5a5a5a', marginBottom: '16px' }}>{semesterLabel(year, term)}에 더해요</p>

        {step !== 'preview' ? (
          <>
            <p style={{ fontSize: '12px', color: '#5a5a5a', lineHeight: 1.6, background: '#f5f5f5', padding: '10px 12px', marginBottom: '12px' }}>
              학교 포털의 시간표 화면을 복사해서 붙여넣어 주세요. 붙여넣은 글은 AI(해외 리전에서 처리될 수 있음)로 과목만 뽑고 저장하지 않아요.
              이름·학번은 지우고 붙여넣어 주세요. (메일·전화번호·학번 같은 긴 숫자는 보내기 전에 가려요)
            </p>
            {usage && (usage.remainingToday > 0 ? (
              <p role="status" style={{ fontSize: '14px', fontWeight: 600, color: '#0a0a0a', background: '#eef4ff', border: '1px solid #c7d7f5', padding: '10px 12px', marginBottom: '10px', lineHeight: 1.5 }}>
                AI 정리는 하루 {usage.dailyLimit}번까지 쓸 수 있어요 · 오늘 <strong>{usage.remainingToday}번</strong> 남았어요
              </p>
            ) : (
              <div role="alert" style={{ fontSize: '14px', fontWeight: 600, color: '#c8102e', background: '#fff1f1', border: '1px solid #f3c2c2', padding: '10px 12px', marginBottom: '10px', lineHeight: 1.5 }}>
                <p>오늘은 다 썼어요. 내일 다시 쓸 수 있어요. (하루 {usage.dailyLimit}번)</p>
                <p style={{ fontWeight: 500, color: '#0a0a0a', marginTop: '4px' }}>과목은 직접 추가로 지금 바로 넣을 수 있어요.</p>
                <button type="button" className="board-small-btn" style={{ minHeight: '44px', marginTop: '8px' }} onClick={onDirect}>직접 추가</button>
              </div>
            ))}
            <label className="sr-only" htmlFor="paste-text">시간표 글</label>
            <textarea id="paste-text" value={text} maxLength={maxChars} onChange={e => setText(e.target.value)} disabled={step === 'loading'}
              placeholder={'예)\n자료구조 김교수 월 09:00-10:15 수 09:00-10:15 공학관101 3학점\n운영체제 화 1-2교시'}
              style={{ width: '100%', minHeight: '180px', padding: '10px 12px', fontSize: '14px', border: '1.5px solid #e8e8e8', resize: 'vertical', fontFamily: 'inherit' }} />
            <p style={{ textAlign: 'right', fontSize: '12px', color: '#5a5a5a', margin: '4px 0 12px' }}>{text.length} / {maxChars}자</p>
            {error && (
              <div role="alert" style={{ fontSize: '13px', color: '#c8102e', marginBottom: '12px' }}>
                <p>{error}</p>
                <button type="button" className="board-small-btn" style={{ minHeight: '40px', marginTop: '6px' }} onClick={onDirect}>직접 추가</button>
              </div>
            )}
            <div style={{ display: 'flex', gap: '8px', justifyContent: 'flex-end' }}>
              <button type="button" onClick={onClose} disabled={step === 'loading'} className="btn btn-outline-dark" style={{ fontSize: '12px' }}>취소</button>
              <button type="button" onClick={handleParse} disabled={step === 'loading' || text.trim().length < 10 || usage?.remainingToday === 0}
                className="btn btn-dark" style={{ fontSize: '12px' }}>
                {step === 'loading' ? '정리하는 중… (최대 30초)' : 'AI로 정리'}
              </button>
            </div>
          </>
        ) : (
          <DraftPreview year={year} term={term} initialDrafts={drafts} notices={notices} source="AI_TEXT"
            onBack={() => { setStep('input'); setError('') }} backLabel="다시 붙여넣기" onSaved={onSaved} />
        )}
      </div>
    </div>
  )
}
