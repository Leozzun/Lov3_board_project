import { useEffect, useState } from 'react'
import { getBlocks, unblockMember } from '../../api/axios'

// 차단한 사람 (U5-2): 차단하면 미팅에서 같은 매칭에 묶이지 않음. 차단은 매칭 결과 화면에서
export default function BlockList({ showToast }) {
  const [blocks, setBlocks] = useState(null)
  const load = () => getBlocks().then(r => setBlocks(r.data)).catch(() => setBlocks([]))
  useEffect(() => { load() }, [])
  const unblock = async (b) => {
    try {
      await unblockMember(b.memberNo)
      showToast('차단을 풀었어요')
      load()
    } catch (err) {
      showToast(err.response?.data?.message || '차단을 풀지 못했어요')
    }
  }
  return (
    <section style={{ marginTop: '48px' }} aria-labelledby="block-title">
      <h3 id="block-title" style={{ fontSize: '15px', fontWeight: '700', marginBottom: '8px' }}>차단한 사람</h3>
      <p style={{ fontSize: '12px', color: '#a0a0a0', marginBottom: '12px' }}>차단한 사람과는 미팅에서 같은 매칭에 묶이지 않아요. 상대에게 알리지 않아요.</p>
      {blocks === null ? <div className="loading">불러오는 중</div> : blocks.length === 0 ? (
        <p style={{ fontSize: '13px', color: '#5a5a5a' }}>차단한 사람이 없어요.</p>
      ) : (
        <ul style={{ listStyle: 'none', padding: 0, margin: 0, maxWidth: '420px' }}>
          {blocks.map(b => (
            <li key={b.memberNo} style={{ display: 'flex', alignItems: 'center', padding: '8px 0', borderBottom: '1px solid #eee', fontSize: '13px' }}>
              <span style={{ flex: 1 }}>{b.name}</span>
              <button type="button" className="board-small-btn" style={{ minHeight: '36px' }} onClick={() => unblock(b)}>차단 풀기</button>
            </li>
          ))}
        </ul>
      )}
    </section>
  )
}
