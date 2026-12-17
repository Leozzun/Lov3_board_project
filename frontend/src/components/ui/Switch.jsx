// 켜고 끄는 스위치 (2026-12-17, 흑백): 켜면 검정. role="switch"라 화면 읽기는 "켜짐/꺼짐"으로 읽음. 누르는 자리는 44px
export default function Switch({ checked, onChange, label, disabled }) {
  return (
    <button type="button" role="switch" aria-checked={checked} aria-label={label} disabled={disabled} className="ui-switch" onClick={() => onChange(!checked)}>
      <span aria-hidden="true" />
    </button>
  )
}
