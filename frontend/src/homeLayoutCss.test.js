import { test } from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'

// 홈 모바일·PC 두 벌(U6): jsdom은 미디어쿼리를 계산하지 않으므로, 하나만 보이게 하는 CSS 규칙이 있는지 글자로 확인
const css = readFileSync(new URL('./index.css', import.meta.url), 'utf8')
// 같은 조건의 @media 블록이 여러 개면 모두 이어 붙여 돌려줌 (2026-12-16: 첫 블록만 읽던 문제)
const block = (query) => {
  const head = `@media ${query} {`
  const parts = []
  for (let start = css.indexOf(head); start >= 0; start = css.indexOf(head, start + 1)) {
    let depth = 0, end = -1
    for (let i = css.indexOf('{', start); i < css.length; i++) {
      if (css[i] === '{') depth++
      if (css[i] === '}' && --depth === 0) { end = i; break }
    }
    if (end < 0) throw new Error('닫히지 않은 블록')
    parts.push(css.slice(start, end + 1))
  }
  assert.ok(parts.length > 0, `${query} 블록이 없음`)
  return parts.join('\n')
}

test('기본(1023px 이하)은 PC용을 숨김', () => {
  const outside = css.replace(/@media[^{]*\{(?:[^{}]*\{[^{}]*\})*[^{}]*\}/g, '')
  assert.match(outside, /\.home-pc-only\s*\{\s*display:\s*none\s*!important;\s*\}/)
  assert.doesNotMatch(outside, /\.home-mobile-only\s*\{\s*display:\s*none/)
})

test('1024px 이상은 모바일용을 숨기고 PC용을 보임 + 2단', () => {
  const pc = block('(min-width: 1024px)')
  assert.match(pc, /\.home-mobile-only\s*\{\s*display:\s*none\s*!important;\s*\}/)
  assert.match(pc, /\.home-pc-only\s*\{\s*display:\s*block\s*!important;\s*\}/)
  assert.match(pc, /\.home-layout\s*\{[^}]*grid-template-columns:\s*minmax\(0, 1\.75fr\) minmax\(0, 1fr\)/)
  assert.match(pc, /\.home-section\s*\{[^}]*border-radius:\s*var\(--r-lg\)[^}]*background:\s*var\(--glass-card-bg\)[^}]*box-shadow:\s*var\(--glass-card-shadow\)/)   // 큰 카드 20 + 유리
  assert.match(pc, /\.home-stack\s*\{\s*gap:\s*20px;/)
  assert.match(pc, /\.home-meetings\s*\{[^}]*repeat\(4/)
  assert.match(pc, /\.home-preview\s*\{[^}]*repeat\(2/)
})

test('모바일 홈도 위쪽 바를 보임(숨기는 규칙 없음), 움직임 줄이기면 스켈레톤 멈춤', () => {
  assert.doesNotMatch(css, /nav-top-home/)
  assert.match(css, /@media \(prefers-reduced-motion: reduce\) \{ \.home-skeleton \{ animation: none; \} \}/)
})

test('모바일 하단 탭: 반투명 유리 고정(2026-12-15 시안, .ui-bar가 바탕을 맡음) + 위 1px 선, 높이 60 + 안전 영역', () => {
  const mobile = block('(max-width: 768px)')
  assert.doesNotMatch(mobile, /\.nav-bottom\s*\{[^}]*background:/)       // 바탕은 .ui-bar(rgba 0.28 + blur)
  assert.match(mobile, /\.nav-bottom\s*\{[^}]*border-top:\s*1px solid var\(--c-line\)/)
  assert.match(mobile, /--nav-bottom-h:\s*60px/)
})

test('홈 제목(학교 풀네임 26px)은 769px 이상에서만, 학교 앞 글자 배지 규칙 없음, 769~1023은 가운데 720, 스와이프 카드 높이 고정', () => {
  const outside = css.replace(/@media[^{]*\{(?:[^{}]*\{[^{}]*\})*[^{}]*\}/g, '')
  assert.match(outside, /\.home-header \{ display: none; \}/)
  assert.match(outside, /\.home-header h1 \{ font-size: 26px;/)
  assert.match(block('(min-width: 769px)'), /\.home-header \{ display: flex;/)
  assert.match(css, /@media \(min-width: 769px\) and \(max-width: 1023px\) \{\s*\.home-container \{ max-width: 720px; \}/)
  assert.doesNotMatch(css, /home-header-badge|nav-school-badge/)
  assert.match(css, /\.home-stack\s*\{\s*display:\s*flex;\s*flex-direction:\s*column;\s*gap:/)
  assert.match(css, /\.home-swipe > li\s*\{[^}]*height:\s*156px/)
})
