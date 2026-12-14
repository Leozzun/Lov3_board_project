import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { getMyMeetings } from '../../api/axios'
import { pendingLeaderLink, remainText } from '../../utils/meeting'
import Icon from '../Icon'

// 대표 링크 띠 (U5-3, 2026-12-15 B안: 검은 유리 카드 + 왼쪽 빨간 선): 대표인데 아직 오픈채팅 링크를 안 올렸으면 미팅 탭·홈 위쪽에 계속. mine을 주면 그걸 쓰고, 없으면 직접 받음
export default function LeaderLinkBanner({ mine }) {
  const [own, setOwn] = useState(null)
  const [now, setNow] = useState(Date.now())
  useEffect(() => {
    if (mine) return
    getMyMeetings().then(r => setOwn(r.data)).catch(() => setOwn([]))
  }, [mine])
  useEffect(() => { const t = setInterval(() => setNow(Date.now()), 60000); return () => clearInterval(t) }, [])
  const a = pendingLeaderLink(mine || own)
  if (!a) return null
  const remain = remainText(a.linkDeadline, now)
  return (
    <Link to={`/meetings/matches/${a.matchId}#open-chat`} role="alert"
      className="ui-card-dark leader-banner">
      <span style={{ flex: 1 }}>오픈채팅 링크를 올려 주세요{remain ? ` · 마감까지 ${remain}` : ''}</span>
      <Icon name="chevron" size={18} />
    </Link>
  )
}
