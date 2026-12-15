import { useEffect, useState } from 'react'
import { adminGetPhotoReviews, adminApprovePhotoReview, adminRejectPhotoReview } from '../../api/axios'
import { useConfirm } from '../ui/ConfirmDialog'

const REJECT_REASONS = [
  { code: 'NOT_SAME_PERSON', label: '승인 때 사진과 같은 사람으로 보기 어려워요' },
  { code: 'FACE_NOT_VISIBLE', label: '새 대표 사진에서 얼굴이 잘 보이지 않아요' },
  { code: 'NO_REFERENCE', label: '비교할 수 있는 승인 때 사진이 없어요' },
  { code: 'OTHER', label: '기타' },
]

// 관리자: 본인확인 회원의 대표 사진 변경 확인 (같은 사람 → 유지, 다른 사람 → 배지 해제). 확인 중에도 배지는 유지
export default function PhotoChangeReview({ showToast, onCount }) {
  const [confirmEl, confirm] = useConfirm()
  const [items, setItems] = useState([])
  const [reasons, setReasons] = useState({})
  const [busy, setBusy] = useState(false)

  // onCount: 대기 건수를 관리자 탭 배지에 알려줌
  const load = () => adminGetPhotoReviews().then(r => { setItems(r.data); onCount?.(r.data.length) }).catch(() => showToast('목록을 불러오지 못했어요. 새로고침해 주세요'))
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

  const reject = async (item) => {
    const reason = reasons[item.reviewId]
    if (!reason) { showToast('거절 사유를 골라 주세요'); return }
    if (!(await confirm({ title: `${item.name}님의 본인확인 배지를 해제할까요?`, confirmLabel: '배지 해제', danger: true }))) return
    run(() => adminRejectPhotoReview(item.reviewId, reason), '배지를 해제했습니다')
  }

  const img = { width: '100%', aspectRatio: '4 / 5', objectFit: 'cover', display: 'block', background: 'var(--c-shade)', borderRadius: '12px' }

  return (
    <section>
      {confirmEl}
      <div style={{ display: 'flex', alignItems: 'baseline', gap: '12px', marginBottom: '8px' }}>
        <h2 style={{ fontSize: '20px', fontWeight: '800' }}>사진 변경 확인</h2>
        <button type="button" onClick={load} className="btn btn-outline-dark" style={{ fontSize: 'var(--fs-12)', padding: '6px 10px' }}>새로고침</button>
      </div>
      <p style={{ fontSize: '13px', color: 'var(--c-sub2)', marginBottom: '24px' }}>
        본인확인 회원이 새 사진을 대표로 바꿨어요. 승인 때 사진과 같은 사람이면 유지, 다른 사람이면 배지를 해제해요.
      </p>
      {items.length === 0 && <p style={{ fontSize: '14px', color: 'var(--c-sub2)' }}>확인할 사진 변경이 없어요.</p>}
      {items.map(item => (
        <div key={item.reviewId} className="ui-card sm" style={{ padding: '20px', marginBottom: '16px' }}>
          <p style={{ fontSize: '15px', fontWeight: '700' }}>
            {item.name} <span style={{ fontWeight: 400, color: 'var(--c-sub2)', fontSize: '13px' }}>
              배지 {item.verifiedDate?.slice(0, 10)} · 변경 {item.requestDate?.slice(0, 16).replace('T', ' ')}
            </span>
          </p>
          <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(140px, 1fr))', gap: '8px', marginTop: '16px' }}>
            <figure style={{ margin: 0 }}>
              <img src={item.newPhotoUrl} alt="새 대표 사진" style={{ ...img, outline: '3px solid var(--c-text)' }} />
              <figcaption style={{ fontWeight: 'var(--fw-strong)', fontSize: 'var(--fs-12)', color: 'var(--c-text)', marginTop: '4px' }}>새 대표 사진</figcaption>
            </figure>
            {item.verifiedPhotoUrls.map((url, i) => (
              <figure key={i} style={{ margin: 0 }}>
                <img src={url} alt={`승인 때 사진 ${i + 1}`} style={img} />
                <figcaption style={{ fontSize: 'var(--fs-12)', color: 'var(--c-sub2)', marginTop: '4px' }}>승인 때 사진 {i + 1}</figcaption>
              </figure>
            ))}
          </div>
          {item.verifiedPhotoUrls.length === 0 && (
            <p style={{ fontWeight: 'var(--fw-strong)', fontSize: '13px', color: 'var(--c-text)', marginTop: '8px' }}>비교할 승인 때 사진이 없어요 (회원이 모두 삭제함).</p>
          )}
          <div style={{ display: 'flex', gap: '8px', flexWrap: 'wrap', marginTop: '16px', alignItems: 'center' }}>
            <button type="button" className="btn btn-dark" disabled={busy}
              onClick={() => run(() => adminApprovePhotoReview(item.reviewId), '같은 사람으로 확인했습니다')} style={{ fontSize: '12px' }}>
              같은 사람 (유지)
            </button>
            <select value={reasons[item.reviewId] || ''} aria-label="배지 해제 사유"
              onChange={e => setReasons(r => ({ ...r, [item.reviewId]: e.target.value }))} style={{ fontSize: '13px', padding: '8px' }}>
              <option value="">해제 사유 선택</option>
              {REJECT_REASONS.map(r => <option key={r.code} value={r.code}>{r.label}</option>)}
            </select>
            <button type="button" className="ui-btn danger-soft sm" disabled={busy} onClick={() => reject(item)}
              style={{ fontSize: '12px', height: '32px' }}>배지 해제</button>
          </div>
        </div>
      ))}
    </section>
  )
}
