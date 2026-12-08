# UNIV3 작업 로드맵 (구 LOV3)

한 번에 한 단계씩. 시작 전에 계획을 보여주고 확인받은 뒤 진행. 끝나면 체크하고 맨 아래 "진행 로그"에 날짜와 한 줄 요약.
상세 동작은 `docs/LOV3_SPEC.md`(UNIV3 기준으로 다시 씀)의 해당 장을 따름.

**2026-12-08 방향 전환**: 데이트 코스 매칭(LOV3) → 대학생 커뮤니티(UNIV3). 0~7단계는 LOV3 때 완료한 기록이라 그대로 두고, 새 작업은 아래 **U1~U7**.
LOV3 마지막 상태는 태그 `lov3-final-before-univ3`. 커밋 메시지는 `feat(U1): …` 형식.
0~7단계 제목의 "SPEC n장"은 LOV3 명세 기준 번호 (태그의 SPEC). U단계의 SPEC 번호는 새 명세 기준.

## 0. 현재 코드 파악 (코드 수정 없음)
- [x] 백엔드·프론트 폴더 구조, 빌드 도구, 패키지 규칙
- [x] 엔티티 4개, 컨트롤러, API 31개 목록
- [x] 인증: JWT 흐름, 관리자 권한(`ROLE_ADMIN` 등) 존재 여부
- [x] 기존 프로필, 개인 신청 기능의 구조와 상태값, 1:1 채팅 기능 유무
- [x] 기존 사진 저장 방식 (DB? 로컬? S3?)
- [x] 빌드·테스트 결과
- [x] GitHub Actions 워크플로가 어떤 브랜치 푸시에서 배포되는지 확인 (feature 브랜치 푸시로 배포가 돌지 않는지)
- 결과: `docs/CURRENT_STRUCTURE.md` 작성 + 사용자에게 요약 보고. 명세와 충돌하는 점이 있으면 여기서 먼저 알려줘.

## 1. 긴급 정리 (0단계 결정 반영)
- [x] 비로그인 개인정보 노출 수정: 공개용 회원 DTO 분리, 이메일은 어떤 공개 응답에도 넣지 않음
- [x] LiveKit 전체 삭제: 백엔드 코드·설정·의존성·Security 규칙, 프론트 화면·라우트·메뉴·패키지
- [x] 비밀값 환경변수화: JWT secret(`SPRING_JWT_SECRET`, 없으면 시작 실패), dev DB 비밀번호, compose `MYSQL_ROOT_PASSWORD`, `deploy.yml`의 `.env` 생성 단계, GitHub Secrets 목록 정리

## 2. 공통 기반
- [x] Flyway 도입, 운영 DB의 현재 스키마를 baseline으로
- [x] 관리자 API 경로 규칙(백엔드 `/admin/**`, 프론트에서는 `/api/admin/**`)과 Security 설정(PATCH 포함), 일반 사용자 403 테스트. `GET /boards/my`가 비로그인 허용이라 500 나는 문제도 같이 수정
- [x] S3 업로드 모듈 (업로드, 삭제, 비공개 경로 지원). 버킷·자격 증명은 사용자 확인
- [x] 기존 사진 S3 이전: 업로드 API를 S3로 교체, 기존 `/images/...` 파일 이전과 DB URL 갱신
- [x] `src/main/resources/static/images` git 추적 제거 + `.gitignore` (S3 이전 후. 먼저 빼면 운영 jar에서 기존 장소 사진이 사라짐)
- [x] 공통 오류 응답 형식 확인 (기존 것이 있으면 재사용)
- [x] `_reference/`를 `.gitignore`에 추가

## 3. 회원가입·인증 (SPEC 1-1, 1-3)
- [x] 이메일 인증 코드 발송·검증 (Gmail SMTP, `EmailSender` 인터페이스로 SES 교체 가능)
- [x] 가입 입력 확장: 성별, 생년월일(`birth_date`, 만 19세 미만 거부), 약관 동의 기록. `name` 컬럼은 유지하고 화면에서 "닉네임"으로 표시
- [x] 기존 회원: `birth_date`가 없으면 다음 로그인 때 입력받기 (만 19세 미만이면 이용 정지, `member.status`)
- [x] 시작 전 정리: EC2의 예전 업로드 볼륨(`<프로젝트>_upload-images`) 삭제 — 2-7에서 컨테이너 연결만 끊고 남겨둠. 사본: `~/backup/<날짜>/upload-images.tgz`, S3 `prod/legacy/`. 명령은 `docs/DEPLOY_ENV.md` 7장
- [x] 탈퇴 시 개인정보 삭제 (S3 프로필 사진 삭제 포함, `legacy/`는 다른 곳에서 안 쓸 때만)

## 4. 지역과 프로필 확장 (SPEC 2)
- [x] `region` 테이블 + 시드 데이터(수도권) + 회원 활동 지역 (인천은 2026-07 개편: 제물포구·영종구·서해구·검단구)
- [x] 가입 최소화 + 가입 후 온보딩(`/onboarding`): 필수 단계(생년월일 → 성별 → 활동 지역, 빠진 것만, 끝내기 전 다른 화면 차단), 선택 단계 구조(4-2·4-4에서 추가)
- [x] 프로필 항목 확장, 사진 최대 6장(대표 1 + 추가 5) S3 저장·순서 변경·삭제
- [x] 사진 교체·삭제 시 예전 S3 객체 삭제 (`legacy/`는 삭제하지 않음). 장소 사진 교체에도 적용
- [x] 업로드는 `tmp/`에 먼저 저장 → 장소 등록·프로필 저장 시 정식 경로(`place/`, `profile/`)로 이동(S3 복사 후 tmp 삭제). 저장 안 한 업로드는 `tmp/`에 남음
- [x] S3 수명 주기 규칙: `dev/tmp/`, `prod/tmp/` 1일 후 자동 삭제 (콘솔 설정 순서 `docs/AWS_S3_SETUP.md` ⑦, 설정은 사용자)
- [x] 연락처(카카오톡 ID / 인스타그램 ID) 형식 검증 + 암호화 저장, 공개할 연락처 선택
- [x] 공개 범위대로 응답 DTO 분리 (공개용 / 로그인 사용자용 / 본인용) — 1단계에서 만든 공개용 DTO를 확장. 연락처는 본인 전용 API, 상대 공개는 5·6장
- [x] 프론트: 프로필 편집, 프로필 보기 화면 (연락처 카드는 4-3)

## 5. 본인확인 배지 (SPEC 1-2)
- [x] 포즈 제시 → 셀카 업로드(비공개) → 관리자 승인/거절 → 셀카 삭제
- [x] 대표 사진 변경 시 배지 처리 (배지 유지, 승인 때 없던 사진이 대표면 관리자 "사진 변경 확인" → 다른 사람이면 해제)
- [x] 관리자 검수 화면

## 6. AI 호출 기반 (개인 계정 Lambda + Bedrock) — 2026-12-07 변경: 학교 계정 대신 개인 계정
- [x] `lambda/lov3_ai/lambda_function.py`: 함수 하나 + task(`ping`, `place_extract`), 모델 ID는 task별 환경변수, 오류 400/500/502 + 코드, 로그에 글 내용 없음 + Python 단위 테스트
- [x] Spring `AiClient`: 함수 이름으로 호출, body 이중 파싱, 동시 3개(대기 없이 거절), 35초·재시도 없음, 실패 시 `AiUnavailableException`(대체 동작)
- [x] 하루 호출 제한 `V15` ai_daily_usage (장소 50 / 안전 500 / 셀카 50 / 그룹 소개 50 / 전체 1000), 관리자 `POST /admin/ai/ping`
- [x] `docs/AWS_AI_SETUP.md`: 모델 동작 확인, 실행 역할(global 프로필 + 기반 모델, 4.5·5.5), 함수 2개(30초, 예약 동시성 prod 5 / dev 2, 로그 14일), 호출 권한, Budgets $5·$10, 모델 전환, 비용 예시, 문제 해결
- [x] 콘솔 설정(사용자) → 로컬 `lov3-ai-dev` ping·place_extract 성공 확인 (첫 호출 문제: 정책 반영 지연, 사용 사례 제출, Marketplace 구독 → AWS_AI_SETUP ⑨)
- [x] 운영 배포 (`DEPLOY_ENV.md` 19장, 2026-12-07 확인: ping ok, prod 함수·Haiku 4.5, Lambda 코드 dev·prod 최신)
- [ ] Haiku 5.5 계정 제한 해제(지원 케이스 대기) → Marketplace 구독 한 번 + Lambda 환경변수만 변경

## 7. 장소 확정 이식 + 장소 저장 (SPEC 3)
- [x] 7-1 lab의 `core/ extract/ search/ resolve/` 이식(`web.mvc.place.resolver.*`, `PlaceResolverConfig`, `place-resolver.*`), 추가 의존성 없음(Google은 `RestClient`). 검색어 장소당 2개, 로그에 검색어 안 남김 — 운영 반영 2026-12-08
- [x] 7-1 `LambdaPlaceExtractor`(앞뒤 ``` 코드블록 표시를 벗기고 파싱, 예외 메시지에 모델 출력 없음), `GooglePlaceSearchClient`(Text Search Pro 필드만, Google types → 내부 카테고리 코드, 키 없음·403·429는 `SearchAuthException`) — 운영 반영 2026-12-08
- [x] 7-1 `docs/GOOGLE_PLACES_SETUP.md`: 프로젝트·결제·API 사용·키 2개(운영 Elastic IP 제한)·할당량·예산 알림·무료 확인 명령·가격(공식 가격표 2026-12-07) — 운영 반영 2026-12-08
- [x] 7-1 lab 단위 테스트 이식 후 통과 + 추출 파싱·Google 검색·흐름 테스트 — 운영 반영 2026-12-08
- [x] 7-2 `V16`: `place`에 `google_place_id`(unique)·`region_id`·`place_category`·`member_no`(ON DELETE SET NULL)·`reg_date`. `place_name`은 NOT NULL 유지, Google 장소도 관리자가 확인한 이름 저장. 기존 수동 장소는 그대로 — 운영 반영 2026-12-08
- [x] 7-2 관리자 API: `POST /admin/places/extract`, `GET /admin/places/google-search`, `POST /admin/places/confirm`(공개 장소 확인 true 아니면 400, 같은 place_id 재사용, 하나라도 틀리면 전부 저장 안 함), `GET /admin/places/google-status`. Google 하루 한도(호출 전 차감, 검색어 1개 = 1회, 모자라면 장소마다 첫 검색어부터 → 못 보낸 장소 LOW + `searchLimited`), AI 전체 한도는 AI 기능만 합산. Details 클라이언트(Essentials 필드만)·place_id 지도 링크 준비(사용은 7-4). `deploy.yml`·compose에 `GOOGLE_PLACES_API_KEY` — 운영 반영 2026-12-08
- [x] 7-3 관리자 화면 `PlaceExtractor`: AI·Google 상태와 오늘 사용량, 신뢰도별(HIGH 미리 선택 / MEDIUM 후보 선택 / LOW·NOT_FOUND 직접 검색), 후보마다 주소 + "지도에서 보기"(새 탭), 점수는 막대 + 높음/보통/낮음(숫자는 툴팁), "Google Maps" 출처 표시, 이름 기본값은 글에서 뽑은 이름, 공개 장소 확인 체크, 숙박 경고, AI를 못 써도 "직접 검색으로 추가" — 운영 반영 2026-12-08
- [x] 7-4 장소 탭: 목록(저장된 이름·사진·지역·카테고리, 기본 내 활동 지역, 지역·카테고리 필터, 최근 등록순), 상세 `/places/{id}`(저장된 정보 + Google 장소는 로그인 회원만 Details Essentials 주소 + "Google Maps" + 지도 링크, 한도·오류 시 대체 표시, 탭 메모리 10분 재사용) + 이 장소의 글. Details 하루 전체 300 + 회원별 50(`V17` member_daily_usage). 확정 폼 설명, 장소 관리 지역·카테고리. 수동 장소는 저장된 정보만 — 운영 반영 2026-12-08
- [x] 7-4 보완: 상세 지도(Maps Embed, place_id, 브라우저 키 HTTP 리퍼러 제한, `VITE_GOOGLE_MAPS_EMBED_KEY`, 키 없으면 지도 칸 없음, 비로그인도), 네이버·카카오 지도 검색 링크(저장된 이름+지역만, 수동 장소 포함), 지역 전국 확대(`V18` 비수도권 시/도 14줄, sigungu '전체', 표시 "부산"·"경남", 지역 추천 시/도 매칭)
  - 7-4 할 것(7-3 로컬 확인 때 정함): Google 장소는 주소·위치를 Details(Essentials)로 조회해서 표시 + "Google Maps" 출처(`GoogleMapsAttribution`) + 지도 링크(`GoogleMapsLinks`), 저장된 지역·카테고리 표시, 목록 기본은 내 활동 지역
  - 설명: `place.place_info`(varchar 500, 관리자 작성)가 이미 있음 → 새 컬럼 없이 그대로 사용. 관리자 확정 폼에 "설명" 칸 추가할지 7-4 계획에서 확인 (장소 관리 탭 수정에서는 지금도 입력 가능)
  - 사진: 8단계(Google 사진 + 작성자 표시) 전까지는 관리자 페이지 "장소 관리" 탭에서 직접 올리는 방식으로 안내
  - 7-4 계획 때 결정: 장소 상세에서 Google 이름(`displayName`, Details **Pro** 등급)도 실시간 조회해서 보여줄지. 목록은 저장된 `place_name`(관리자가 확인한 이름), 주소·위치는 Details Essentials
- [-] ~~7-5 링크로 장소 추출~~ — 2026-12-08 UNIV3 전환으로 삭제 (관리자 장소 추출은 7-3까지 구현 범위 그대로)
  - 블로그(네이버·티스토리) 공개 글 본문을 서버에서 읽어 추출에만 쓰고 저장 안 함 (사이트별 구조·robots.txt·이용 규칙 확인)
  - 유튜브: YouTube Data API로 영상 설명
  - 인스타: SPEC대로 URL + 캡션 붙여넣기 (캡션 자동 수집 불가)

## LOV3 이후 계획(8~18단계) 정리 — 2026-12-08
LOV3 때 세운 8~18단계는 UNIV3 단계로 옮기거나 삭제함. 원래 내용은 태그 `lov3-final-before-univ3`의 이 파일.
| LOV3 단계 | 처리 |
|---|---|
| 8 코스 게시물, 13 오늘의 코스 | 삭제 |
| 9 사용자 안전 AI | 규칙 검사기는 모드 2개로 U3, LLM 검사·본인확인 AI 1차 선별은 MVP 이후(U7 뒤) |
| 10 코스 신청과 자동 매칭 | U5 과팅 매칭으로 대체 (그룹 크기 규칙·AI 그룹 배정·참여 확정 기본안 재사용) |
| 11 개인 신청 확장 | 삭제 (`date_request` U1에서 삭제) |
| 12 신고·차단 | 게시판 신고 U3, 차단 U5 |
| 14 알림, 15 만남 후 확인·노쇼 | U7 |
| 16 관리자 지표·개인정보처리방침 | U8 정리 (방침 메모는 아래 U8에 옮김) |
| 17 측정 | U8 |
| 18 운영 준비 | U8 뒤 (휴대폰 본인인증, SES 전환) |
| 8의 "Embed 지도 다시 켤지" | U5(과팅 모임 장소 화면)에서 결정 (`SHOW_EMBED_MAP`) |
| 6 Haiku 5.5 전환 | 그대로 대기 (Lambda 환경변수만 변경) |

---

**MVP(졸업 전, 2027년 2월까지)**: 아래에서 🎯 표시. U1 → U2 → U3 → U4(직접·글 AI) → U5(개인 참여 과팅) → U6 순서. 나머지는 MVP 이후.

## U1. 구조 정리 (SPEC 0) 🎯
상세 목록·Flyway·백업: `docs/UNIV3_U1_CLEANUP.md`
- [ ] 운영 DB 백업 절차 문서(`DEPLOY_ENV.md` 23장) + 되돌리기 방법
- [ ] 개인 데이트 신청 삭제 (`date_request` 테이블·API 7개·화면) — V19
- [ ] 회원 활동 지역 삭제 (`member_region`, 온보딩 지역 단계, 프로필 표시, `PUT /members/my/regions`) — V20. `region` 데이터는 유지
- [ ] 사용자 장소 탭 삭제 (`/places` 목록·상세 화면). 관리자 장소 기능 유지, `GET /places` 관리자 전용
- [ ] 게시판 장소 연결 끊기 (`board.place_id` NULL 허용, 글쓰기 장소 선택 제거) — V21. 기존 글 처리는 결정 후
- [ ] 안 쓰는 회원 컬럼 삭제 (`age`, 결정되면 `wanted_date`) — V22
- [ ] 하단 탭 틀(홈 / 시간표 / 게시판 / 과팅·학팅 / 설정 + 관리자), `/mypage` → `/settings`, 빈 탭은 "준비 중"
- [ ] 화면 이름 UNIV3 (타이틀·로고·문구·인증 메일)
- [ ] V18(비수도권 시/도) 함께 배포

## U2. 학교 인증 (SPEC 2) 🎯
- [ ] 학교·학교 도메인 테이블 + 학교 지역(`region_id`) + 초기 학교 데이터 (범위는 결정 후)
- [ ] 학교 이메일 인증 (기존 이메일 인증 재사용, 목적 구분), 도메인 → 학교, 학교 이메일 해시로 중복 인증 방지
- [ ] 온보딩 학교 인증 단계 (필수 여부 결정 후), 설정 → 학교 인증(상태·학교 변경)
- [ ] 관리자 "학교 관리" 탭 (이름·도메인·지역)
- [ ] 나중: 학생증 + 관리자 검수 (MVP 이후)

## U3. 게시판 개편 (SPEC 8, 12, 13) 🎯
- [ ] 게시판 종류 + 학교 (우리 학교: 자유·비밀·정보·과팅 후기 / 전체: 자유), 같은 학교 인증 회원만 접근, `board.place_id` 삭제
- [ ] 익명 글쓰기 (비밀 게시판은 항상 익명), 공감, 인기글·최신글
- [ ] 댓글 새로 만들기 (익명 번호 "익명1…", "글쓴이")
- [ ] 연락처 검사 모드 2개 (`STRICT` 지금 그대로 / `COMMUNITY` 개인 연락처·연락 수단 링크만 차단, 일반 링크 허용) + 단위 테스트
- [ ] 신고 + 자동 숨김 기준 + 관리자 "게시판 신고" 탭 (익명 작성자 확인 + 열람 기록)

## U4. 시간표 + 학점 계산기 (SPEC 7)
- [ ] 🎯 시간표 데이터(학기, 과목, 시간대) + 직접 추가·수정 화면
- [ ] 🎯 글 붙여넣기 → AI 정리 (Lambda task `timetable_text`) → 미리보기 확인 후 저장, 하루 한도(회원별 + 전체)
- [ ] 사진 업로드 → AI 인식 (`timetable_image`, 동의·이름/학번 가리기 안내·S3 저장 없음·즉시 폐기) — MVP 여유 있으면
- [ ] 🎯 빈 시간 계산 (과목 내용 없이 빈 시간만)
- [ ] 🎯 학점 계산기 (성적 직접 선택 A+~F·P/NP, 학기·전체·전공 평점, 취득 학점, 졸업 목표, 4.5/4.3 만점, 나만 보기)

## U5. 과팅 (SPEC 9, 13 차단)
- [ ] 🎯 모임(같은 학교) 등록·마감 — 관리자 "과팅·학팅 모임" 탭 (날짜 범위, 형태, 마감, 최소 인원, 장소 선택)
- [ ] 🎯 개인 참여·취소 (조건: 학교 인증, 남/여, 대표 사진, 연락처)
- [ ] 🎯 매칭 규칙 순수 함수 + 단위 테스트 (성별·인원, 최소 인원 미달 취소, 차단·이전 매칭 제외, 같은 과 제외는 학과 결정 후)
- [ ] 🎯 마감 스케줄러 (한 번만 처리)
- [ ] 🎯 공통 빈 시간으로 만남 시간 추천
- [ ] 🎯 결과 화면(상대 프로필·배지) → 참여 확정 → 연락처 공개 / 오픈채팅 링크
- [ ] 🎯 차단 (설정 차단 목록, 매칭 제외)
- [ ] 친구와 팀으로 참여 (초대·수락) — MVP 이후
- [ ] 4:4, AI 그룹 배정·소개글 — MVP 이후
- [ ] 모임 장소 표시 방식 결정 (7-4 장소 상세 재사용, Embed 지도 `SHOW_EMBED_MAP`)

## U6. 홈 (SPEC 10) 🎯
- [ ] 학교 인증 안내, 오늘 시간표(지금·다음 수업), 내 과팅 현황, 우리 학교 인기글·최신글, 모집 중 과팅·학팅

## U7. 학팅·알림·후기 (SPEC 9, 14) — MVP 이후
- [ ] 학팅 (A학교 × B학교 모임, 같은 지역 학교 고르기)
- [ ] 알림 (앱 안, 종 아이콘)
- [ ] 만남 후 후기·노쇼 신고·제한
- [ ] 관리자 AI 모임 추천

## U8. 정리 (MVP 이후, 발표 전 일부)
- [ ] 개인정보처리방침·약관 초안 (법률 검토 아님 표시). LOV3 때 메모 + SPEC 17장 항목
  - 이용약관 "생년월일 허위 기재 시 이용 제한"
  - 정지 후 탈퇴한 회원의 이메일 해시 보관 (`blocked_email`), 정지 회원 탈퇴는 관리자 문의
  - 본인확인 셀카: 관리자 비교 목적, 검수 후 즉시 삭제, 최대 7일
  - 국외 이전 고지 (Bedrock global 프로필)
  - 학교 이메일 해시, 시간표·학점 나만 보기, **시간표 사진 AI 인식(동의·즉시 폐기)**, 익명 글 작성자 확인(신고 시만·열람 기록·법적 요청 시만 외부 제공)
- [ ] 관리자 지표 (가입·학교 인증·과팅 매칭률·AI 호출 수)
- [ ] 측정 (SPEC 18): 시간표 AI 인식 정확도, 연락처 검사 모드별 차단률·오탐률, 매칭 규칙, 장소 확정
- [ ] 저장소·패키지·도메인·AWS 리소스 이름 변경 (`lov3-*` → 별도 계획)
- [ ] (LOV3 18단계에서 옮김) 휴대폰 본인인증, Gmail SMTP → SES

## 진행 로그
- 2026-12-05 0단계 완료: 현재 구조 조사 → `docs/CURRENT_STRUCTURE.md`. 테스트 1/1·프론트 빌드 통과, 배포는 main 푸시만. 1:1 채팅·댓글 없음, 사진은 로컬 저장, 커밋된 비밀값 발견
- 2026-12-05 0단계 결정 반영: 긴급 정리(노출 버그·LiveKit 삭제·비밀값)를 1단계로 추가하고 이후 단계 번호를 하나씩 미룸. 채팅 처리 삭제, Flyway·S3 이전·birth_date·google_place_id·게시판 유지 반영
- 2026-12-05 1단계 노출 수정: `MemberPublicResDto`(비로그인)·`MemberProfileResDto`(로그인) 분리, 게시글·신청 응답에서 이메일·로그인 ID 제거, 비로그인은 사진·자기소개도 숨김. 프론트 `@id` 표시 제거. 테스트 4/4 통과
- 2026-12-05 1단계 LiveKit 삭제: 백엔드 Voice 컨트롤러·서비스·설정·의존성·Security 규칙, 프론트 VoiceChat 화면·라우트·메뉴·`livekit-client` 제거. 테스트 4/4 통과
- 2026-12-05 1단계 비밀값 정리: JWT secret 환경변수 전용(없거나 32바이트 미만이면 시작 실패), dev DB 비밀번호·compose root 비밀번호 환경변수화, deploy.yml에 `MYSQL_ROOT_PASSWORD` 추가, 테스트 전용 더미 secret, `docs/DEPLOY_ENV.md` 작성. 테스트 4/4 통과. 1단계 완료
- 2026-12-06 배포 수정: EC2 디스크 부족으로 백엔드 이미지 pull이 실패했는데 스크립트가 계속 진행해 예전 이미지로 재시작됨. 배포 스크립트에 `set -e`와 `docker image prune -f` 추가
- 2026-12-06 2단계 Flyway: `V1__baseline.sql`(운영 덤프 기준, FK 순서로 재정렬). 빈 MySQL 8.0에서 V1 실행 결과가 기존 스키마와 동일함을 확인, 로컬 DB는 BASELINE으로 기록. 로컬 MySQL은 9.7(운영 8.0)
- 2026-12-06 2단계 권한: `/admin/**` PATCH 규칙 추가, `GET /boards/my` 로그인 필수(비로그인 500 → 401). `SecurityAccessTest` 7개 추가, 테스트 11/11 통과
- 2026-12-06 2단계 오류 형식: `ErrorResDto`(error, message, method, uri)로 도메인 예외·Spring 기본 예외·500·401/403·로그인 실패 통일. 망가진/만료 토큰은 500 대신 401. `PlaceException` 상태 코드 무시 버그 수정. `ErrorResponseTest` 10개, 테스트 21/21 통과
- 2026-12-06 2단계 S3 모듈: AWS SDK v2(2.57.13) `S3Config`·`S3FileService`(업로드·서명 URL 1시간·삭제), 파일 시그니처로 jpg/png/webp 판별, 10MB 제한, 키 `{dev|prod}/{dir}/{UUID}.{ext}`. Spring Boot의 httpclient5 버전이 낮아 5.6.4/5.4.3으로 올림. 단위 7개 + 실제 S3 확인(dev/) 통과, 테스트 28/28
- 2026-12-06 2단계 사진 S3 전환(코드): DB에는 dev/·prod/ 없는 S3 키 저장, 응답은 서명 URL + 수정용 `placeImgKey`·`profileImgKey`, 새 사진은 업로드 키만 허용. 업로드 API S3로 교체, `V2__image_path_to_s3_key.sql`. 로컬 16개 dev/legacy/ 이전·누락 0. 한글 파일명 NFC/NFD 혼재 확인(바이트 그대로 키로 사용). V2·롤백 SQL 왕복 검증. 테스트 35/35 + S3 실제 2/2. 운영 이전은 `docs/DEPLOY_ENV.md` 6장 절차로 진행 예정
- 2026-12-06 2단계 업로드 보완: PNG 실패는 서버 재현 안 됨(9MB PNG 정상, 10MB 초과만 거부) → 프론트가 이유를 가려서 생긴 혼동. 10MB 제한은 S3FileService 400으로 일원화(Tomcat 413은 연결을 끊어 브라우저가 이유를 못 받음), multipart 11/12MB는 안전장치, Nginx 12M. HEIC 안내, 프론트 사전 검사·서버 메시지 표시·accept. 롤백 절차에 V2 기록 삭제 확인 추가. 테스트 39/39
- 2026-12-06 2단계 사진 S3 운영 반영: 백업(DB 덤프·볼륨 tar) → prod/legacy/ 업로드 → 한글 샘플 10개 NFC/NFD 보정 → missing=0 → 배포. V2 적용(images_left 0), 서명 URL 200, 권한 오류 없음, 화면·업로드(1MB 이상) 정상. 호스트 Nginx 12M 적용
- 2026-12-06 2단계 로컬 사진 경로 정리: `WebMvcConfig`(/images/** 매핑)·`file.upload-dir`·Security `/images/**` 허용·프론트 Nginx `/images/`·Vite 프록시 제거, compose에서 `upload-images` 마운트 제거(EC2 볼륨은 3단계에서 삭제), `static/images` git 추적 해제(로컬 파일 유지) + pom에서 빌드 제외(로컬 jar에 남아 /images/**로 제공되던 문제, jar 104→68MB). 테스트 40/40. 2-6 롤백 기간 종료
- 2026-12-06 2단계 완료: 운영 확인(백엔드 볼륨 연결 없음, /images/** 401, 사진 표시·업로드 정상), 2-6 롤백용 이미지 삭제(디스크 여유 12GB)
- 2026-12-06 3단계 시작 전 정리: EC2 upload-images 볼륨 삭제(사용자, 백업 tar 확인)
- 2026-12-06 3-1 이메일 인증: `V3__email_verification.sql`, 발송·확인 API(`/members/email-verifications`, `/verify`), 6자리·10분·SHA-256 해시 저장, 이메일 1분/24시간 5회, IP 1시간 10회/24시간 30회(내부망 IP면 건너뜀+경고), 틀린 코드 5회, 가입 여부 비노출. 운영 Gmail SMTP·dev 로그 출력, 진짜 IP는 X-Forwarded-For(native). 시도 횟수가 예외 롤백으로 저장 안 되던 문제 수정(noRollbackFor). 테스트 54/54
- 2026-12-06 3-1 보완: IP 발송 제한을 설정값(`email-verification.ip-hourly-limit`/`ip-daily-limit`)으로 분리, 기본 1시간 30회·24시간 100회(발표 때 같은 와이파이 고려). 호스트 Nginx X-Forwarded-For 이미 설정됨 확인. 테스트 55/55
- 2026-12-06 3-1 운영 확인: 실제 Gmail 발송·코드 확인 성공, request_ip가 사용자 공인 IP와 일치. 새 Gmail 계정이라 스팸함 분류 → 3-2에서 안내·메일 개선, 18단계(운영 준비)에 SES·SPF/DKIM/DMARC 추가
- 2026-12-06 3-2 가입 입력 확장: `V4`(birth_date, name unique, 가입 토큰 컬럼, member_agreement). 인증 성공 시 일회용 가입 토큰(해시 저장, 30분, 1회), 가입은 이메일+토큰. 닉네임 2~10자·중복 불가, 비밀번호 8~64자 영문+숫자(ASCII), 성별 남/여, 만 19세 이상, 약관 3종 v1 기록. 내 정보 수정에서 성별·생년월일·이메일 수정 불가, 비밀번호 변경은 현재 비밀번호 확인. 나이는 birth_date로 계산. 메일: 보낸 사람 LOV3, 텍스트+HTML. 가입 화면 재작성(인증·스팸함 안내·약관 요약). 탈퇴 시 약관 기록 먼저 삭제(FK). 테스트 69/69, 로컬 E2E(발송→확인→가입→로그인) 통과
- 2026-12-06 3-2 가입 화면 보완: 가입하기를 누르면 빠진 항목을 목록으로 안내(버튼 비활성 대신, 브라우저 기본 검사 끔), 왼쪽 문구 패널을 화면 높이로 고정(sticky)해 폼이 길어도 처음 화면에 보이게
- 2026-12-06 3-2 로컬 브라우저 확인(가입·로그인·비밀번호 변경) 완료, 운영 닉네임 중복 0 확인. 가입 화면 생년월일 최대값을 로컬 날짜로 계산(UTC 하루 어긋남, 2/29 → 2/28 서버와 동일)
- 2026-12-06 3-2 운영 반영 확인: V4 적용, 닉네임 unique·member_agreement 생성, 실제 메일 인증 → 가입 → 로그인, 보내는 사람 LOV3, 약관 3종 v1 기록, 기존 회원 로그인 정상
- 2026-12-06 3-3 생년월일 입력·회원 상태: `V5`(status, status_reason). JWTFilter가 요청마다 DB에서 회원 확인 → 정지·탈퇴·삭제면 401, 생년월일 미입력(관리자 제외)은 GET만 허용·쓰기 403. 생년월일 1회 입력 API(만 19세 미만 → SUSPENDED/UNDER_AGE). 정지 회원 로그인은 비밀번호가 맞을 때만 정지 안내(계정 잠금 검사가 비밀번호보다 먼저라 미사용). 관리자 PATCH(상태·이유, 생년월일, 성별, 만 19세 미만 자동 정지·해제 불가, 본인 정지 불가). 정지 회원 게시글 목록·검색·장소별 숨김, 상세·신청 404(없는 글도 400→404), 관리자는 보임. 프론트: 생년월일 입력 화면·라우트 차단, 관리자 정지/해제·수정, 로그인 화면이 서버 메시지 표시·401 이유 안내(로그인 요청 401 때 새로고침되던 문제 수정). 테스트 84/84(가짜 회원번호 토큰 테스트를 실제 회원으로 변경)
- 2026-12-07 3-3 로컬 확인(생년월일 입력, 정지/해제, 관리자 생년월일 수정 후 로그인) 완료. 수정: 만 19세 미만 저장 시 정지 안내가 바로 사라지던 문제(안내 → "확인" 때 로그아웃 + 로그인 화면에 안내), 저장 확인창은 "YYYY년 M월 D일" + 변경 불가만 안내(나이·정지 조건 비노출). 로드맵 12·16·18단계 메모 추가
- 2026-12-07 3-3 운영 반영 확인: V5 적용, 기존 회원 ACTIVE, 생년월일 입력 화면·정지/해제·정지 회원 글 숨김·정지 안내 정상
- 2026-12-07 3-4 탈퇴 익명화: `V6`(withdraw_date, blocked_email). 본인 탈퇴 `POST /members/my/withdraw`(비밀번호 재확인, 예전 DELETE 제거)·관리자 강제 탈퇴 공통 처리: 아이디·닉네임 withdrawn_<번호>(가입·닉네임에서 접두어 예약), 이메일 NULL(재가입 가능), 비밀번호 무작위, 프로필 정보 NULL, WITHDRAWN + 탈퇴 시각, 데이트 신청·인증 기록 삭제, 게시글·약관 기록 유지, S3 사진은 커밋 후 삭제(legacy/는 미사용 시만, 실패는 로그). 정지 상태 탈퇴는 이메일 해시를 차단 목록에 보관 → 코드 확인·가입 단계에서 "가입할 수 없는 이메일이에요". 탈퇴한 사람의 글: "탈퇴한 사용자" 표시, 신청 400. 테스트 95/95. 3단계 완료
- 2026-12-07 3-4 로컬 확인(탈퇴·재가입·관리자 목록) 완료. 수정: 생년월일 미입력 회원도 탈퇴 가능(JWTFilter 예외 + 생년월일 화면에 탈퇴), 탈퇴 시 게시글도 삭제(신청 → 게시글 순, SPEC 1-3 수정), 탈퇴한 사람 글 관련 처리 정리(withdrawn 플래그는 댓글용으로 유지). 로드맵 12·16단계 메모
- 2026-12-07 3-4 운영 반영 확인: V6 적용(withdraw_date, blocked_email), 탈퇴 후 로그인 불가, 게시글 삭제, 관리자 목록 탈퇴 표시, DB 익명화 정상. 3단계 운영 반영 완료
- 2026-12-07 4-1 활동 지역: `V7`(region 67개: 서울 25구, 인천 11군·구(2026-07 개편 기준), 경기 31시·군 / member_region, 회원 삭제 시 CASCADE). `GET /regions`, 가입 시 1~3개 필수, 내 정보 수정에서 변경(삭제 즉시 실행 후 추가로 같은 지역 재선택 unique 충돌 방지), 공개 응답에 지역 이름, 탈퇴 시 삭제. 지역 목록은 batch fetch(100)로 N+1 방지. 프론트 RegionSelector(가입·MyPage), MyPage 미설정 안내. 테스트 101/101
- 2026-12-07 4-1 보완: `V8` 인천 서구 → 서해구(V7은 그대로). 가입은 최소 항목(아이디·비밀번호·닉네임·이메일 인증·생년월일·약관)만, 성별·지역은 가입 후 온보딩으로 이동. 로그인·본인 응답에 `onboardingSteps`(BIRTH_DATE/GENDER/REGION, 관리자 제외, 로그인은 지역을 JOIN FETCH로 함께 조회), `PUT /members/my/gender`(남/여, 한 번만, 있으면 400), `PUT /members/my/regions`. 프론트 `/onboarding`(빠진 필수 단계만, 생년월일 화면 통합, 정지 안내·탈퇴 유지, 선택 단계 구조), 가입 성공 시 자동 로그인 → 온보딩(실패 시 로그인 화면 안내), MyPage 지역 안내 배너 제거. 결정 변경: 기존 회원 지역 "강제 안 함" → 온보딩 필수. 테스트 106/106
- 2026-12-07 4-1 가입 화면: 단계적으로 나타나는 폼(아이디·비밀번호·비밀번호 확인 → 닉네임 → 이메일 인증 → 생년월일 → 약관·가입하기), 새 칸 자동 포커스·slideUp(움직임 줄이기 설정 시 끔)·aria-live 안내, 비밀번호 규칙 실시간 표시, 비밀번호 확인(프론트만). 나타난 칸은 유지하고 앞 칸이 다시 조건을 못 맞추면 그 칸에 안내 + 가입하기 흐리게(누르면 빠진 항목 안내)
- 2026-12-07 4-1 운영 반영 확인: V7·V8 적용, 지역 서울 25·인천 11(서해구)·경기 31. EC2 메모리 1.9GB(가용 약 716MB) → 사용자가 2GB 스왑 추가. 사진 처리는 메모리 절약(줄여서 읽기 + 동시 처리 제한) 필요
- 2026-12-07 4-4 (1/4) 업로드 사진 처리: `ImageProcessor` — 헤더로 가로·세로 확인(10000px 초과 거부, 디코딩 전), 긴 변 2160px 이하로 줄여 읽기(subsampling), EXIF 회전 반영, 긴 변 1080px, JPEG 0.85 재저장(EXIF·GPS 제거), 동시 처리 2개(10초 대기 후 503). 업로드는 항상 .jpg + S3 메타데이터 `lov3-processed`. 라이브러리 thumbnailator 0.4.21, TwelveMonkeys imageio-webp·jpeg 3.15.3, metadata-extractor 2.22.0. 테스트 이미지(EXIF·GPS·회전 JPEG, WebP)는 Pillow로 생성. 테스트 114/114 + S3 실제 2/2
- 2026-12-07 4-4 (2/4) 회원 사진·장소 사진 흐름: `V9` member_photo(기존 profile_img → 대표 사진으로 이동, 회원 삭제 시 CASCADE). 업로드는 `tmp/{회원번호}/{UUID}.jpg`, `PUT /members/my/photos`(최대 6장, 순서=표시 순서, 내 임시 키·내 기존 키만, 모든 키 검사 후 복사 → 실패 시 아무것도 안 바뀜), 장소 등록·수정도 내 임시 키만 → place/. 빠진 사진·임시 원본·교체된 장소 사진은 커밋 후 삭제(legacy/는 회원 사진·장소 어디서도 안 쓸 때만, `ImageReferenceChecker`). 커밋 후 삭제는 `S3FileService.deleteAfterCommit`으로 통합. 응답: 대표 사진 + 사진 목록(로그인 사용자·본인만). 탈퇴 시 사진 전부 삭제. 테스트 121/121
- 2026-12-07 4-4 (3/4) 기존 사진 재처리·정리: `POST /admin/images/reprocess?dryRun=`(관리자 전용, 기본 dryRun=true) — DB가 참조하는 키를 같은 키에 처리본으로 덮어씀, `lov3-processed` 표시가 있으면 건너뜀, 한 장 실패해도 계속. 사진 저장·장소 사진 중 롤백되면 복사본 삭제(afterCompletion). 로컬에서 dev/ 실제 S3로 17장 처리(15초) → 재실행 시 전부 건너뜀, 결과 1080px·EXIF 0 확인. 문서: 수명 주기(AWS_S3_SETUP ⑦), DEPLOY_ENV 14장(백업 → 재처리 → 확인 → 백업·tgz·S3 백업 정리 → CloudShell 대조 삭제). 테스트 126/126
- 2026-12-07 4-4 (4/4) 프로필 화면 개편: `PUT /members/my` 보낸 항목만 수정(null=유지, 자기소개 ""=비움·300자 검사, 닉네임은 보낸 경우만 검사). 공통 `ProfileCard`·`ProfileModal`(게시글 작성자·신청자·내 미리보기, 4:5 잘라 표시, 아래 사진 누르면 위 사진 변경, 비로그인은 로그인 안내), 내 정보: 대표 사진(보기 전용) + "다른 사람에게 보이는 모습", `PhotoGrid` 6칸(누를 때마다 저장, 삭제 확인창, 저장 중 버튼 잠금, 여러 장 선택 → 하나씩 업로드 후 한 번 저장, 일부 실패 시 "N장 중 M장 실패"), 카드별 톱니 수정(계정·공개 프로필·소개, 연락처는 4-3 자리). 사진 검사 `utils/imageFile.js`로 분리. DEPLOY_ENV 14-0(4-4 전체 순서). 테스트 131/131, 프론트 빌드 통과. "프로필 항목 확장"은 4-2에서 체크
- 2026-12-07 4-4 운영 반영 확인: 배포 전 수명 주기 규칙 2개(prod/tmp/·dev/tmp/ 1일)·DB 덤프. 배포 후 V9 적용(profile_img 수 = member_photo 수), JAVA_TOOL_OPTIONS -Xmx512m 확인, 사이트 사진 기능 정상. 재처리 total 22 / processed 19 / skipped 3(배포 후 올린 profile/) / failed 0, 재확인 processed 0, 샘플 EXIF 0·lov3-processed 1. 정리: 재처리 원본 백업 22장, 2-6 백업(EC2 upload-images.tgz·jpa-full.sql.gz·fix/ 원본 10장, S3 prod/backup/20261206-1013/), pre44 덤프 삭제. CloudShell 대조로 안 쓰는 객체 13개 삭제(2-6 NFD 중복 샘플 10 + DB 미참조 3), DB 키 22개 모두 S3 존재. 4-4 완료
- 2026-12-07 4-2 프로필 항목 확장: `V10` member.headline(40, 공개)·wanted_date(200, 본인만)·introduce 300→500, taste_tag(18개 시드, 삭제 대신 숨김)·member_taste_tag(최대 5개, CASCADE). `PUT /members/my` 보낸 항목만(한 줄 메시지·원하는 데이트 추가), `PUT /members/my/tags`(보낸 목록으로 교체, 숨긴 태그 연결은 유지), `GET /tags`, 관리자 `/admin/tags`(추가·이름 변경·숨김·순서 변경). 공개 범위: 한 줄 메시지 공개, 태그·자기소개 로그인 사용자, 원하는 데이트 본인. `ContactPatternChecker`(전화번호, 메신저·http 링크, @아이디, 키워드+구분자+아이디 — 키워드만은 통과)를 닉네임(가입·변경)·한 줄 메시지·자기소개·원하는 데이트에 적용. 탈퇴 시 새 항목·태그 삭제. 화면: MyPage "내 프로필" 탭 기본·맨 앞, "프로필 미리보기", 소개·취향 태그·원하는 데이트 카드, 공개 프로필 카드 안내를 "모두에게 보여요"로 정정, 온보딩 선택 단계(한 줄 메시지 → 태그 → 사진), 관리자 태그 관리. DEPLOY_ENV 15장. 테스트 187/187
- 2026-12-07 4-2 연락처 검사 보완: 이메일 주소 차단, http 없이 쓴 도메인(open/pf/qr.kakao.com, kakao.me, instagram.com, instagr.am, ig.me, linktr.ee) 차단(도메인 뒤에 글자가 붙으면 제외), 키워드 규칙 분리(":"·"아이디" 뒤는 그대로, 공백 뒤는 아이디에 숫자·_·가운데 . 이 있을 때만 → "인스타 ootd 사진" 통과). 거부 메시지에 걸린 부분 표시("연락처로 보이는 부분이 있어요: '카톡 abc123'", `ContactPatternChecker.rejectMessage`, 7장 AI 검사도 같은 형식). 테스트 209/209
- 2026-12-07 4-2 운영 반영 확인: V10 적용(태그 18, introduce 500·headline 40·wanted_date 200), `/tags` 정상, 사이트 확인(내 프로필 탭 기본, 카드 저장, 연락처 거부 메시지·오탐 통과, 비로그인 공개 범위, 관리자 태그 관리, 온보딩 선택 단계)
- 2026-12-07 4-3 연락처: `V11` member_contact(회원과 1:1, CASCADE) — kakao_id·instagram_id는 AES-256-GCM 암호문(`v1:` + base64(IV+암호문), 값마다 IV, JPA `ContactEncryptConverter`), reveal_type(KAKAO/INSTAGRAM). 키 `contact.encryption-key`: dev는 application-dev.properties 고정 테스트 키, 운영은 `CONTACT_ENCRYPTION_KEY`(없거나 32바이트 아니면 시작 실패, deploy.yml·compose에 전달 추가). `GET/PUT /members/my/contact`(본인만, 보낸 항목만·"" 지움, 둘 다 지우면 행 삭제, 하나만 있으면 그쪽이 공개 연락처, 둘 다면 선택 필수·기존 선택 유지). 형식: 카카오톡 영문·숫자·._- 4~20, 인스타 @ 제거·._ 1~30·마침표 규칙, 둘 다 소문자 저장(카카오 공식 문서엔 대소문자 규칙 없음, 비공식 자료는 소문자). 연락처 칸엔 ContactPatternChecker 미적용, 오류 메시지에 입력값 미포함. 회원·관리자·게시글 응답에 연락처 없음(관리자 열람 불가, 8장에서 열람 기록 방식 결정). 탈퇴 시 삭제. 화면: 연락처 카드(인스타 안내, 공개할 연락처 선택). DEPLOY_ENV 16장(Secret 먼저 → 머지). 테스트 225/225
- 2026-12-07 4-3 운영 반영 확인: Secret 추가 후 배포, V11 적용·Started, 컨테이너 키 설정됨, 연락처 저장 후 DB에 `v1:` 암호문 확인
- 2026-12-07 4단계 마무리: 운영에서 연락처 키가 dev 고정 키면 시작 실패(`ContactCipher.DEV_ONLY_KEY`, dev 설정 키와 같은지 테스트). `V12` member.profile_img 삭제(엔티티 필드·탈퇴 처리·테스트에서 제거, 응답의 profileImg는 대표 사진 URL로 유지). DEPLOY_ENV 17장. 테스트 227/227. 4단계 완료
- 2026-12-07 4단계 운영 확인: V12 적용·Started, dev 고정 키 로그 없음, profile_img 컬럼 0, member_photo 수 그대로, 사이트 사진(대표·작성자·신청 목록) 정상
- 2026-12-07 5단계 본인확인 배지: `V13` identity_verification(REQUESTED → SUBMITTED → APPROVED/REJECTED, EXPIRED/CANCELED, 처리 관리자·시각 기록, 셀카 키는 처리 후 비움) + member.verified_date·verified_photo_keys. 포즈 8가지(좌우 구분 없음) 30분 유효, 하루 3번. 셀카 `verify/{회원번호}/`(4-4 사진 처리 거침), 관리자에게만 10분 서명 URL, 승인·거절·만료·취소 시 커밋 후 삭제. 승인 시 대표 사진이 셀카 올릴 때와 같은지 확인. 대표 사진 변경: 승인 때 사진이면 배지 유지, 새 사진이면 해제, 검수 중 신청은 취소. `@EnableScheduling` + 매일 4시 만료(포즈 30분·검수 7일). 탈퇴 시 진행 중 신청 취소·배지 해제. 배지는 공개 DTO `verified`(비로그인 포함). 화면: 프로필 배지, 본인확인 카드(전면 카메라), 대표 사진 변경 확인창, 관리자 검수(셀카·프로필 사진 나란히, 거절 사유). S3 수명 주기 `verify/` 8일(AWS_S3_SETUP ⑧). 테스트 238/238
- 2026-12-07 5단계 배지 모양: 텍스트 대신 SVG 아이콘 `VerifiedBadge`(LOV3 메인 색 --black 원 + 흰색 체크, size prop, title·aria-label "본인확인 완료"). 프로필 상단 22px, 작성자·신청자 창·미리보기 18px. 9단계에 본인확인 AI 1차 선별 메모 추가
- 2026-12-07 5단계 운영 확인: V13 적용, 신청 → 셀카 → 승인 → 배지, 대표 사진 규칙, 셀카 삭제 정상
- 2026-12-07 5단계 정책 변경(대표 사진): 새 사진이 대표가 되어도 배지 유지, `V14` photo_change_review(PENDING → APPROVED/REJECTED, CANCELED)로 관리자 확인 — 같은 사람이면 새 키를 verified_photo_keys에 추가, 다른 사람이면 배지 해제 + 사유(본인확인 카드 `revokedReason`, 그 뒤 새 신청이 없을 때만). 확인 중 `photoReviewPending` 안내, 배지 표시 유지. 대표 사진이 다시 바뀌면 이전 확인 취소, 사진 전부 삭제 시 대기열 없음, 탈퇴 시 취소. 관리자 화면에는 지금도 남아 있는 승인 사진만(없으면 "비교할 사진 없음"). 배지 해제 경고창 제거(검수 중 신청 취소 경고는 유지). `/admin/photo-reviews`. 테스트 241/241
- 2026-12-07 5단계 사진 변경 확인 운영 확인: V14 적용(첫 배포는 Actions의 Maven 다운로드 네트워크 오류로 빌드 전 실패 → 재실행 성공), 경고 없이 저장·배지 유지·대기열, 같은 사람 유지, 배지 해제 + 사유 정상. 5단계 완료
- 2026-12-07 6단계 AI 호출 기반: 개인 계정·서울·global 추론 프로필로 변경(학교 계정 제외), CLAUDE.md 반영. Lambda `lov3_ai`(task 구분, ping은 Bedrock 미호출, 로그에 글·출력 없음, Python 테스트 6/6). Spring `AiClient`+`AiConfig`(apache-client 연결 2초·35초, 재시도 없음, 함수 이름만 설정: dev `lov3-ai-dev`, prod `${AI_LAMBDA_FUNCTION:lov3-ai-prod}`), `AiUsageLimiter`(V15, 별도 트랜잭션·조건부 UPDATE, 실패해도 차감), `AiUnavailableException`(503/429 안내), `/admin/ai/ping`. 모델: 목표 Haiku 5.5(계정 단위 403, 지원 케이스) / 현재 Haiku 4.5 `global.anthropic.claude-haiku-4-5-20251001-v1:0`. 문서 AWS_AI_SETUP·DEPLOY_ENV 19장. 테스트 250/250
- 2026-12-07 6단계 리뷰 반영: Lambda의 Bedrock 클라이언트 재시도 제거(`total_max_attempts=1`. botocore `max_attempts`는 재시도 횟수라 1이어도 총 2번 → 25초 대기 두 번이면 Lambda 30초에 먼저 걸림), 연결 3초 + 응답 25초 < 30초를 테스트로 확인(Python 7/7). AWS_AI_SETUP ⑤에 로컬 관리자 토큰 받는 명령 추가
- 2026-12-07 AWS_AI_SETUP ② 수정: Condition `StringLike` → `ArnLike`(bedrock:InferenceProfileArn은 ARN 연산자, 정책 편집기 경고), `<계정ID>` 바꿀 곳 3곳(Condition 포함)
- 2026-12-07 6단계 콘솔 설정·로컬 연결 확인 완료(사용자): 장소 추출 실측 700/120 토큰, 약 2초, Haiku 4.5 약 $0.0013. Lambda `ClientError` 로그에 `awsMessage`(최대 400자, 응답에는 안 넣음) 추가 + 테스트(Python 8/8). 모델 응답 코드블록 처리는 7단계 parse 이식 때. AWS_AI_SETUP: Python 3.15, 첫 호출 문제 해결 순서(정책 반영 지연, 사용 사례 FTU CloudShell 제출, Marketplace 임시 정책 → 구독 → 제거), ⑤ zsh `read`, ⑧ 실측
- 2026-12-07 6단계 운영 확인: main 배포, V15 적용, EC2 `/admin/ai/ping` ok(`lov3-ai-prod`, Haiku 4.5, 1169ms 콜드 스타트 포함), Lambda 콘솔 코드 dev·prod 저장소 최신으로 재배포 후 `place` 테스트 200. Haiku 5.5는 지원 케이스 대기(FTU 제출 후에도 403) → 풀리면 AWS_AI_SETUP ⑦. 6단계 완료(5.5 전환만 남음)
- 2026-12-07 7단계 결정: place_name은 관리자가 확인한 이름(NOT NULL 유지, Google 이름 저장 안 함), V16 컬럼 `google_place_id`·`region_id`·`place_category`·`member_no`·`reg_date`, Google 하루 한도 Text Search 150 / Details 300(`ai_daily_usage`에 따로, AI 전체 한도와 별개, Details 소진 시 저장된 이름 + place_id 지도 링크), 장소 추출 전체 50 유지, Google 키 운영(Elastic IP 제한)·로컬 2개, 7-4는 Details Essentials만(사진·지도 임베드는 8단계), 장소 목록 기본은 내 활동 지역
- 2026-12-07 7-1 lab 이식: core 14개(패키지만 변경, QueryBuilder에 최대 개수 인자), PlaceResolver(검색어 2개 설정, 로그에 검색어 없음), LambdaPlaceExtractor(코드블록 처리), GooglePlaceSearchClient(RestClient, 연결 2초·응답 5초), GOOGLE_PLACES_SETUP 문서. 새 테스트 22개
- 2026-12-07 7-2 V16·관리자 장소 API·Google 하루 한도·Details 클라이언트·배포 연결. 발견: Google 주소는 도로명이라 동 이름이 없어 지역 점수가 0이 됨 → `RegionAliases` 별칭에 구 이름 추가("성수" → 성동구 등). 또 `AiUsageLimiter` 전체 합계가 같은 표의 GOOGLE_* 키까지 더하던 것을 AI 기능만 합산하도록 수정. 문서: GOOGLE_PLACES_SETUP 필드별 등급 표·지도 링크 형식, DEPLOY_ENV 20장
- 2026-12-08 Google 콘솔 설정 완료(사용자): 키 2개, 할당량(SearchTextRequest 200/일·30/분, GetPlaceRequest 400/일·60/분, Autocomplete·Nearby·PhotoMedia 하루 0~1), 예산 알림, 로컬 키 무료 확인 성공, GitHub Secret `GOOGLE_PLACES_API_KEY`(운영 키). GOOGLE_PLACES_SETUP ⑤를 실제 항목 이름으로 수정
- 2026-12-08 7-2 로컬 확인(실제 Google·Lambda): "성수동 카페 어니언 … 서울숲 … 을지로 노가리골목" → 3곳 모두 1위 정답, 약 4초, Text Search 6회. 어니언 HIGH(0.98, 2위 안국점 0.70, 구 별칭 효과), 서울숲 MEDIUM(서울숲 1.0 vs 서울숲공원 0.94, Google에 사실상 같은 곳 2개), 노가리골목 MEDIUM(0.72, 후보 1개). 지역·카테고리 추천 정상
- 2026-12-08 7-3 관리자 장소 추출 화면. 출처 표시는 Places 정책대로 "Google Maps" 텍스트(번역·변경 금지, `translate="no"`, 12px #5E5E5E) → 공용 `GoogleMapsAttribution`(7-4 장소 탭에서도 사용)
- 2026-12-08 7-3 로컬 확인 후 수정: ① 후보를 바꾸면 지역·카테고리를 새 후보 추천값으로(관리자가 직접 바꾼 칸은 유지하고 "추천값으로" 버튼), 공개 장소 확인은 다시 받음 ② 직접 추가 여러 번 → 카드마다 폼(항목·선택·검색 상태를 카드 하나에 묶고 고유 id로 관리. 가짜 API로 재현했을 때는 그대로 나오지 않았고, 카드 안에 열려 있던 검색칸에서 검색해 앞 카드의 선택이 바뀐 것으로 추정) ③ 직접 검색 패널을 버튼 바로 아래로, 고르면 카드 맨 위에 추가 + 스크롤, 기존 선택 유지 ④ 확정 폼에 "Google 이름"·주소·지도 링크를 참고용으로(저장·복사 없음) ⑤ 관리자 페이지 탭(회원 관리 / AI 장소 추출 / 장소 관리 / 본인확인 검수 / 사진 변경 확인 / 취향 태그, `?tab=`, 대기 건수 배지, `TABS` 배열에 한 줄로 추가). 장소 등록·수정·삭제는 장소 탭 페이지에서 관리자 "장소 관리" 탭으로 옮김(장소 탭에는 관리자용 링크만)
- 2026-12-08 7-3 재확인 정상. 확정 성공 시 "n곳 추가했어요 (새로 등록 a곳 / 이미 있던 장소 b곳) · 장소 탭에서 보기" 안내(닫기 전까지) + AI 장소 추출 탭 초기화(글·카드·직접 검색 패널), 실패 시(서버는 하나라도 틀리면 전부 저장 안 함) 카드 유지 + 이유를 버튼 옆에 표시, 상태줄 사용량 새로 고침. 로드맵에 7-4 결정 항목(상세 Google 이름 Pro 조회 여부)·7-5(링크로 장소 추출) 추가
- 2026-12-08 7단계(7-1~7-3) 운영 확인: 배포 전 DB 덤프, V16 적용, 키 주입·google-status configured, EC2 google-search 성공(Elastic IP 제한 정상), 관리자 탭·AI 장소 추출·확정·장소 관리·본인확인·사진 변경·취향 태그 정상 (DEPLOY_ENV 20-2)
- 2026-12-08 7-4 결정: 상세 Google 이름 안 보여줌(Essentials만), Google 정보는 로그인 회원만, 탭 메모리 10분 재사용, 확정 폼 설명, 장소 관리 지역·카테고리, 목록 최근 등록순. 추가: 회원별 Details 상한 50 → 새 표 `member_daily_usage`(V17, ai_daily_usage에 회원 키를 넣으면 관리자 AI 상태 사용량에 섞이므로)
- 2026-12-08 7-4 구현: `GET /places?regionIds&category`, `GET /places/{id}/google`(로그인, 회원 상한 → 전체 한도 → Details, 못 가져오면 200 + available:false), 장소 탭·상세 페이지, 확정 설명, 장소 관리 지역·카테고리. 기존 `/boards?placeId=` 링크 유지
- 2026-12-08 7-4 운영 확인: V17 적용, 장소 탭 필터·Google 장소 상세(로그인/비로그인)·수동 장소 상세·확정 설명 정상. 기존 장소는 지역 없음(관리자가 지정 예정) (DEPLOY_ENV 21-2)
- 2026-12-08 7-4 보완: Maps Embed는 공식 문서상 무료·한도 없음 → 비로그인도 지도 표시(주소 글자는 로그인 회원만). 카카오 `map.kakao.com/link/search/검색어`는 공식 지도 URL(PC·모바일 웹으로 연결, 앱 자동 실행은 문서에 없음), 네이버 `map.naver.com/p/search/검색어`는 공식 문서 없는 웹 주소 형식. 지역: 드롭다운에 서울·경기·인천만 보였던 건 V7 데이터가 수도권 67곳뿐이라서(목록이 잘린 것 아님). V18로 비수도권 시/도 14줄(강원·전북·제주는 특별자치도), 시/도 버튼 줄바꿈·짧은 이름
- 2026-12-08 7-4 보완 로컬 확인 후 수정: 상세 Embed 지도는 숨김(`SHOW_EMBED_MAP = false`, 코드·키 연결·문서 유지, 8단계에서 다시 결정). 위치 상자를 메인으로: 주소 크게(로그인 회원, 바로 아래 "Google Maps" 출처), 비로그인 안내, Google·네이버·카카오 지도 큰 글자 버튼(새 탭, 넓은 화면 가로·모바일 세로, 로고 없음). 수동 장소는 Google 공식 Maps URLs 이름 검색(`/maps/search/?api=1&query=`) + 네이버·카카오
- 2026-12-08 **방향 전환: LOV3 → UNIV3(대학생 커뮤니티)**. 태그 `lov3-final-before-univ3`(9926922). SPEC을 UNIV3 기준으로 다시 씀(유지: 회원·프로필·본인확인·연락처·AI 기반·관리자 장소, 삭제: 코스·데이트 신청·장소 탭·활동 지역, 새로: 학교 인증·시간표·학점 계산기·게시판 개편·과팅/학팅·홈·설정), 로드맵 U1~U8(MVP 🎯), `UNIV3_U1_CLEANUP.md`(지울 테이블·API·화면, V19~V22, 백업·되돌리기), CLAUDE.md 갱신. 코드 수정 없음. 7-4 보완 커밋은 main 미배포(U1과 함께)
