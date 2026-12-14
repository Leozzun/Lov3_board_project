/**
 * 아이콘 (2026-12-15 디자인 교체, docs/DESIGN_SPEC.md 5절): 선 아이콘, viewBox 24, fill none, stroke 2, 끝·모서리 둥글게, currentColor
 * - 시안 10개는 SPEC path 그대로: search·person·home·timetable·grades·board·meeting·school(학팅)·plus·chevron
 * - 시안에 없는 6개는 같은 규칙으로 새로 그림: back·close·trash·admin·mail·check
 * - 옛 이름 my는 person으로 이어 줌
 */
export const SPEC_PATHS = {
  search: <><circle cx="11" cy="11" r="7" /><path d="M20 20l-3.5-3.5" /></>,
  person: <><circle cx="12" cy="8" r="4" /><path d="M4 21c1.5-4 4.5-6 8-6s6.5 2 8 6" /></>,
  home: <path d="M4 11l8-7 8 7v9H4z" />,
  timetable: <><rect x="4" y="5" width="16" height="15" rx="3" /><path d="M8 3v4M16 3v4M4 10h16" /></>,
  grades: <><rect x="5" y="3" width="14" height="18" rx="3" /><path d="M8 7h8M8 12h2M14 12h2M8 16h2M14 16h2" /></>,
  board: <path d="M5 5h14v10H10l-5 4z" />,
  meeting: <><circle cx="9" cy="8" r="3" /><circle cx="16" cy="9" r="2.5" /><path d="M3 19c1-3 3.5-5 6-5s5 2 6 5M15 14c2.5 0 4.5 1.5 5.5 4" /></>,
  school: <><path d="M2 9l10-5 10 5-10 5z" /><path d="M6 11v5c2 2 10 2 12 0v-5" /></>,
  plus: <path d="M12 5v14M5 12h14" />,
  chevron: <path d="M9 6l6 6-6 6" />,
}

const EXTRA_PATHS = {
  back: <path d="M15 6l-6 6 6 6" />,
  close: <path d="M6 6l12 12M18 6L6 18" />,
  trash: <><path d="M4 7h16M10 7V4h4v3" /><path d="M6 7l1 13h10l1-13" /></>,
  admin: <path d="M12 3l8 3v6c0 4.5-3.4 8-8 9-4.6-1-8-4.5-8-9V6z" />,
  mail: <><rect x="3" y="5" width="18" height="14" rx="3" /><path d="M4 7l8 6 8-6" /></>,
  check: <path d="M5 12.5l4.5 4.5L19 7.5" />,
}

const PATHS = { ...SPEC_PATHS, ...EXTRA_PATHS, my: SPEC_PATHS.person }
export const ICON_NAMES = Object.keys(PATHS)

export default function Icon({ name, size = 24, strokeWidth = 2 }) {
  return (
    <svg width={size} height={size} viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth={strokeWidth}
      strokeLinecap="round" strokeLinejoin="round" aria-hidden="true" focusable="false">
      {PATHS[name]}
    </svg>
  )
}
