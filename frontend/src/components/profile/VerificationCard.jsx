import { useRef, useState } from 'react'
import { requestVerification, submitSelfie } from '../../api/axios'
import { checkImageFile, uploadErrorMessage } from '../../utils/imageFile'
import VerifiedBadge from './VerifiedBadge'

const box = { padding: '18px', minWidth: 0 }
const note = { fontSize: '12px', color: 'var(--c-sub2)', lineHeight: 1.6, marginTop: '12px' }

const time = (value) => value ? new Date(value).toLocaleTimeString('ko-KR', { hour: '2-digit', minute: '2-digit', hour12: false }) : ''
const date = (value) => value ? value.slice(0, 10) : ''

/**
 * 내 프로필 "본인확인" 카드
 * 신청 → 포즈 안내(30분) → 셀카 올리기 → 검수 중 → 승인(배지) / 거절(사유, 다시 신청)
 * - verification: GET /members/my/verification 응답, onChange(새 응답)
 */
export default function VerificationCard({ verification, hasPhoto, onChange, showToast }) {
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const inputRef = useRef(null)
  const v = verification || {}

  const run = async (action) => {
    setBusy(true)
    setError('')
    try {
      onChange((await action()).data)
      return true
    } catch (err) {
      setError(uploadErrorMessage(err))
      return false
    } finally {
      setBusy(false)
    }
  }

  const handleFile = (e) => {
    const file = e.target.files?.[0]
    e.target.value = ''
    if (!file) return
    const problem = checkImageFile(file)
    if (problem) { setError(problem); return }
    run(() => submitSelfie(file)).then(ok => ok && showToast('셀카를 올렸어요. 관리자가 확인할 때까지 기다려 주세요'))
  }

  let body
  if (v.verified) {
    body = (
      <>
        <p style={{ fontSize: '14px' }}><strong>본인확인 완료</strong><VerifiedBadge size={14} /> <span style={{ color: 'var(--c-sub2)' }}>{date(v.verifiedDate)}</span></p>
        {v.photoReviewPending && (
          <p style={{ fontSize: '13px', color: 'var(--c-sub2)', marginTop: '8px' }}>새 대표 사진을 관리자가 확인하고 있어요. 확인하는 동안에도 배지는 그대로예요.</p>
        )}
      </>
    )
  } else if (v.status === 'REQUESTED') {
    body = (
      <>
        <p style={{ fontSize: '13px', color: 'var(--c-sub2)' }}>아래 포즈로 셀카를 찍어 올려 주세요. 얼굴이 잘 보이게 찍어 주세요.</p>
        <p style={{ fontSize: '22px', fontWeight: '800', margin: '12px 0' }}>{v.pose}</p>
        <p style={{ fontSize: '12px', color: 'var(--c-sub2)' }}>{time(v.poseExpireDate)}까지 올려야 해요 (30분)</p>
        <button type="button" className="btn btn-dark" disabled={busy} onClick={() => inputRef.current?.click()} style={{ fontSize: '12px', marginTop: '12px' }}>
          {busy ? '올리는 중...' : '셀카 찍기 / 올리기'}
        </button>
        <input ref={inputRef} type="file" accept="image/jpeg,image/png,image/webp" capture="user" onChange={handleFile} style={{ display: 'none' }} />
      </>
    )
  } else if (v.status === 'SUBMITTED') {
    body = <p style={{ fontSize: '14px' }}>검수 중이에요. 결과는 이 카드에서 확인할 수 있어요.</p>
  } else {
    body = (
      <>
        {v.revokedReason && <p style={{ fontSize: '14px', marginBottom: '12px' }}>대표 사진 확인 결과 배지가 해제됐어요: <strong>{v.revokedReason}</strong></p>}
        {!v.revokedReason && v.status === 'REJECTED' && <p style={{ fontSize: '14px', marginBottom: '12px' }}>거절됐어요: <strong>{v.rejectReason}</strong></p>}
        {v.status === 'EXPIRED' && <p style={{ fontSize: '14px', marginBottom: '12px' }}>시간이 지나 신청이 만료됐어요.</p>}
        {!v.revokedReason && v.status === 'CANCELED' && <p style={{ fontSize: '14px', marginBottom: '12px' }}>대표 사진이 바뀌어 신청이 취소됐어요.</p>}
        <p style={{ fontSize: '13px', color: 'var(--c-sub2)' }}>관리자가 포즈 셀카와 프로필 사진을 비교해서 확인하면 프로필에 배지가 붙어요.</p>
        <button type="button" className="btn btn-dark" disabled={busy || !hasPhoto || v.remainingToday === 0}
          onClick={() => run(requestVerification)} style={{ fontSize: '12px', marginTop: '12px' }}>
          {v.revokedReason || v.status === 'REJECTED' || v.status === 'EXPIRED' || v.status === 'CANCELED' ? '다시 신청' : '본인확인 신청'}
        </button>
        {!hasPhoto && <p style={{ ...note, color: 'var(--c-danger)' }}>대표 사진을 먼저 올려 주세요.</p>}
        {hasPhoto && v.remainingToday === 0 && <p style={{ ...note, color: 'var(--c-danger)' }}>오늘은 더 신청할 수 없어요 (하루 3번).</p>}
      </>
    )
  }

  return (
    <section className="ui-card mp-card" style={box}>
      <h3 style={{ fontSize: '15px', fontWeight: '700' }}>본인확인</h3>
      <p style={{ fontSize: 'var(--fs-12)', color: 'var(--c-sub2)', marginTop: '2px', marginBottom: '16px' }}>배지는 모두에게 보여요</p>
      {body}
      {error && <p role="alert" style={{ fontSize: '13px', color: 'var(--c-danger)', marginTop: '12px' }}>{error}</p>}
      <p style={note}>
        셀카는 관리자 확인용으로만 쓰고, 확인이 끝나면 바로 삭제돼요 (최대 7일 보관). AI로 얼굴을 비교하지 않아요.
        승인 뒤 새 사진을 대표로 바꾸면 관리자가 같은 사람인지 확인해요 (배지는 유지, 다른 사람이면 해제).
      </p>
    </section>
  )
}
