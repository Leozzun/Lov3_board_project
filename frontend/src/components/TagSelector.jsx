import { useEffect, useState } from 'react'
import { getTags } from '../api/axios'

export const MAX_TAGS = 5

// 취향 태그 고르기 (최대 5개). value: 고른 tagId 목록
export default function TagSelector({ value, onChange, disabled }) {
  const [tags, setTags] = useState([])
  const [error, setError] = useState('')

  useEffect(() => {
    getTags().then(r => setTags(r.data)).catch(() => setError('태그 목록을 불러오지 못했어요.'))
  }, [])

  const toggle = (tagId) => {
    if (value.includes(tagId)) onChange(value.filter(id => id !== tagId))
    else if (value.length < MAX_TAGS) onChange([...value, tagId])
  }

  if (error) return <p role="alert" style={{ fontSize: '13px', color: '#c8102e' }}>{error}</p>

  return (
    <div>
      <div style={{ display: 'flex', flexWrap: 'wrap', gap: '8px' }}>
        {tags.map(tag => {
          const selected = value.includes(tag.tagId)
          const full = !selected && value.length >= MAX_TAGS
          return (
            <button key={tag.tagId} type="button" onClick={() => toggle(tag.tagId)} disabled={disabled || full}
              aria-pressed={selected}
              style={{
                fontSize: '13px', padding: '6px 12px', cursor: disabled || full ? 'default' : 'pointer',
                border: `1px solid ${selected ? '#0a0a0a' : '#e0e0e0'}`,
                background: selected ? '#0a0a0a' : '#fff', color: selected ? '#fff' : full ? '#c0c0c0' : '#0a0a0a',
              }}>
              {tag.name}
            </button>
          )
        })}
      </div>
      <p style={{ fontSize: '12px', color: '#a0a0a0', marginTop: '8px' }}>{value.length} / {MAX_TAGS}개 선택</p>
    </div>
  )
}
