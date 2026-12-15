import { useEffect, useState } from 'react'
import { adminGetTags, adminAddTag, adminUpdateTag, adminReorderTags } from '../../api/axios'
import { useConfirm } from '../ui/ConfirmDialog'

// 관리자: 취향 태그 추가·이름 변경·숨김·순서 변경 (삭제 대신 숨김 → 이미 고른 회원 데이터는 유지)
export default function TagManager({ showToast }) {
  const [confirmEl, confirm] = useConfirm()
  const [tags, setTags] = useState([])
  const [newName, setNewName] = useState('')
  const [renaming, setRenaming] = useState(null)      // { tagId, name }
  const [busy, setBusy] = useState(false)

  useEffect(() => { adminGetTags().then(r => setTags(r.data)).catch(() => showToast('목록을 불러오지 못했어요. 새로고침해 주세요')) }, [])

  const run = async (action, doneMessage) => {
    setBusy(true)
    try {
      await action()
      if (doneMessage) showToast(doneMessage)
    } catch (err) {
      showToast(err.response?.data?.message || '처리에 실패했습니다')
    } finally {
      setBusy(false)
    }
  }

  const handleAdd = (e) => {
    e.preventDefault()
    run(async () => {
      const res = await adminAddTag(newName)
      setTags(t => [...t, res.data])
      setNewName('')
    }, '태그를 추가했습니다')
  }

  const replace = (updated) => setTags(t => t.map(x => x.tagId === updated.tagId ? updated : x))

  const handleRename = (e) => {
    e.preventDefault()
    run(async () => {
      replace((await adminUpdateTag(renaming.tagId, { name: renaming.name })).data)
      setRenaming(null)
    }, '이름을 바꿨습니다')
  }

  const toggleActive = async (tag) => {
    if (tag.active && !(await confirm({ title: `'${tag.name}' 태그를 숨길까요?`, message: '목록과 프로필에서 안 보이고, 이미 고른 회원 데이터는 남아요.', confirmLabel: '숨기기' }))) return
    run(async () => replace((await adminUpdateTag(tag.tagId, { active: !tag.active })).data),
      tag.active ? '태그를 숨겼습니다' : '태그를 다시 보이게 했습니다')
  }

  const move = (from, to) => {
    const next = [...tags]
    const [moved] = next.splice(from, 1)
    next.splice(to, 0, moved)
    run(async () => setTags((await adminReorderTags(next.map(t => t.tagId))).data))
  }

  const small = { fontSize: 'var(--fs-12)', padding: '6px 10px' }

  return (
    <section>
      {confirmEl}
      <h2 style={{ fontSize: '20px', fontWeight: '800', marginBottom: '8px' }}>취향 태그</h2>
      <p style={{ fontSize: '13px', color: 'var(--c-sub2)', marginBottom: '24px' }}>
        회원은 이 목록에서 최대 5개를 골라요. 삭제 대신 숨기면 목록·프로필에서 빠지고, 다시 보이게 하면 돌아와요.
      </p>

      <form onSubmit={handleAdd} style={{ display: 'flex', gap: '8px', marginBottom: '24px', maxWidth: '420px' }}>
        <input value={newName} onChange={e => setNewName(e.target.value)} maxLength={10} placeholder="새 태그 (1~10자)" required aria-label="새 태그 이름" />
        <button type="submit" className="btn btn-dark" disabled={busy} style={{ fontSize: '12px', whiteSpace: 'nowrap' }}>추가</button>
      </form>

      <div style={{ borderTop: '1px solid rgba(0,0,0,0.08)' }}>
        {tags.map((tag, i) => (
          <div key={tag.tagId} style={{ display: 'flex', alignItems: 'center', gap: '12px', padding: '12px 0', borderBottom: '1px solid var(--c-shade)', flexWrap: 'wrap' }}>
            <span style={{ width: '28px', fontSize: '12px', color: 'var(--c-sub2)' }}>{i + 1}</span>
            {renaming?.tagId === tag.tagId ? (
              <form onSubmit={handleRename} style={{ display: 'flex', gap: '6px', flex: 1, minWidth: '200px' }}>
                <input value={renaming.name} onChange={e => setRenaming(r => ({ ...r, name: e.target.value }))} maxLength={10} required autoFocus aria-label="태그 이름" />
                <button type="submit" className="btn btn-dark" disabled={busy} style={small}>저장</button>
                <button type="button" className="btn btn-outline-dark" onClick={() => setRenaming(null)} style={small}>취소</button>
              </form>
            ) : (
              <span style={{ flex: 1, minWidth: '120px', fontSize: '14px', color: tag.active ? 'var(--c-text)' : 'var(--c-sub3)' }}>
                {tag.name}{!tag.active && ' (숨김)'}
              </span>
            )}
            <div style={{ display: 'flex', gap: '4px' }}>
              <button type="button" className="btn btn-outline-dark" style={small} disabled={busy || i === 0} onClick={() => move(i, i - 1)} aria-label={`${tag.name} 위로`}>↑</button>
              <button type="button" className="btn btn-outline-dark" style={small} disabled={busy || i === tags.length - 1} onClick={() => move(i, i + 1)} aria-label={`${tag.name} 아래로`}>↓</button>
              <button type="button" className="btn btn-outline-dark" style={small} disabled={busy} onClick={() => setRenaming({ tagId: tag.tagId, name: tag.name })}>이름 변경</button>
              <button type="button" className="btn btn-outline-dark" style={small} disabled={busy} onClick={() => toggleActive(tag)}>
                {tag.active ? '숨기기' : '다시 보이기'}
              </button>
            </div>
          </div>
        ))}
      </div>
    </section>
  )
}
