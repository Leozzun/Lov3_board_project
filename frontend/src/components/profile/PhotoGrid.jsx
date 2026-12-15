import { useRef, useState } from 'react'
import { uploadUserImage } from '../../api/axios'
import { checkImageFile, uploadErrorMessage, IMAGE_ACCEPT } from '../../utils/imageFile'
import Icon from '../Icon'
import { useConfirm } from '../ui/ConfirmDialog'

const MAX_PHOTOS = 6

/**
 * 내 사진 6칸 편집. 누를 때마다 바로 저장 (PUT /members/my/photos, 보낸 순서 = 표시 순서, 첫 번째 = 대표)
 * - photos: [{ key, url }]
 * - onSave(keys): 저장 요청. 성공하면 부모가 새 사진 목록을 내려줌
 * - 저장(업로드 포함) 중에는 모든 사진 버튼을 막음 (연속으로 눌러 순서가 꼬이지 않게)
 * - confirmChange(nextKeys): 저장 전 확인(Promise<boolean>도 됨) (예: 대표 사진이 바뀌어 본인확인 배지가 해제될 때). false면 저장 안 함
 */
export default function PhotoGrid({ photos, onSave, showToast, confirmChange }) {
  const [confirmEl, confirm] = useConfirm()
  const [busy, setBusy] = useState(false)
  const [progress, setProgress] = useState('')
  const inputRef = useRef(null)
  const keys = photos.map(p => p.key)
  const emptySlots = MAX_PHOTOS - photos.length

  const save = async (nextKeys, doneMessage) => {
    if (confirmChange && !(await confirmChange(nextKeys))) return
    setBusy(true)
    try {
      await onSave(nextKeys)
      if (doneMessage) showToast(doneMessage)
    } catch (err) {
      showToast(err.response?.data?.message || '사진을 저장하지 못했어요')
    } finally {
      setBusy(false)
    }
  }

  const move = (from, to) => {
    const next = [...keys]
    const [moved] = next.splice(from, 1)
    next.splice(to, 0, moved)
    save(next)
  }

  const remove = async (i) => {
    if (!(await confirm({ title: '이 사진을 삭제할까요?', message: '삭제하면 되돌릴 수 없어요.', confirmLabel: '삭제', danger: true }))) return
    save(keys.filter((_, idx) => idx !== i), '사진을 삭제했어요')
  }

  // 여러 장 선택 → 빈 칸 수만큼 하나씩 업로드 → 성공한 것만 마지막에 한 번 저장
  const handleFiles = async (e) => {
    const selected = Array.from(e.target.files || [])
    e.target.value = ''
    if (selected.length === 0) return
    const files = selected.slice(0, emptySlots)
    if (selected.length > emptySlots) showToast(`빈 칸이 ${emptySlots}개라 ${emptySlots}장만 올려요`)

    setBusy(true)
    const uploaded = []
    const reasons = []
    try {
      for (let i = 0; i < files.length; i++) {
        setProgress(`${i + 1}/${files.length}`)
        const problem = checkImageFile(files[i])
        if (problem) { reasons.push(problem); continue }
        try {
          const res = await uploadUserImage(files[i])
          uploaded.push(res.data.imageKey)
        } catch (err) {
          reasons.push(uploadErrorMessage(err))
        }
      }
      setProgress('')
      if (uploaded.length > 0) {
        if (confirmChange && !(await confirmChange([...keys, ...uploaded]))) return
        await onSave([...keys, ...uploaded])
      }
      if (reasons.length > 0) {
        showToast(`${files.length}장 중 ${reasons.length}장 실패: ${reasons[0]}`)
      } else {
        showToast(`사진 ${uploaded.length}장을 올렸어요`)
      }
    } catch (err) {
      showToast(err.response?.data?.message || '사진을 저장하지 못했어요')
    } finally {
      setProgress('')
      setBusy(false)
    }
  }

  const smallBtn = {
    background: 'var(--glass-dark-bg)', color: 'var(--c-white)', border: 'none', fontSize: 'var(--fs-12)', fontWeight: 'var(--fw-strong)',
    padding: '4px 7px', borderRadius: '7px', cursor: busy ? 'default' : 'pointer', opacity: busy ? 0.4 : 1,
  }

  return (
    <div>
      {confirmEl}
      <div className="photo-grid" aria-busy={busy}>
        {photos.map((photo, i) => (
          <div key={photo.key} className="photo-frame">
            <img src={photo.url} alt={`내 사진 ${i + 1}`} />
            {i === 0 && (
              <span className="ui-badge" style={{ position: 'absolute', top: '6px', left: '6px', background: 'var(--c-text)', color: 'var(--c-white)' }}>
                대표
              </span>
            )}
            <div style={{ position: 'absolute', left: 0, right: 0, bottom: 0, display: 'flex', flexWrap: 'wrap', gap: '2px', padding: '4px', justifyContent: 'center' }}>
              {i > 0 && (
                <button type="button" style={smallBtn} disabled={busy} onClick={() => move(i, 0)} aria-label={`${i + 1}번째 사진을 대표로`}>대표로</button>
              )}
              <button type="button" style={smallBtn} disabled={busy || i === 0} onClick={() => move(i, i - 1)} aria-label={`${i + 1}번째 사진을 앞으로`}>←</button>
              <button type="button" style={smallBtn} disabled={busy || i === photos.length - 1} onClick={() => move(i, i + 1)} aria-label={`${i + 1}번째 사진을 뒤로`}>→</button>
              <button type="button" style={smallBtn} disabled={busy} onClick={() => remove(i)} aria-label={`${i + 1}번째 사진 삭제`}>삭제</button>
            </div>
          </div>
        ))}
        {Array.from({ length: emptySlots }).map((_, i) => (
          <button key={`empty-${i}`} type="button" className="photo-frame" disabled={busy}
            onClick={() => inputRef.current?.click()} aria-label="사진 추가"
            style={{ border: '1px dashed rgba(0,0,0,0.18)', cursor: busy ? 'default' : 'pointer', color: 'var(--c-sub2)', padding: 0, display: 'flex', alignItems: 'center', justifyContent: 'center' }}>
            {busy && i === 0 && progress ? <span style={{ fontSize: 'var(--fs-13)' }}>올리는 중 {progress}</span> : <Icon name="plus" size={24} />}
          </button>
        ))}
      </div>
      <input ref={inputRef} type="file" accept={IMAGE_ACCEPT} multiple onChange={handleFiles} style={{ display: 'none' }} />
      <p className="ui-meta" style={{ fontSize: 'var(--fs-12)', margin: '10px 0 0' }}>
        최대 {MAX_PHOTOS}장, 첫 번째 사진이 대표 사진이에요. jpg·png·webp, 10MB 이하. 사진은 4:5로 잘려 보여요.
      </p>
    </div>
  )
}
