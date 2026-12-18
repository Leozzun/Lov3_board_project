import axios from 'axios'

const api = axios.create({
  baseURL: '/api',
})

// 요청 인터셉터: JWT 토큰 자동 첨부 (요청에 Authorization을 직접 넣었으면 그대로: dev 띠가 관리자 토큰으로 부를 때)
api.interceptors.request.use((config) => {
  const token = localStorage.getItem('token')
  if (token && !config.headers.Authorization) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

const SCHOOL_REQUIRED_MESSAGE = '학교 인증을 먼저 해 주세요.'

// 응답 인터셉터: 401 시 로그아웃 처리
// - 로그인 요청 자체의 401(아이디·비밀번호 틀림, 정지 계정)은 로그인 화면이 직접 안내하므로 이동하지 않음
// - 그 밖의 401(토큰 만료, 사용 중 정지 등)은 이유를 잠깐 저장해 두고 로그인 화면에서 한 번 보여줌
api.interceptors.response.use(
  (response) => response,
  (error) => {
    if (error.response?.status === 401 && error.config?.url !== '/login') {
      localStorage.removeItem('token')
      localStorage.removeItem('member')
      try {
        const message = error.response?.data?.message
        if (message) sessionStorage.setItem('authMessage', message)
      } catch { /* 저장 불가 환경이면 안내 없이 이동 */ }
      window.location.href = '/login'
    }
    // 학교 인증 전 계정(서버 JWTFilter 403): 저장된 로그인 정보를 고쳐서 학교 인증 화면으로 (App.jsx의 SchoolGate)
    if (error.response?.status === 403 && error.response?.data?.message === SCHOOL_REQUIRED_MESSAGE) {
      try {
        const member = JSON.parse(localStorage.getItem('member') || 'null')
        if (member && member.schoolVerified !== false) {
          localStorage.setItem('member', JSON.stringify({ ...member, schoolVerified: false }))
          window.location.href = '/'
        }
      } catch { /* 저장 불가 환경이면 그대로 */ }
    }
    return Promise.reject(error)
  }
)

// 로그인 (x-www-form-urlencoded)
export const login = async (username, password) => {
  const params = new URLSearchParams()
  params.append('username', username)
  params.append('password', password)

  const response = await api.post('/login', params, {
    headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
  })

  const token = response.headers['authorization']?.replace('Bearer ', '')
  return { token, member: response.data }
}

// 회원
export const signUp           = (data) => api.post('/members', data)
export const checkId          = (id) => api.get(`/members/check?id=${id}`)
export const sendEmailCode    = (email) => api.post('/members/email-verifications', { email })
export const verifyEmailCode  = (email, code) => api.post('/members/email-verifications/verify', { email, code })
export const getMyInfo        = () => api.get('/members/my')
export const updateMyInfo     = (data) => api.put('/members/my', data)
export const saveMyPhotos     = (keys) => api.put('/members/my/photos', { keys })   // 보낸 순서 = 표시 순서, 첫 번째 = 대표
export const withdrawMyAccount = (pwd) => api.post('/members/my/withdraw', { pwd })
export const enterName        = (name) => api.put('/members/my/name', { name })   // 온보딩 닉네임 (한 번만)
export const enterGender      = (gender) => api.put('/members/my/gender', { gender })
export const getMyVerification   = () => api.get('/members/my/verification')
export const requestVerification = () => api.post('/members/my/verification')           // 포즈 받기 (30분)
export const submitSelfie        = (file) => { const f = new FormData(); f.append('file', file); return api.post('/members/my/verification/selfie', f) }
export const saveMyTags       = (tagIds) => api.put('/members/my/tags', { tagIds })   // 최대 5개, 보낸 목록으로 교체

// 학교 인증 (U2)
export const getMyDepartments    = () => api.get('/members/my/school/departments')   // { departments: [{ departmentId, departmentName }], source } 내 학교 학과 목록 (U4-7)
export const getMySchool          = () => api.get('/members/my/school')   // { schoolId, schoolName, verifiedDate, nextChangeDate, signupEmailSchoolId, signupEmailSchoolName }
export const sendSchoolCode       = (schoolEmail) => api.post('/members/my/school/code', { schoolEmail })
export const verifySchoolCode     = (schoolEmail, code) => api.post('/members/my/school/verify', { schoolEmail, code })
export const verifyWithSignupEmail = () => api.post('/members/my/school/signup-email')   // 가입 이메일이 학교 메일일 때
export const requestSchool        = (schoolEmail) => api.post('/members/my/school/requests', { schoolEmail })   // 우리 학교 추가 요청 (도메인만 기록)

// 가입 화면: 메일 도메인(@ 뒷부분만) → 사용 중인 학교 이름 { schoolName } (없으면 null, IP당 분당 제한)
export const lookupSchool         = (domain) => api.get('/schools/lookup', { params: { domain } })
export const requestSchoolBeforeSignup = (schoolEmail) => api.post('/schools/requests', { schoolEmail })   // 가입 화면 우리 학교 추가 요청 (로그인 전, IP 제한)

// 켜고 꺼진 기능 { identityVerification }
export const getFeatures          = () => api.get('/features')

// 활동 지역
export const getRegions        = () => api.get('/regions')
export const getTags           = () => api.get('/tags')

// 관리자
export const adminGetMembers      = () => api.get('/admin/members')
export const adminDeleteMember    = (memberNo) => api.delete(`/admin/members/${memberNo}`)
export const adminUpdateMember    = (memberNo, data) => api.patch(`/admin/members/${memberNo}`, data)
export const adminGetVerifications  = () => api.get('/admin/verifications')
export const adminApproveVerification = (id) => api.post(`/admin/verifications/${id}/approve`)
export const adminRejectVerification  = (id, reason) => api.post(`/admin/verifications/${id}/reject`, { reason })
export const adminGetPhotoReviews   = () => api.get('/admin/photo-reviews')
export const adminApprovePhotoReview = (id) => api.post(`/admin/photo-reviews/${id}/approve`)
export const adminRejectPhotoReview  = (id, reason) => api.post(`/admin/photo-reviews/${id}/reject`, { reason })
export const adminGetSchools      = () => api.get('/admin/schools')
export const adminAddSchool       = (data) => api.post('/admin/schools', data)                 // { schoolName, regionId }
export const adminUpdateSchool    = (schoolId, data) => api.patch(`/admin/schools/${schoolId}`, data)   // 보낸 항목만 { schoolName, regionId, active, meetingEnabled, googlePlaceId }
// 학교별 학과 목록 (U4-7): 추가·이름 바꾸기·숨김, 직접 입력 학과(회원 수 많은 순·비슷한 후보) 합치기
export const adminGetDepartments         = (schoolId) => api.get(`/admin/schools/${schoolId}/departments`)
export const adminAddDepartment          = (schoolId, departmentName) => api.post(`/admin/schools/${schoolId}/departments`, { departmentName })
export const adminUpdateDepartment       = (schoolId, departmentId, data) => api.patch(`/admin/schools/${schoolId}/departments/${departmentId}`, data)   // { departmentName } | { hidden }
export const adminGetFreeTextDepartments = (schoolId) => api.get(`/admin/schools/${schoolId}/departments/free-text`)
export const adminMergeDepartment        = (schoolId, departmentId, data) => api.post(`/admin/schools/${schoolId}/departments/${departmentId}/merge`, data)   // { mergeName } | { mergeDepartmentId } → { department, meetingApplications, matches }
export const adminAddSchoolDomain = (schoolId, data) => api.post(`/admin/schools/${schoolId}/domains`, data)   // { domain, includeSubdomains }
export const adminDeleteSchoolDomain = (schoolId, domainId) => api.delete(`/admin/schools/${schoolId}/domains/${domainId}`)
export const adminGetSchoolRequests = () => api.get('/admin/schools/requests')                 // [{ domain, requestCount, lastRequestDate }]
export const adminLinkSchoolRequest = (data) => api.post('/admin/schools/requests/link', data)     // { domain, schoolId, includeSubdomains }
export const adminCreateSchoolFromRequest = (data) => api.post('/admin/schools/requests/create', data)   // { domain, schoolName, regionId, includeSubdomains }
export const adminIgnoreSchoolRequest = (domain) => api.post('/admin/schools/requests/ignore', { domain })

// 미팅 (U5-1, SPEC 9-2)
export const getMeetings          = (kind, schoolId) => api.get('/meetings', { params: { kind, ...(schoolId ? { schoolId } : {}) } })   // 우리 학교 모집 중 (학교 인증 회원). schoolId는 관리자 "볼 학교"만
export const adminGetMeetings     = (status, hidden = false) => api.get('/admin/meetings', { params: hidden ? { hidden: true } : status ? { status } : {} })   // status 없으면 지난주부터 전부, hidden이면 숨긴 모임만 (V40)
export const adminCreateMeeting   = (data) => api.post('/admin/meetings', data)                 // { kind, teamSize, schoolIds, meetAt, applyEnd?, genderCap?, intro? }
export const adminUpdateMeeting   = (id, data) => api.put(`/admin/meetings/${id}`, data)        // 초안: 시각·정원·소개글, 모집 중: 정원·소개글
export const adminOpenMeeting     = (id) => api.post(`/admin/meetings/${id}/open`)
export const adminCancelMeeting   = (id) => api.post(`/admin/meetings/${id}/cancel`)
export const adminHideMeeting     = (id) => api.post(`/admin/meetings/${id}/hide`)     // 취소 모임 목록에서 숨기기 (V40)
export const adminUnhideMeeting   = (id) => api.post(`/admin/meetings/${id}/unhide`)
export const adminDeleteMeeting   = (id) => api.delete(`/admin/meetings/${id}`)   // 취소 + 매칭 없던 모임만 (U5-3 보완)
export const adminCreateMeetingDrafts = () => api.post('/admin/meetings/drafts')               // { created }
export const adminGetMeetingStats  = (id) => api.get(`/admin/meetings/${id}/stats`)            // 숫자만 (운영도)

// 미팅 신청·매칭 (U5-2)
export const applyMeeting         = (meetingId) => api.post(`/meetings/${meetingId}/applications`)    // { applicationId, status, matchId, classNotice }
export const cancelMeetingApplication = (applicationId) => api.delete(`/meetings/applications/${applicationId}`)
export const getMeetingStats      = (meetingId) => api.get(`/meetings/${meetingId}/stats`)
export const getMyMeetings        = () => api.get('/meetings/my')
export const getMeetingMatch      = (matchId) => api.get(`/meetings/matches/${matchId}`)
export const enterBirthDate       = (birthDate) => api.put('/members/my/birth-date', { birthDate })   // 한 번만
export const getBlocks            = () => api.get('/blocks')
export const blockMember          = (memberNo) => api.post('/blocks', { memberNo })
export const unblockMember        = (memberNo) => api.delete(`/blocks/${memberNo}`)

// 매칭 뒤 (U5-3): 대표 안내 확인, 오픈채팅 링크, 카페
export const ackMatchLeader       = (matchId) => api.post(`/meetings/matches/${matchId}/leader-ack`)
export const postOpenChat         = (matchId, openChatUrl) => api.put(`/meetings/matches/${matchId}/open-chat`, { openChatUrl })
export const chooseMatchCafe      = (matchId, placeId) => api.put(`/meetings/matches/${matchId}/cafe`, { placeId })
// U5-4: 매칭 후 취소(24시간 안이면 경고 1회 → { warned }), 노쇼 신고(같은 매칭 사람, 모임 시각부터 24시간)
export const leaveMatch           = (matchId) => api.post(`/meetings/matches/${matchId}/leave`)
export const reportNoShow         = (matchId, targetMemberNo) => api.post(`/meetings/matches/${matchId}/noshow`, { targetMemberNo })
// U5-4 관리자: 미팅 경고 목록·취소, 노쇼 신고 들어온 매칭(숫자) → 하나 열어 보기(열람 기록), 열람 기록
export const adminGetMeetingWarnings   = (memberNo) => api.get('/admin/meeting-warnings', { params: memberNo ? { memberNo } : {} })
export const adminCancelMeetingWarning = (id) => api.post(`/admin/meeting-warnings/${id}/cancel`)
export const adminGetNoShowMatches     = () => api.get('/admin/meeting-noshow')
export const adminOpenNoShowMatch      = (matchId) => api.get(`/admin/meeting-noshow/${matchId}`)
export const adminGetMatchAccessLogs   = () => api.get('/admin/meeting-noshow/access-logs')
export const devShiftMeetingTime       = (meetingId, mode) => api.post(`/admin/dev/meetings/${meetingId}/shift-time`, null, { params: { mode } })   // dev: LATE_CANCEL | REPORT_OPEN | REPORT_CLOSED
export const searchMatchCafes     = (matchId, q) => api.get(`/meetings/matches/${matchId}/cafes/search`, { params: { q } })
export const getMatchCafe         = (matchId, placeId) => api.get(`/meetings/matches/${matchId}/cafes/${placeId}`)        // { name, address, mapsUrl, available }
export const getMatchCafePhoto    = (matchId, placeId) => api.get(`/meetings/matches/${matchId}/cafes/${placeId}/photo`)  // 204 = 사진 없음
export const adminGetMeetingCafes = (meetingId) => api.get(`/admin/meetings/${meetingId}/cafes`)
export const adminRefreshMeetingCafes = (meetingId) => api.post(`/admin/meetings/${meetingId}/cafes`)               // { count }
export const adminSearchSchoolPlaces = (q) => api.get('/admin/meetings/school-places', { params: { q } })          // [{ placeId, name, address }]

// dev 전용 (운영에는 주소가 없음, /features devTools로 버튼 표시)
export const devCreateTestMembers = (groups) => api.post('/admin/dev/test-members', { groups })   // [{ school, department, gender, count }]
export const devListTestMembers   = () => api.get('/admin/dev/test-members')
export const devDeleteTestMembers = () => api.delete('/admin/dev/test-members')
export const devTestMemberToken   = (memberNo) => api.post(`/admin/dev/test-members/${memberNo}/token`)
// dev 띠(테스트 계정으로 보는 중): 보관해 둔 관리자 토큰으로 부름
const asAdmin = (adminToken) => ({ headers: { Authorization: `Bearer ${adminToken}` } })
export const devListTestMembersAsAdmin = (adminToken) => api.get('/admin/dev/test-members', asAdmin(adminToken))
export const devTestMemberTokenAsAdmin = (adminToken, memberNo) => api.post(`/admin/dev/test-members/${memberNo}/token`, null, asAdmin(adminToken))
export const devExpireMatchLink    = (matchId) => api.post(`/admin/dev/matches/${matchId}/expire-link`)
export const devMeetingApplications = (meetingId) => api.get(`/admin/dev/meetings/${meetingId}/applications`)
// 관리자 시간표 탭 (U4-6 5단계). AI 정리는 회원과 같은 parseTimetableText
export const adminGetTimetables   = (params) => api.get('/admin/timetables', { params })        // { schoolId, year, term, department? }
export const adminCreateTimetable = (data) => api.post('/admin/timetables', data)             // { schoolId, year, term, department, title(없으면 과목 목록에 더함), source, courses }
export const adminUpdateTimetable = (id, data) => api.put(`/admin/timetables/${id}`, data)    // { title, source, courses } 통째로
export const adminDeleteTimetable = (id) => api.delete(`/admin/timetables/${id}`)
export const adminHideCatalog     = (data) => api.post('/admin/timetables/hidden', data)      // { schoolId, year, term, department, kind: BUNDLE|COURSE, key }
export const adminUnhideCatalog   = (id) => api.delete(`/admin/timetables/hidden/${id}`)
export const adminGetTags         = () => api.get('/admin/tags')
export const adminAddTag          = (name) => api.post('/admin/tags', { name })
export const adminUpdateTag       = (tagId, data) => api.patch(`/admin/tags/${tagId}`, data)   // { name } 또는 { active }
export const adminReorderTags     = (tagIds) => api.put('/admin/tags/order', { tagIds })
export const adminPingAi          = () => api.post('/admin/ai/ping')                       // Lambda 연결·모델·오늘 호출 수 (Bedrock 호출 없음)
export const adminGetGoogleStatus = () => api.get('/admin/places/google-status')            // Google 키 설정 여부, 오늘 호출 수 / 한도
export const adminExtractPlaces   = (text) => api.post('/admin/places/extract', { text })   // AI 추출 → Google 검색 → 신뢰도 (저장 없음)
export const adminSearchGooglePlaces = (query) => api.get('/admin/places/google-search', { params: { query } })
export const adminConfirmPlaces   = (places) => api.post('/admin/places/confirm', { places })   // [{ googlePlaceId, placeName, regionId, placeCategory, placeInfo, publicConfirmed }]

// 파일 업로드
export const uploadImage     = (file) => { const f = new FormData(); f.append('file', file); return api.post('/admin/upload/image', f) }
export const uploadUserImage = (file) => { const f = new FormData(); f.append('file', file); return api.post('/upload/image', f) }

// 장소
// filters: { regionIds: [1, 4], category: 'CAFE' } (둘 다 선택, 지역이 없으면 전체), 최근 등록순
const placeParams = ({ regionIds, category } = {}) => ({
  ...(regionIds?.length ? { regionIds: regionIds.join(',') } : {}),
  ...(category ? { category } : {}),
})
export const getPlaces     = (filters) => api.get('/places', { params: placeParams(filters) })
export const searchPlaces  = (keyword, filters) => api.get('/places/search', { params: { keyword, ...placeParams(filters) } })
export const getPlace      = (id) => api.get(`/places/${id}`)
export const getPlaceGoogle = (id) => api.get(`/places/${id}/google`)   // 로그인 회원만. { available, reason, address, mapsUrl } — 지금 쓰는 화면 없음
export const addPlace      = (data) => api.post('/places', data)
export const updatePlace   = (id, data) => api.put(`/places/${id}`, data)
export const deletePlace   = (id) => api.delete(`/places/${id}`)

// 게시글
// 게시판 params: { scope: SCHOOL|ALL, boardType, schoolId(관리자만), page, size } (U3)
export const getBoards     = (params) => api.get('/boards', { params })
export const getMyBoards   = () => api.get('/boards/my')
export const getBoard      = (id) => api.get(`/boards/${id}`)
export const searchBoards  = (keyword, params) => api.get('/boards/search', { params: { keyword, ...params } })
export const getHome          = (schoolId) => api.get('/home', { params: schoolId ? { schoolId } : {} })   // 홈 (U6): 섹션별 { data, error }. schoolId는 관리자 "볼 학교"만
export const getPopularBoards = (params) => api.get('/boards/popular', { params })   // { scope, schoolId } → 최대 3개
export const addBoard      = (data) => api.post('/boards', data)       // { title, content, scope, boardType, anonymous }
export const updateBoard   = (id, data) => api.put(`/boards/${id}`, data)
export const deleteBoard   = (id) => api.delete(`/boards/${id}`)

// 댓글·공감·신고 (U3-2~U3-4)
export const getComments   = (boardId) => api.get(`/boards/${boardId}/comments`)
export const addComment    = (boardId, data) => api.post(`/boards/${boardId}/comments`, data)   // { content, anonymous, parentCommentId }
export const deleteComment = (boardId, commentId) => api.delete(`/boards/${boardId}/comments/${commentId}`)
export const likeBoard     = (boardId) => api.post(`/boards/${boardId}/likes`)      // → { liked, likeCount }
export const unlikeBoard   = (boardId) => api.delete(`/boards/${boardId}/likes`)
export const likeComment   = (boardId, commentId) => api.post(`/boards/${boardId}/comments/${commentId}/likes`)
export const unlikeComment = (boardId, commentId) => api.delete(`/boards/${boardId}/comments/${commentId}/likes`)
export const reportTarget  = (data) => api.post('/reports', data)       // { targetType: BOARD|COMMENT|MEMBER, targetId, reason, detail }

// 관리자 지표 (U8). schoolId가 없으면 전체
export const adminGetStats = (schoolId) => api.get('/admin/stats', { params: schoolId ? { schoolId } : {} })
// 관리자 게시판 신고 (U3-4)
export const adminGetReports    = (status = 'PENDING') => api.get('/admin/reports', { params: { status } })
export const adminHandleReport  = (data) => api.post('/admin/reports/handle', data)   // { targetType, targetId, action: HIDE|RESTORE|DELETE|DISMISS }
export const adminRevealWriter  = (data) => api.post('/admin/reports/reveal', data)   // { targetType, targetId, reason } → { writerNo, writerName, writerStatus, schoolName }
export const adminGetRevealLogs = () => api.get('/admin/reports/reveal-logs')

// ===== 시간표 (U4-1, 내 것만. 우리 과 시간표는 아래 U4-6). term: SPRING(1학기)·SUMMER(여름)·FALL(2학기)·WINTER(겨울) =====
export const getTimetables      = () => api.get('/timetables')                          // { currentYear, currentTerm, semesters: [{ year, term, courseCount }] }
export const getTimetable       = (year, term) => api.get(`/timetables/${year}/${term}`)  // { year, term, courses: [...] }
export const addTimetableCourse = (year, term, data) => api.post(`/timetables/${year}/${term}/courses`, data)
export const updateTimetableCourse = (courseId, data) => api.put(`/timetables/courses/${courseId}`, data)
export const deleteTimetableCourse = (courseId) => api.delete(`/timetables/courses/${courseId}`)
export const deleteTimetableSemester = (year, term) => api.delete(`/timetables/${year}/${term}`)
export const addTimetableCourses = (year, term, data) => api.post(`/timetables/${year}/${term}/courses/batch`, data)   // { source: 'AI_TEXT', courses: [...] } 전부 또는 하나도
export const parseTimetableText = (text) => api.post('/timetables/parse-text', { text }, { timeout: 45000 })   // AI 초안 (저장 안 함)
export const getTimetableParseUsage = () => api.get('/timetables/parse-text/usage')                        // { remainingToday, dailyLimit, maxChars }
// 시간표 사진 → AI 초안 (U4-5, 저장 안 함). 브라우저에서 1600px JPEG로 줄인 Blob을 보냄
export const parseTimetableImage = (blob) => {
  const form = new FormData()
  form.append('image', blob, 'timetable.jpg')
  return api.post('/timetables/parse-image', form, { timeout: 45000 })
}
export const getTimetablePhotoUsage = () => api.get('/timetables/parse-image/usage')   // { remainingToday, dailyLimit, maxBytes, consented }
export const consentTimetablePhoto  = () => api.post('/timetables/parse-image/consent')

// ===== 우리 과 시간표·과목 목록 (U4-6, SPEC 7-6). 인원수·회원 정보는 오지 않음, key는 내용으로 만든 값 =====
export const getCatalogSetting      = () => api.get('/timetables/catalog/setting')                      // { noticeSeen, excluded }
export const seeCatalogNotice       = () => api.post('/timetables/catalog/notice')
export const updateCatalogSetting   = (excluded) => api.put('/timetables/catalog/setting', { excluded })
export const getCatalogCourses      = (year, term) => api.get(`/timetables/${year}/${term}/catalog/courses`)   // { department, courses: [{ key, official, name, professor, room, credit, times }] }
export const searchCatalogCourses   = (year, term, name) => api.get(`/timetables/${year}/${term}/catalog/courses/search`, { params: { name } })   // 같은 모양, 최대 20개
export const getCatalogTimetables   = (year, term) => api.get(`/timetables/${year}/${term}/catalog/timetables`)   // { department, timetables: [{ key, official, titles, mine, credits, courseNames }] }
export const getCatalogTimetable    = (year, term, key) => api.get(`/timetables/${year}/${term}/catalog/timetables/${key}`)   // + courses, replace: { courses, grades } (덮어쓰면 지워질 수)
export const importCatalogTimetable = (year, term, key, data) => api.post(`/timetables/${year}/${term}/catalog/timetables/${key}/import`, data)   // { mode: MERGE|REPLACE, expectedCourses, expectedGrades } → { added, skipped, creditUnknown, overlaps, ... }

// ===== 학점 계산기 (U4-3, 나만 보기). 성적을 바꾸면 다시 계산한 전체 결과가 옴 =====
export const getGrades          = () => api.get('/grades')
export const updateGradeSettings = (data) => api.put('/grades/settings', data)                       // { gradeScale: 4.5|4.3, graduationCredit: 1~300|null }
export const updateCourseGrade  = (courseId, data) => api.put(`/timetables/courses/${courseId}/grade`, data)   // { grade: 글자|null, excludeFromGpa }

export default api
