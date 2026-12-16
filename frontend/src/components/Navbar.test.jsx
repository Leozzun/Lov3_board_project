import { describe, test, expect, vi, afterEach } from 'vitest'
import { render, screen, cleanup, within } from '@testing-library/react'
import { MemoryRouter, Routes, Route } from 'react-router-dom'

// U6 위쪽 바(769px 이상) 한 줄: 학교 배지 + UNIV3 / 메뉴 / 검색칸 / 프로필 원형 아이콘, 로그아웃 버튼 없음
const auth = { member: null, isAdmin: false }
vi.mock('../contexts/AuthContext', () => ({ useAuth: () => auth }))
vi.mock('../api/axios', () => ({ adminGetSchools: vi.fn(() => Promise.resolve({ data: [{ schoolId: 3, schoolName: '한빛대학교', active: true }] })) }))

import Navbar from './Navbar'

const USER = { memberNo: 1, name: '준민', role: 'ROLE_USER', schoolVerified: true, schoolName: '신구대학교' }
const at = (path, state) => render(
  <MemoryRouter initialEntries={[{ pathname: path.split('?')[0], search: path.includes('?') ? `?${path.split('?')[1]}` : '', state }]}>
    <Navbar />
  </MemoryRouter>)
const top = () => screen.getByRole('navigation', { name: '상단 메뉴' })

describe('U6 위쪽 바', () => {
  afterEach(() => { cleanup(); auth.member = null; auth.isAdmin = false })

  // 홈 외 화면에서도 같은 바: 메뉴 5개(현재 화면 표시), 검색·프로필, 로그아웃 없음
  for (const path of ['/', '/timetable', '/boards', '/boards/12', '/meetings', '/mypage']) {
    test(`${path}: UNIV3 로고(배지 없음)·메뉴·검색·프로필, 로그아웃 버튼 없음`, () => {
      auth.member = USER
      at(path)
      const nav = top()
      const logo = within(nav).getByRole('link', { name: 'UNIV3' })
      expect(logo.getAttribute('href')).toBe('/')
      expect(logo.textContent).toBe('UNIV3')                                    // 학교 배지 없음 (학교 이름은 홈 제목)
      expect(logo.children).toHaveLength(0)
      const menu = nav.querySelector('.nav-top-menu')
      expect(within(menu).getAllByRole('link').map(a => a.textContent)).toEqual(['홈', '시간표', '게시판', '미팅', '프로필'])
      expect(within(nav).getByRole('link', { name: '게시판 검색' }).getAttribute('href')).toBe('/boards?scope=SCHOOL')
      expect(within(nav).getByRole('link', { name: '내 프로필' }).getAttribute('href')).toBe('/mypage')
      expect(within(nav).queryByRole('button', { name: '로그아웃' })).toBeNull()
      expect(nav.classList.contains('nav-top-home')).toBe(false)            // 2026-12-15: 모바일 홈도 위쪽 바를 보임 (학교 이름 + 검색·프로필)
    })
  }

  test('관리자(/admin): UNIV3 로고, 관리자 메뉴, 검색은 전체 게시판, 로그아웃 버튼 없음', () => {
    auth.member = { memberNo: 9, name: '관리자', role: 'ROLE_ADMIN', schoolName: null }
    auth.isAdmin = true
    at('/admin')
    const nav = top()
    expect(within(nav).getByRole('link', { name: 'UNIV3' }).textContent).toBe('UNIV3')
    expect(within(nav.querySelector('.nav-top-menu')).getAllByRole('link').map(a => a.textContent)).toContain('관리자')
    expect(within(nav).getByRole('link', { name: '게시판 검색' }).getAttribute('href')).toBe('/boards?scope=ALL')
    expect(within(nav).queryByRole('button', { name: '로그아웃' })).toBeNull()
    expect(nav.classList.contains('nav-top-home')).toBe(false)
  })

  test('모바일 홈(/)도 위쪽 바: 학교 이름(배지 없음) + 검색·프로필, 관리자는 UNIV3 + 검색은 전체 게시판', () => {
    auth.member = USER
    at('/')
    expect(within(top().querySelector('.nav-appbar-title')).getByRole('heading').textContent).toBe('신구대학교')
    expect(within(top().querySelector('.nav-appbar-actions')).getByRole('link', { name: '검색' }).getAttribute('href')).toBe('/boards?scope=SCHOOL')
    cleanup()
    auth.member = { memberNo: 9, name: '관리자', role: 'ROLE_ADMIN', schoolName: null }
    auth.isAdmin = true
    at('/')
    expect(within(top().querySelector('.nav-appbar-title')).getByRole('heading').textContent).toBe('UNIV3')
    expect(within(top().querySelector('.nav-appbar-title')).getByRole('combobox', { name: '볼 학교' })).toBeTruthy()   // 관리자 홈: 볼 학교 드롭다운 (2026-12-16)
    expect(within(top().querySelector('.nav-appbar-actions')).getByRole('link', { name: '검색' }).getAttribute('href')).toBe('/boards?scope=ALL')
  })

  test('비로그인: 로고 + 로그인·회원가입 (그대로), 검색·프로필 없음', () => {
    at('/')
    const nav = top()
    expect(within(nav).getByRole('link', { name: '로그인' })).toBeTruthy()
    expect(within(nav).getByRole('link', { name: '회원가입' })).toBeTruthy()
    expect(within(nav).queryByRole('link', { name: '게시판 검색' })).toBeNull()
    expect(screen.queryByRole('navigation', { name: '하단 메뉴' })).toBeNull()
  })

  test('다른 화면이 넘긴 state.toast를 토스트로 보여줌', () => {
    at('/', { toast: '로그아웃 되었습니다' })
    expect(screen.getByText('로그아웃 되었습니다').className).toBe('toast')
  })

  test('모바일 위쪽 바(2026-12-15 시안): 탭 첫 화면은 학교 이름만(앞 글자 배지 없음) + 검색·프로필, 상세는 뒤로 가기 + 제목', () => {
    auth.member = USER
    for (const path of ['/timetable', '/boards', '/meetings', '/mypage']) {
      at(path)
      const bar = top().querySelector('.nav-appbar-title')
      expect(within(bar).getByRole('heading').textContent, path).toBe('신구대학교')
      expect(bar.querySelector('button[aria-label="뒤로 가기"]')).toBeNull()
      const actions = top().querySelector('.nav-appbar-actions')
      expect(within(actions).getByRole('link', { name: '검색' }).getAttribute('href')).toBe('/boards?scope=SCHOOL')
      expect(within(actions).getByRole('link', { name: '프로필' }).getAttribute('href')).toBe('/mypage')
      cleanup()
    }
    at('/boards/12')
    const bar = top().querySelector('.nav-appbar-title')
    expect(within(bar).getByRole('heading').textContent).toBe('게시글')
    expect(within(bar).getByRole('button', { name: '뒤로 가기' })).toBeTruthy()
    expect(top().querySelector('.nav-appbar-actions')).toBeNull()
    cleanup()
    at('/meetings/matches/9')                                                         // 2026-12-16: 매칭 결과도 상세 규칙
    const mbar = top().querySelector('.nav-appbar-title')
    expect(within(mbar).getByRole('heading').textContent).toBe('매칭 결과')
    expect(within(mbar).getByRole('button', { name: '뒤로 가기' })).toBeTruthy()
  })

  test('위쪽 바·하단 탭 모두 반투명 유리(ui-bar)', () => {
    auth.member = USER
    at('/boards')
    expect(top().classList.contains('ui-bar')).toBe(true)
    expect(screen.getByRole('navigation', { name: '하단 메뉴' }).classList.contains('ui-bar')).toBe(true)
  })

  test('학교가 없는 관리자는 탭 첫 화면 제목이 UNIV3', () => {
    auth.member = { memberNo: 9, name: '관리자', role: 'ROLE_ADMIN', schoolName: null }
    auth.isAdmin = true
    at('/admin')
    expect(within(top().querySelector('.nav-appbar-title')).getByRole('heading').textContent).toBe('UNIV3')
  })
})
