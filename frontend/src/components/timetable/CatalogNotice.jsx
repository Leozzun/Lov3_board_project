import { useEffect } from 'react'
import { Link } from 'react-router-dom'
import Switch from '../ui/Switch'

/**
 * 과목 목록 안내 띠 (U4-6, SPEC 7-6): 시간표 화면에 한 번. 화면에 나온 때 onShown으로 본 시각을 기록(그때부터 내 과목을 셈)
 * 기록에 실패하면 다음에 다시 보여 줌
 */
export function CatalogNotice({ onShown, onConfirm, onExclude, busy }) {
  useEffect(() => { onShown() }, [])
  return (
    <section className="ui-card ts-notice" aria-labelledby="catalog-notice-title">
      <h2 id="catalog-notice-title">넣은 과목이 우리 학교 과목 목록에 쓰여요</h2>
      <p>같은 과목을 넣은 사람이 더 있을 때만, 회원 정보 없이 과목 이름·시간 같은 과목 정보만 나와요. 성적은 쓰지 않아요. 이 화면 맨 아래에서 언제든 바꿀 수 있어요. <Link to="/privacy">개인정보처리방침</Link></p>
      <div className="ts-actions">
        <button type="button" className="ui-btn soft" onClick={onExclude} disabled={busy}>쓰지 않기</button>
        <button type="button" className="ui-btn primary" onClick={onConfirm} disabled={busy}>확인</button>
      </div>
    </section>
  )
}

// 시간표 화면 맨 아래 설정. 켜면 = 쓰지 않음
export function CatalogSwitch({ excluded, onChange, busy }) {
  return (
    <div className="ts-setting">
      <div>
        <strong>내 과목을 과목 목록에 쓰지 않기</strong>
        <p className="ui-meta">켜면 바로 빠져요. 다른 회원이 이미 넣은 과목은 그대로 남아요.</p>
      </div>
      <Switch checked={excluded} onChange={onChange} disabled={busy} label="내 과목을 과목 목록에 쓰지 않기" />
    </div>
  )
}
