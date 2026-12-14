import { describe, test, expect } from 'vitest'
import { renderToStaticMarkup } from 'react-dom/server'
import Icon, { ICON_NAMES } from './Icon'

// 아이콘 (docs/DESIGN_SPEC.md 5절): 시안 10개 path 그대로, 새 6개도 같은 규칙(24·stroke 2·round)
const SPEC = {
  search: '<circle cx="11" cy="11" r="7"></circle><path d="M20 20l-3.5-3.5"></path>',
  person: '<circle cx="12" cy="8" r="4"></circle><path d="M4 21c1.5-4 4.5-6 8-6s6.5 2 8 6"></path>',
  home: '<path d="M4 11l8-7 8 7v9H4z"></path>',
  timetable: '<rect x="4" y="5" width="16" height="15" rx="3"></rect><path d="M8 3v4M16 3v4M4 10h16"></path>',
  grades: '<rect x="5" y="3" width="14" height="18" rx="3"></rect><path d="M8 7h8M8 12h2M14 12h2M8 16h2M14 16h2"></path>',
  board: '<path d="M5 5h14v10H10l-5 4z"></path>',
  meeting: '<circle cx="9" cy="8" r="3"></circle><circle cx="16" cy="9" r="2.5"></circle><path d="M3 19c1-3 3.5-5 6-5s5 2 6 5M15 14c2.5 0 4.5 1.5 5.5 4"></path>',
  school: '<path d="M2 9l10-5 10 5-10 5z"></path><path d="M6 11v5c2 2 10 2 12 0v-5"></path>',
  plus: '<path d="M12 5v14M5 12h14"></path>',
  chevron: '<path d="M9 6l6 6-6 6"></path>',
}
const inner = (html) => html.replace(/^<svg[^>]*>/, '').replace(/<\/svg>$/, '')

describe('Icon', () => {
  test('시안 10개는 SPEC path 그대로', () => {
    for (const [name, path] of Object.entries(SPEC)) expect(inner(renderToStaticMarkup(<Icon name={name} />)), name).toBe(path)
  })

  test('새 6개(back·close·trash·admin·mail·check)와 옛 이름 my도 그림이 있음', () => {
    for (const name of ['back', 'close', 'trash', 'admin', 'mail', 'check', 'my']) {
      expect(ICON_NAMES).toContain(name)
      expect(inner(renderToStaticMarkup(<Icon name={name} />)).length, name).toBeGreaterThan(10)
    }
    expect(renderToStaticMarkup(<Icon name="my" />)).toBe(renderToStaticMarkup(<Icon name="person" />))
  })

  test('모든 아이콘: viewBox 24, fill none, stroke 2, 끝·모서리 둥글게, 화면 읽기에서 숨김', () => {
    for (const name of ICON_NAMES) {
      const svg = renderToStaticMarkup(<Icon name={name} />)
      expect(svg).toContain('viewBox="0 0 24 24"')
      expect(svg).toContain('fill="none"')
      expect(svg).toContain('stroke-width="2"')
      expect(svg).toContain('stroke-linecap="round"')
      expect(svg).toContain('stroke-linejoin="round"')
      expect(svg).toContain('aria-hidden="true"')
    }
  })
})
