// 세그먼트 (2026-12-15 시안): 우리 학교/전체, 과팅/학팅. 유리 바탕 위 선택된 칸만 카드 유리
// items: [{ key, label, disabled }]
export default function Segmented({ label, items, value, onChange }) {
  return (
    <div className="ui-seg" role="tablist" aria-label={label}>
      {items.map(it => (
        <button key={it.key} type="button" role="tab" aria-selected={it.key === value} disabled={it.disabled}
          onClick={() => it.key !== value && onChange(it.key)}>
          {it.label}
        </button>
      ))}
    </div>
  )
}
