import { formatMeetingTime, warningLabel } from '../../utils/meeting'

/**
 * 내 미팅 경고·신청 제한 (U5-4, SPEC 9-10). 미팅 탭 위쪽
 * - 제한 중: "○월 ○일까지 신청할 수 없어요" + 경고 내역(이유·날짜)
 * - 제한은 아니지만 경고가 있으면: 최근 90일 경고 N회 / 3회면 30일 제한 + 내역
 * - 2026-12-15 B안: 유리 카드 + 왼쪽 빨간 선(ui-warn), 글자는 검정 (제한·경고 모두)
 */
export default function RestrictionNotice({ restriction }) {
  if (!restriction || (!restriction.restrictedUntil && restriction.total === 0)) return null
  const restricted = !!restriction.restrictedUntil
  return (
    <section role={restricted ? 'alert' : 'status'} aria-label="미팅 경고"
      className="ui-warn">
      <p style={{ fontSize: 'var(--fs-14)', fontWeight: 'var(--fw-title)', color: 'var(--c-text)', margin: '0 0 6px' }}>
        {restricted
          ? `${formatMeetingTime(restriction.restrictedUntil)}까지 미팅을 신청할 수 없어요`
          : `최근 90일 경고 ${restriction.total}회 · ${restriction.limit}회가 되면 30일 동안 신청할 수 없어요`}
      </p>
      {restricted && <p className="ui-meta" style={{ margin: '0 0 6px' }}>최근 90일 경고가 {restriction.limit}회 이상 쌓인 때부터 30일이에요.</p>}
      <ul style={{ listStyle: 'none', padding: 0, margin: 0, fontSize: 'var(--fs-13)', color: 'var(--c-sub1)', lineHeight: 1.8 }}>
        {restriction.warnings.map((w, i) => (
          <li key={i}>{formatMeetingTime(w.regDate)} · {warningLabel(w.reason)} · 경고 {w.count}회</li>
        ))}
      </ul>
    </section>
  )
}
