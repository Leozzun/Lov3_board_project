/**
 * 메뉴 아이콘 (UNIV3에서 직접 그린 단순한 선 아이콘, 24x24, currentColor)
 * 다른 앱·아이콘 세트를 따라 하지 않고 기본 도형(집, 달력, 말풍선, 두 사람, 사람, 방패, 화살표, 휴지통, 사람, 돋보기, 계산기, 꺾쇠, 학사모)으로만 그림
 */
const PATHS = {
  home: <><path d="M4 11 12 4l8 7" /><path d="M6 10v10h4v-6h4v6h4V10" /></>,
  timetable: <><rect x="3.5" y="5" width="17" height="15" rx="2" /><path d="M3.5 10h17M9 10v10M15 10v10M8 3v4M16 3v4" /></>,
  board: <><path d="M4 5h16v11H9l-5 4z" /><path d="M8 9h8M8 12.5h5" /></>,
  meeting: <><circle cx="8.5" cy="8.5" r="3" /><circle cx="16" cy="9.5" r="2.5" /><path d="M3 19c.6-3.2 2.8-5 5.5-5s4.9 1.8 5.5 5M14.5 14.6c2.6-.3 5 1.1 5.8 4.4" /></>,
  my: <><circle cx="12" cy="8.5" r="3.5" /><path d="M5 20c.8-3.8 3.6-6 7-6s6.2 2.2 7 6" /></>,
  admin: <><path d="M12 3.5 19 6v5.5c0 4.3-3 7.6-7 9-4-1.4-7-4.7-7-9V6z" /><path d="m9 12 2 2 4-4" /></>,
  back: <path d="M15 5l-7 7 7 7" />,
  person: <><circle cx="12" cy="7.5" r="3.5" /><path d="M5.5 20.5c.6-4.2 3.2-6.5 6.5-6.5s5.9 2.3 6.5 6.5" /></>,
  trash: <><path d="M4 7h16M9.5 7V4.5h5V7" /><path d="M6.5 7l1 13h9l1-13" /><path d="M10 11v5.5M14 11v5.5" /></>,
  search: <><circle cx="10.5" cy="10.5" r="6" /><path d="m15 15 5 5" /></>,
  grades: <><rect x="5" y="3" width="14" height="18" rx="2" /><path d="M8 7h8" /><path d="M8.5 11.5h.01M12 11.5h.01M15.5 11.5h.01M8.5 15h.01M12 15h.01M15.5 15h.01M8.5 18h.01M12 18h.01" /></>,
  chevron: <path d="m9 5 7 7-7 7" />,
  school: <><path d="M2.5 9.5 12 5l9.5 4.5L12 14z" /><path d="M6.5 11.8V16c1.5 1.3 3.4 2 5.5 2s4-.7 5.5-2v-4.2" /><path d="M21.5 9.5V15" /></>,
}

export default function Icon({ name, size = 24, strokeWidth = 1.8 }) {
  return (
    <svg width={size} height={size} viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth={strokeWidth}
      strokeLinecap="round" strokeLinejoin="round" aria-hidden="true" focusable="false">
      {PATHS[name]}
    </svg>
  )
}
