import { useState } from 'react'
import { reportTarget } from '../../api/axios'
import { REPORT_REASONS } from '../../utils/board'

// 신고 창 (U3-4): 사유 하나 고르기, 기타는 내용 필수. 같은 대상을 다시 신고하면 서버가 "이미 신고했어요"(409)
// target: { targetType: 'BOARD'|'COMMENT'|'MEMBER', targetId, title(창 제목에 쓸 짧은 이름) }
export default function ReportModal({ target, onClose, onDone }) {
  const [reason, setReason] = useState('')
  const [detail, setDetail] = useState('')
  const [error, setError] = useState('')
  const [saving, setSaving] = useState(false)

  const handleSubmit = async (e) => {
    e.preventDefault()
    if (!reason) { setError('신고 사유를 골라 주세요.'); return }
    if (reason === 'ETC' && !detail.trim()) { setError('기타 사유를 적어 주세요.'); return }
    setSaving(true)
    setError('')
    try {
      await reportTarget({ targetType: target.targetType, targetId: target.targetId, reason, detail: detail.trim() || null })
      onDone('신고했어요. 관리자가 확인할게요.')
    } catch (err) {
      setError(err.response?.data?.message || '신고하지 못했어요.')
    } finally {
      setSaving(false)
    }
  }

  return (
    <div className="modal-overlay" onClick={onClose}>
      <div className="modal" role="dialog" aria-modal="true" aria-labelledby="report-title" onClick={e => e.stopPropagation()} style={{ maxWidth: '460px' }}>
        <h2 id="report-title" className="modal-title" style={{ marginBottom: '8px' }}>{target.title} 신고</h2>
        <p style={{ fontSize: '13px', color: '#5a5a5a', marginBottom: '20px', lineHeight: 1.6 }}>
          학교 인증 회원 여러 명이 신고하면 자동으로 숨겨지고, 관리자가 확인해요. 신고한 사람은 알려지지 않아요.
        </p>
        <form onSubmit={handleSubmit} style={{ display: 'flex', flexDirection: 'column', gap: '16px' }}>
          <fieldset style={{ border: 'none', padding: 0, margin: 0, display: 'grid', gap: '4px' }}>
            <legend className="sr-only">신고 사유</legend>
            {REPORT_REASONS.map(r => (
              <label key={r.key} className="board-check" style={{ minHeight: '40px' }}>
                <input type="radio" name="reason" value={r.key} checked={reason === r.key} onChange={() => setReason(r.key)} />
                {r.label}
              </label>
            ))}
          </fieldset>
          <div className="form-group">
            <label htmlFor="report-detail">{reason === 'ETC' ? '내용 (필수)' : '내용 (선택)'}</label>
            <textarea id="report-detail" value={detail} maxLength={500} onChange={e => setDetail(e.target.value)}
              placeholder="관리자만 봐요" style={{ minHeight: '80px' }} />
          </div>
          {error && <p role="alert" style={{ fontSize: '13px', color: '#c8102e' }}>{error}</p>}
          <div className="modal-actions">
            <button type="button" onClick={onClose} className="btn btn-outline-dark" style={{ fontSize: '12px' }}>취소</button>
            <button type="submit" disabled={saving} className="btn btn-dark" style={{ fontSize: '12px' }}>{saving ? '보내는 중...' : '신고하기'}</button>
          </div>
        </form>
      </div>
    </div>
  )
}
