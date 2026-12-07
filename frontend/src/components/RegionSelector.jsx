import { useEffect, useState } from 'react'
import { getRegions } from '../api/axios'
import { sidoShortName, regionOptionLabel } from '../utils/regionLabel'

// 활동 지역 선택 (시/도 → 시/군/구, 최대 3개). 비수도권은 시/도 단위 한 줄 ("부산 전체")
// value: 선택한 regionId 배열, onChange: 새 배열을 넘겨줌
export default function RegionSelector({ value, onChange, max = 3 }) {
  const [regions, setRegions] = useState([])
  const [sido, setSido] = useState('')

  useEffect(() => {
    getRegions().then(res => {
      setRegions(res.data)
      if (res.data.length > 0) setSido(res.data[0].sido)
    })
  }, [])

  const sidoList = [...new Set(regions.map(r => r.sido))]
  const selected = regions.filter(r => value.includes(r.regionId))

  const toggle = (regionId) => {
    if (value.includes(regionId)) onChange(value.filter(id => id !== regionId))
    else if (value.length < max) onChange([...value, regionId])
  }

  const chip = (active) => ({
    padding: '6px 12px', fontSize: '12px', cursor: 'pointer',
    border: `1px solid ${active ? '#0a0a0a' : '#e0e0e0'}`,
    background: active ? '#0a0a0a' : '#fff',
    color: active ? '#fff' : '#5a5a5a',
  })

  return (
    <div>
      <div style={{ display: 'flex', flexWrap: 'wrap', gap: '6px', marginBottom: '12px' }}>
        {sidoList.map(s => (
          <button key={s} type="button" onClick={() => setSido(s)} title={s}
            style={{ ...chip(s === sido), fontWeight: s === sido ? 700 : 400 }}>
            {sidoShortName(regions, s)}
          </button>
        ))}
      </div>
      <div style={{ display: 'flex', flexWrap: 'wrap', gap: '6px', maxHeight: '160px', overflowY: 'auto' }}>
        {regions.filter(r => r.sido === sido).map(r => {
          const active = value.includes(r.regionId)
          const disabled = !active && value.length >= max
          return (
            <button key={r.regionId} type="button" onClick={() => toggle(r.regionId)} disabled={disabled}
              style={{ ...chip(active), opacity: disabled ? 0.4 : 1, cursor: disabled ? 'default' : 'pointer' }}>
              {regionOptionLabel(r)}
            </button>
          )
        })}
      </div>
      <p style={{ fontSize: '12px', color: '#a0a0a0', marginTop: '10px' }}>
        {selected.length > 0 ? `선택: ${selected.map(r => r.name).join(', ')}` : '활동 지역을 1~3개 골라 주세요.'} ({value.length}/{max})
      </p>
    </div>
  )
}
