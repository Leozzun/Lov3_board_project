import { Link } from 'react-router-dom'
import Switch from '../ui/Switch'

/**
 * 과목 목록 안내 띠 (U4-6, SPEC 7-6): 시간표 화면, 안내를 기록하기 전까지 매번
 * - [확인]·닫기(×)를 누르면 본 시각을 기록하고 그때부터 내 과목을 셈. [쓰지 않기]는 기록 + 쓰지 않음
 * - 아무것도 안 누르고 나가면 기록하지 않고 다음에 다시 보여 줌 (그동안은 안 셈)
 */
export function CatalogNotice({ onConfirm, onExclude, busy }) {
  return (
    <section className="ui-card ts-notice" aria-labelledby="catalog-notice-title">
      <div className="ts-notice-head">
        <h2 id="catalog-notice-title">넣은 과목이 우리 학교 과목 목록에 쓰여요</h2>
        <button type="button" className="ts-notice-close" aria-label="안내 닫기" onClick={onConfirm} disabled={busy}>×</button>
      </div>
      <p>같은 과목을 넣은 사람이 더 있을 때만, 회원 정보 없이 과목 이름·시간 같은 과목 정보만 나와요. 성적은 쓰지 않아요. 프로필의 학교 인증 칸에서 언제든 바꿀 수 있어요. <Link to="/privacy">개인정보처리방침</Link></p>
      <div className="ts-actions">
        <button type="button" className="ui-btn soft" onClick={onExclude} disabled={busy}>쓰지 않기</button>
        <button type="button" className="ui-btn primary" onClick={onConfirm} disabled={busy}>확인</button>
      </div>
    </section>
  )
}

// 프로필 학교 인증 칸의 설정. 켜면 = 쓰지 않음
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
