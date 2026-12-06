// 내 정보 카드 틀: 제목 + (편집 가능하면) 톱니 버튼. 편집 중이면 edit, 아니면 view를 보여줌
export default function ProfileSection({ title, note, editing, onEdit, view, edit }) {
  return (
    <section style={{ border: '1px solid #e8e8e8', padding: '24px', minWidth: 0 }}>
      <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', marginBottom: '16px' }}>
        <div>
          <h3 style={{ fontSize: '15px', fontWeight: '700' }}>{title}</h3>
          {note && <p style={{ fontSize: '11px', color: '#a0a0a0', marginTop: '2px' }}>{note}</p>}
        </div>
        {onEdit && !editing && (
          <button type="button" onClick={onEdit} aria-label={`${title} 수정`} title="수정"
            style={{ background: 'none', border: 'none', fontSize: '18px', cursor: 'pointer', color: '#5a5a5a', padding: '4px' }}>
            ⚙
          </button>
        )}
      </div>
      {editing ? edit : view}
    </section>
  )
}

// 카드 안의 "항목: 값" 한 줄
export function Field({ label, value }) {
  return (
    <div style={{ display: 'grid', gridTemplateColumns: '90px 1fr', padding: '10px 0', borderBottom: '1px solid #f0f0f0', gap: '12px' }}>
      <span style={{ fontSize: '12px', fontWeight: '700', color: '#a0a0a0' }}>{label}</span>
      <span style={{ fontSize: '14px', color: value ? '#0a0a0a' : '#c0c0c0', wordBreak: 'break-all', whiteSpace: 'pre-wrap' }}>{value || '—'}</span>
    </div>
  )
}

// 편집 영역 아래 저장·취소 + 오류
export function EditActions({ saving, error, onCancel }) {
  return (
    <>
      {error && <p role="alert" style={{ fontSize: '13px', color: '#c8102e', marginTop: '12px' }}>{error}</p>}
      <div style={{ display: 'flex', gap: '8px', marginTop: '16px' }}>
        <button type="submit" className="btn btn-dark" disabled={saving} style={{ fontSize: '12px', padding: '8px 16px' }}>
          {saving ? '저장 중...' : '저장'}
        </button>
        <button type="button" onClick={onCancel} className="btn btn-outline-dark" disabled={saving} style={{ fontSize: '12px', padding: '8px 16px' }}>
          취소
        </button>
      </div>
    </>
  )
}
