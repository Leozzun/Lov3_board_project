import { useEffect, useState } from 'react'
import { adminGetVerifications, adminApproveVerification, adminRejectVerification } from '../../api/axios'
import { genderLabel } from '../profile/ProfileCard'
import { useConfirm } from '../ui/ConfirmDialog'

const REJECT_REASONS = [
  { code: 'POSE_MISMATCH', label: '포즈가 달라요' },
  { code: 'FACE_NOT_VISIBLE', label: '얼굴이 잘 보이지 않아요' },
  { code: 'NOT_SAME_PERSON', label: '프로필 사진과 같은 사람인지 확인하기 어려워요' },
  { code: 'POOR_QUALITY', label: '사진이 흐리거나 어두워요' },
  { code: 'OTHER', label: '기타' },
]

// 관리자: 본인확인 검수 (셀카 URL은 10분 유효 → 오래 열어 뒀으면 새로고침)
export default function VerificationReview({ showToast, onCount }) {
  const [confirmEl, confirm] = useConfirm()
  const [items, setItems] = useState([])
  const [reasons, setReasons] = useState({})    // verificationId → 거절 사유 코드
  const [busy, setBusy] = useState(false)

  // onCount: 대기 건수를 관리자 탭 배지에 알려줌
  const load = () => adminGetVerifications().then(r => { setItems(r.data); onCount?.(r.data.length) }).catch(() => showToast('목록을 불러오지 못했어요. 새로고침해 주세요'))
  useEffect(() => { load() }, [])

  const run = async (action, message) => {
    setBusy(true)
    try {
      await action()
      showToast(message)
      await load()
    } catch (err) {
      showToast(err.response?.data?.message || '처리에 실패했습니다')
    } finally {
      setBusy(false)
    }
  }

  const approve = async (item) => {
    if (!(await confirm({ title: `${item.name}님을 본인확인 승인할까요?`, message: '셀카는 바로 삭제돼요.', confirmLabel: '승인' }))) return
    run(() => adminApproveVerification(item.verificationId), '승인했습니다')
  }

  const reject = (item) => {
    const reason = reasons[item.verificationId]
    if (!reason) { showToast('거절 사유를 골라 주세요'); return }
    run(() => adminRejectVerification(item.verificationId, reason), '거절했습니다')
  }

  const img = { width: '100%', aspectRatio: '4 / 5', objectFit: 'cover', display: 'block', background: 'var(--c-shade)', borderRadius: '12px' }

  return (
    <section>
      {confirmEl}
      <div style={{ display: 'flex', alignItems: 'baseline', gap: '12px', marginBottom: '8px' }}>
        <h2 style={{ fontSize: '20px', fontWeight: '800' }}>본인확인 검수</h2>
        <button type="button" onClick={load} className="btn btn-outline-dark" style={{ fontSize: 'var(--fs-12)', padding: '6px 10px' }}>새로고침</button>
      </div>
      <p style={{ fontSize: '13px', color: 'var(--c-sub2)', marginBottom: '24px' }}>
        포즈와 같은지, 프로필 사진과 같은 사람인지 눈으로 비교해요. 셀카 주소는 10분 동안만 열려요. 처리하면 셀카는 바로 삭제돼요.
      </p>
      {items.length === 0 && <p style={{ fontSize: '14px', color: 'var(--c-sub2)' }}>검수할 신청이 없어요.</p>}
      {items.map(item => (
        <div key={item.verificationId} className="ui-card sm" style={{ padding: '20px', marginBottom: '16px' }}>
          <p style={{ fontSize: '15px', fontWeight: '700' }}>
            {item.name} <span style={{ fontWeight: 400, color: 'var(--c-sub2)', fontSize: '13px' }}>
              {[genderLabel(item.gender), item.age != null ? `${item.age}세` : null].filter(Boolean).join(' · ')} · {item.submitDate?.slice(0, 16).replace('T', ' ')}
            </span>
          </p>
          <p style={{ fontSize: '14px', margin: '8px 0 16px' }}>요청한 포즈: <strong>{item.pose}</strong></p>
          <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(140px, 1fr))', gap: '8px' }}>
            <figure style={{ margin: 0 }}>
              <img src={item.selfieUrl} alt="셀카" style={{ ...img, outline: '3px solid var(--c-text)' }} />
              <figcaption style={{ fontWeight: 'var(--fw-strong)', fontSize: 'var(--fs-12)', color: 'var(--c-text)', marginTop: '4px' }}>셀카</figcaption>
            </figure>
            {item.photoUrls.map((url, i) => (
              <figure key={i} style={{ margin: 0 }}>
                <img src={url} alt={`프로필 사진 ${i + 1}`} style={img} />
                <figcaption style={{ fontSize: 'var(--fs-12)', color: 'var(--c-sub2)', marginTop: '4px' }}>{i === 0 ? '대표 사진' : `사진 ${i + 1}`}</figcaption>
              </figure>
            ))}
          </div>
          <div style={{ display: 'flex', gap: '8px', flexWrap: 'wrap', marginTop: '16px', alignItems: 'center' }}>
            <button type="button" className="btn btn-dark" disabled={busy} onClick={() => approve(item)} style={{ fontSize: '12px' }}>승인</button>
            <select value={reasons[item.verificationId] || ''} aria-label="거절 사유"
              onChange={e => setReasons(r => ({ ...r, [item.verificationId]: e.target.value }))} style={{ fontSize: '13px', padding: '8px' }}>
              <option value="">거절 사유 선택</option>
              {REJECT_REASONS.map(r => <option key={r.code} value={r.code}>{r.label}</option>)}
            </select>
            <button type="button" className="ui-btn danger-soft sm" disabled={busy} onClick={() => reject(item)}
              style={{ fontSize: '12px', height: '32px' }}>거절</button>
          </div>
        </div>
      ))}
    </section>
  )
}
