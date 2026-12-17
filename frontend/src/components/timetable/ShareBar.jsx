import { Link } from 'react-router-dom'
import { CONSENT, shareLine } from '../../utils/timetableShare'
import Icon from '../Icon'
import Switch from '../ui/Switch'

/**
 * 시간표 위 한 줄 (U4-6): 왼쪽 "우리 과 시간표 N개", 오른쪽 공유 스위치. 아래에 목록에 나오는지(안 나오면 왜인지) 한 줄
 * - 스위치 하나로 이번 학기와 앞으로의 학기 전부
 * - 꺼져 있으면 켰을 때 무엇이 보이는지도 같이 적음 (동의 창은 처음 한 번만 뜨므로)
 * - count: 목록 개수(못 불러왔으면 null), onOpen 없으면(빈 학기) 왼쪽은 이름만
 */
export default function ShareBar({ share, item, count, onOpen, onToggle, busy }) {
  return (
    <div className="ui-card sm ts-bar">
      <div className="ts-bar-row">
        {onOpen ? (
          <button type="button" className="ts-open" onClick={onOpen}>우리 과 시간표{count > 0 && ` ${count}개`}<Icon name="chevron" size={16} /></button>
        ) : <span className="ts-open">내 시간표 공유</span>}
        <span className="ts-switch">{onOpen && <span aria-hidden="true">공유</span>}
          <Switch checked={share.shared === true} onChange={onToggle} label="내 시간표 공유" disabled={busy} /></span>
      </div>
      <p className="ui-meta">
        {shareLine(share.shared, item)}
        {share.shared && item?.reason === 'NO_DEPARTMENT' && <> <Link to="/mypage">학과 입력</Link></>}
      </p>
      {share.shared === false && <p className="ui-meta">켜면 같은 학교·학과 사람들이 가져갈 수 있어요. {CONSENT.message}</p>}
    </div>
  )
}
