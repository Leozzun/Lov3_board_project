// 내 정보 카드 틀: 제목 + (편집 가능하면) 톱니 버튼. 편집 중이면 edit, 아니면 view를 보여줌
export default function ProfileSection({ title, note, editing, onEdit, view, edit, className }) {
  return (
    <section className={className ? `ui-card mp-card ${className}` : 'ui-card mp-card'} style={{ minWidth: 0 }}>
      <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', marginBottom: '12px', gap: '8px' }}>
        <div style={{ minWidth: 0 }}>
          <h3 className="mp-h3" style={{ margin: 0 }}>{title}</h3>
          {note && <p className="ui-meta" style={{ fontSize: 'var(--fs-12)', margin: '2px 0 0', wordBreak: 'keep-all' }}>{note}</p>}
        </div>
        {onEdit && !editing && (
          <button type="button" onClick={onEdit} aria-label={`${title} 수정`} title="수정"
            className="ui-btn soft sm" style={{ flexShrink: 0, whiteSpace: 'nowrap' }}>
            수정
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
    <div style={{ display: 'grid', gridTemplateColumns: '90px 1fr', padding: '10px 0', borderBottom: '1px solid rgba(0,0,0,0.06)', gap: '12px' }}>
      <span style={{ fontSize: 'var(--fs-13)', fontWeight: 'var(--fw-strong)', color: 'var(--c-sub2)' }}>{label}</span>
      <span style={{ fontSize: 'var(--fs-15)', color: value ? 'var(--c-text)' : 'var(--c-sub3)', wordBreak: 'break-all', whiteSpace: 'pre-wrap' }}>{value || '—'}</span>
    </div>
  )
}

// 편집 영역 아래 저장·취소 + 오류
export function EditActions({ saving, error, onCancel }) {
  return (
    <>
      {error && <p role="alert" className="ui-error" style={{ marginTop: '12px' }}>{error}</p>}
      <div style={{ display: 'flex', gap: '8px', marginTop: '16px' }}>
        <button type="submit" className="ui-btn primary sm" disabled={saving}>
          {saving ? '저장 중...' : '저장'}
        </button>
        <button type="button" onClick={onCancel} className="ui-btn soft sm" disabled={saving}>
          취소
        </button>
      </div>
    </>
  )
}
