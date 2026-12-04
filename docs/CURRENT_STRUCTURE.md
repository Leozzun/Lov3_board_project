# LOV3 현재 코드 구조 (로드맵 0단계 결과)

조사일: 2026-12-05 / 브랜치: `feature/ai-course` / 기준 커밋: `13c4098`
코드 수정 없이 읽기만 해서 정리함.

---

## 1. 폴더 구조와 빌드

### 백엔드
- 빌드: **Maven** (`mvnw`), Spring Boot 3.3.0, Java 21
- 의존성: web, data-jpa, security, jjwt 0.12.3, mysql-connector-j, lombok, gson, livekit-server 0.12.1, devtools, test, security-test
- 루트 패키지: `web.mvc`

```
src/main/java/web/mvc/
├─ Lov3BoardProjectApplication.java
├─ advice/        GlobalExceptionAdvice
├─ config/        SecurityConfig, WebMvcConfig
├─ controller/    Admin, Board, DateRequest, FileUpload, Member, Place, Voice
├─ domain/        Board, DateRequest, Member, Place          (엔티티)
├─ dto/<도메인>/  XxxReqDto, XxxResDto                       (board, dateRequest, member, place)
├─ exception/     BoardException, DateRequestException, MemberException, PlaceException
├─ jwt/           JWTFilter, JWTUtil, LoginFilter
├─ repository/    Board, DateRequest, Member, Place Repository
├─ security/      CustomMemberDetails, CustomMemberDetailsService
└─ service/       XxxService(인터페이스) + impl/XxxServiceImpl, LiveKitService(구현 클래스만)
src/main/resources/
├─ application.properties        (공통, 기본 프로필 dev)
├─ application-dev.properties    (로컬 MySQL)
├─ application-prod.properties   (환경변수)
└─ static/images/                (업로드·샘플 이미지, git에 포함됨)
src/test/java/web/mvc/Lov3BoardProjectApplicationTests.java  (contextLoads 1개)
```

### 프론트엔드 (`frontend/`)
- React 18 + Vite 5, react-router-dom 6, axios, livekit-client
- `src/api/axios.js`: 모든 API 함수 모음. `baseURL: '/api'`, localStorage의 토큰을 `Authorization: Bearer`로 자동 첨부, 401이면 로그아웃 후 `/login`
- `src/contexts/AuthContext.jsx`: 로그인 상태(member, isAdmin)
- 페이지: Home, Login, Register, Places, Boards, BoardDetail, MyPage, Admin(관리자), VoiceChat(관리자)
- 라우트 보호: `PrivateRoute`(로그인), `AdminRoute`(`role === 'ROLE_ADMIN'`)

### 경로 규칙 (중요)
- **백엔드 URL에는 `/api`가 없음.** 프론트는 `/api/...`로 호출하고, Vite 프록시(개발)와 프론트 컨테이너 Nginx(운영)가 `/api`를 떼고 `backend:8087`로 넘김.
- 따라서 로드맵 1단계의 "관리자 API 경로 `/api/admin/**`"는 백엔드 기준으로 **`/admin/**`**가 됨 (이미 존재, ADMIN 전용).

### 네이밍 규칙 (새 테이블·컬럼 제안 시 따를 것)
| 대상 | 규칙 | 예 |
|---|---|---|
| 테이블 | snake_case 단수 | `member`, `board`, `date_request` |
| PK | `<엔티티>_id` (회원만 `member_no`) | `board_id`, `request_id`, `place_id` |
| FK | 참조 PK 이름 그대로, 역할이 있으면 `<역할>_no` | `member_no`, `place_id`, `sender_no` |
| 시각 | `reg_date`(@CreationTimestamp), `update_date`(@UpdateTimestamp) | |
| 상태값 | **enum 아님, `String` 컬럼**(length 20) | `status = "PENDING"` |
| 엔티티 | `@Getter @Setter @NoArgsConstructor`, LAZY ManyToOne | |
| DTO | `dto/<도메인>/XxxReqDto`, `XxxResDto(엔티티)` 생성자 변환 | |
| 서비스 | 인터페이스 + `impl/XxxServiceImpl`, 클래스 레벨 `@Transactional` | |
| 예외 | 도메인별 `XxxException(message[, HttpStatus])` | |

### DB 스키마 관리
- `spring.jpa.hibernate.ddl-auto=none` (dev, prod 모두). 저장소 안에 `.sql`·Flyway·Liquibase **없음** → 지금 스키마는 DB에 손으로 만들어져 있는 것으로 보임.
- 새 테이블을 추가할 때 스키마를 어떻게 반영할지(수동 SQL 파일 / Flyway 도입 / dev만 `update`) 결정이 필요함.

---

## 2. 엔티티 4개

| 엔티티 | 테이블 | 컬럼 |
|---|---|---|
| `Member` | `member` | `member_no` PK, `id`(로그인 ID, unique, 30), `pwd`(BCrypt), `name`(20), `email`(unique, null 가능, 50), `role`(`ROLE_USER`/`ROLE_ADMIN`), `profile_img`(URL 1개), `gender`(`MALE`/`FEMALE`/`OTHER`, null 가능), `age`(Integer, 직접 입력), `introduce`(300), `reg_date` |
| `Place` | `place` | `place_id` PK, `place_name`(100), `place_img`(URL), `place_info`(500) |
| `Board` | `board` | `board_id` PK, `title`(100), `content`(2000), `view_count`, `member_no` FK, `place_id` FK(필수), `reg_date`, `update_date` |
| `DateRequest` | `date_request` | `request_id` PK, `message`(500), `status`(`PENDING`/`ACCEPTED`/`REJECTED`), `board_id` FK, `sender_no` FK, `reg_date`, `update_date` |

관계: `Board → Member`, `Board → Place`, `DateRequest → Board`, `DateRequest → Member(sender)`. 양방향 매핑 없음.

---

## 3. API 목록 (컨트롤러 31개 + 로그인 필터 1개)

| # | 메서드 | 경로 | 권한 | 설명 |
|---|---|---|---|---|
| - | POST | `/login` | 누구나 | `LoginFilter`. form(username, password) → 헤더 `Authorization: Bearer`, body에 memberNo/id/name/role |
| 1 | POST | `/members` | 누구나 | 회원가입 (id, pwd, name, email) |
| 2 | GET | `/members/check?id=` | 누구나 | ID 중복 확인 (true=사용 가능) |
| 3 | GET | `/members/my` | 로그인 | 내 정보 |
| 4 | PUT | `/members/my` | 로그인 | 내 정보 수정 (name, email, profileImg, gender, age, introduce) |
| 5 | DELETE | `/members/my` | 로그인 | 탈퇴 (신청 → 게시글 → 회원 순 하드 삭제) |
| 6 | GET | `/admin/members` | ADMIN | 전체 회원 |
| 7 | DELETE | `/admin/members/{memberNo}` | ADMIN | 강제 탈퇴 |
| 8 | GET | `/places` | 누구나 | 장소 전체 |
| 9 | GET | `/places/search?keyword=` | 누구나 | 장소명 검색 |
| 10 | GET | `/places/{placeId}` | 누구나 | 장소 상세 |
| 11 | POST | `/places` | ADMIN | 장소 등록 |
| 12 | PUT | `/places/{placeId}` | ADMIN | 장소 수정 |
| 13 | DELETE | `/places/{placeId}` | ADMIN | 장소 삭제 |
| 14 | GET | `/boards?page&size` | 누구나 | 게시글 목록(페이징, 최신순) |
| 15 | GET | `/boards/{boardId}` | 누구나 | 게시글 상세(조회수 +1) |
| 16 | GET | `/boards/my` | 로그인* | 내 게시글 |
| 17 | GET | `/boards/search?keyword=` | 누구나 | 제목·내용 검색 |
| 18 | GET | `/boards/place/{placeId}` | 누구나 | 장소별 게시글 |
| 19 | POST | `/boards` | 로그인 | 게시글 작성 (placeId 필수) |
| 20 | PUT | `/boards/{boardId}` | 로그인 | 본인 글 수정 |
| 21 | DELETE | `/boards/{boardId}` | 로그인 | 본인 또는 ADMIN 삭제 |
| 22 | POST | `/boards/{boardId}/date-requests` | 로그인 | 게시글 작성자에게 데이트 신청 |
| 23 | GET | `/boards/{boardId}/date-requests` | 로그인 | 내 게시글에 온 신청 |
| 24 | GET | `/date-requests/received` | 로그인 | 받은 신청 전체 |
| 25 | GET | `/date-requests/sent` | 로그인 | 보낸 신청 전체 |
| 26 | PUT | `/date-requests/{requestId}/accept` | 로그인 | 수락 (게시글 작성자만) |
| 27 | PUT | `/date-requests/{requestId}/reject` | 로그인 | 거절 (게시글 작성자만) |
| 28 | DELETE | `/date-requests/{requestId}` | 로그인 | 신청 취소 (보낸 사람만, 하드 삭제) |
| 29 | POST | `/admin/upload/image` | ADMIN | 이미지 업로드(장소 사진) |
| 30 | POST | `/upload/image` | 로그인 | 이미지 업로드(프로필 등) |
| 31 | GET | `/voice/token?roomName&userName` | ADMIN | LiveKit 토큰 (손대지 않음) |

\* `/boards/my`는 `GET /boards/**` permitAll에 걸려서 Security상으론 누구나 접근 가능. 토큰 없이 호출하면 `memberDetails`가 null이라 500이 날 수 있음.

---

## 4. 인증·권한

- **로그인**: `POST /login` → `LoginFilter`가 `CustomMemberDetailsService.loadUserByUsername(id)`로 회원 조회 → BCrypt 비교 → JWT 발급.
- **JWT**: HS256, 만료 1시간, claims = `sub`(name), `memberNo`, `id`, `role`. Refresh 토큰 없음. 비밀키는 `spring.jwt.secret`.
- **요청 검증**: `JWTFilter`가 토큰에서 정보를 꺼내 `Member`를 만들어 SecurityContext에 넣음 (DB 조회 안 함 → 권한 변경은 재로그인 후 반영).
  - 만료 토큰 → 본문 없이 401. 서명이 틀린 토큰은 예외 처리 없음(500 가능성).
- **권한**: `ROLE_USER` / `ROLE_ADMIN` 존재. `SecurityConfig`에서 URL별 `hasRole("ADMIN")`. `@PreAuthorize`는 쓰지 않음.
  - `/admin/**`는 메서드별로 따로 등록 (주석: Spring Security 6 MvcRequestMatcher 버그 우회). PATCH는 등록 안 됨 → `anyRequest().authenticated()`로 떨어짐(일반 사용자도 통과). `/admin/**`에 PATCH API를 만들 때 주의.
- 401/403 응답: `{"error","message","method","uri"}` JSON.
- 관리자 계정 생성 API는 없음 (가입은 항상 `ROLE_USER`) → DB에서 직접 바꾼 것으로 보임.
- CORS: 모든 origin 허용(`*` 패턴 + credentials).

---

## 5. 프로필·개인 신청·채팅

### 프로필
- `Member`에 직접 들어 있음: `profile_img`(1장 URL), `gender`, `age`(나이 직접 입력, 생년월일 없음), `introduce`(300자). 닉네임 필드 따로 없음(`name` 사용).
- 수정은 `PUT /members/my` 하나로 전부 덮어씀(성별·나이도 사용자가 바꿀 수 있음).
- **응답 DTO가 하나뿐**(`MemberResDto`): email, gender, age, introduce, role, 로그인 id까지 담김. 게시글 목록(`GET /boards`, 비로그인 허용)에도 작성자로 이 DTO가 그대로 나감 → **비로그인 사용자에게 이메일·자기소개가 노출됨.** (SPEC 2의 공개 범위·DTO 분리에서 해결 대상)

### 개인 데이트 신청
- **사람에게 직접 신청하는 구조가 아니라 "게시글"에 신청하는 구조.** 받는 사람 = 그 게시글 작성자.
- 상태: `PENDING` → `ACCEPTED` / `REJECTED` (String). 취소는 상태가 아니라 행 삭제.
- 수락 후 추가 동작 없음(연락처 공개·채팅 연결 없음). 프론트 MyPage에서 상태 뱃지만 표시.
- 중복 신청 방지, 이미 처리된 신청 재처리 방지 로직 없음.

### 1:1 채팅
- **없음.** 백엔드·프론트 모두 1:1 채팅 코드 없음.
- "채팅"이라는 이름은 관리자 전용 LiveKit **음성채팅**(`/voice`, `VoiceChat.jsx`)뿐 → CLAUDE.md 지시대로 손대지 않음.
- → 로드맵 10단계 "기존 1:1 채팅 처리"는 할 일이 없음.

### 댓글
- **없음.** 테이블 4개 중 댓글 테이블이 없고 API·화면도 없음. (CLAUDE.md의 "글·댓글"과 다름)

---

## 6. 사진 저장 방식

- **로컬 파일 시스템.** S3 아님.
  - dev: `./src/main/resources/static/images` (그래서 업로드한 파일이 git에 들어가 있음)
  - prod: 컨테이너 `/app/images` → Docker 볼륨 `upload-images`
- 저장 이름: `System.currentTimeMillis() + 확장자`, 응답 `{"imageUrl": "/images/<파일명>"}`
- 서빙: `WebMvcConfig`가 `/images/**`를 업로드 폴더 + `classpath:/static/images/`에 매핑, `permitAll`
- DB에는 URL 문자열만 저장 (`member.profile_img`, `place.place_img`)
- 검증 없음: 파일 형식(MIME) 확인 없음, 확장자는 원본 이름에서 그대로 가져옴. 크기는 multipart 10MB 제한만. 교체·탈퇴 시 기존 파일 삭제 안 함.

---

## 7. 오류 응답 형식

- `GlobalExceptionAdvice`: 도메인 예외 4종 → `{"message": "..."}` + 예외에 담긴 상태(기본 400)
- Security 401/403 → `{"error","message","method","uri"}`
- 그 밖의 예외(NPE, DB 제약 위반 등) → Spring 기본 `/error` 응답
- 버그: `PlaceException(String, HttpStatus)` 생성자가 넘겨받은 status를 무시하고 항상 400.
- 공통 형식이 아직 없음 → 1단계 "공통 오류 응답 형식"에서 정할 것.

---

## 8. 빌드·테스트 결과 (2026-12-05 로컬)

| 항목 | 결과 |
|---|---|
| `./mvnw test` | **성공** — Tests run: 1, Failures: 0, Errors: 0 (`contextLoads`) |
| `frontend: npm run build` | **성공** — 번들 790KB(500KB 초과 경고만) |

- 유일한 테스트가 `@SpringBootTest`라서 **로컬 MySQL(`localhost:3306/jpa`)이 떠 있어야 통과**함.
- 단위 테스트·컨트롤러 테스트 없음. CI는 `-DskipTests`로 테스트를 돌리지 않음.

---

## 9. 배포 (GitHub Actions)

- 워크플로: `.github/workflows/deploy.yml` 하나
- 트리거: **`push` to `main`만.** → `feature/*` 브랜치 푸시로는 배포가 돌지 않음. PR 트리거도 없음.
- 흐름: Maven 빌드(테스트 생략) → 백엔드 이미지 `jwt-app:latest`, 프론트 이미지 `lov3-frontend:latest` 빌드·푸시 → `.env` 생성 → EC2로 `docker-compose.yml`·`.env` 복사 → `docker compose down && up -d`
- `docker-compose.yml`: mysql 8.0 + backend(8087) + frontend(Nginx) / 외부 네트워크 `mynet`
- 새 환경변수(S3, Lambda, Google, 암호화 키 등)를 추가하면 `deploy.yml`의 `.env` 생성 단계, `docker-compose.yml`의 backend `environment`, GitHub Secrets 세 군데를 같이 고쳐야 함.

---

## 10. 명세(SPEC)와 충돌·주의할 점

1. **장소 테이블이 이미 `place`로 있음.** 기존 `place`는 이름·사진·설명을 직접 저장 → SPEC 3-2는 `place_id`(Google)만 저장해야 함. 같은 이름 테이블을 바꿀지, 새 테이블을 만들지 6단계 전에 결정 필요. 기존 `board.place_id` FK도 걸려 있음.
2. **게시판 구조가 다름.** 지금 `board`는 "사용자가 장소를 골라 쓰는 글"이고, 데이트 신청도 이 글에 붙음. SPEC의 "관리자 코스 게시물"과는 별개 → 기존 board·date_request를 SPEC 6(개인 신청)으로 유지할지 정해야 함.
3. **회원 필드 차이.** 생년월일 없음(나이 직접 입력), 성별에 `OTHER` 있음(SPEC은 남/여), 닉네임 대신 `name`(중복 허용, 20자), 이메일 선택·미인증, 자기소개 300자(SPEC 500자). 기존 회원 데이터 마이그레이션 필요(2단계).
4. **댓글 기능 없음.** SPEC 4-3의 댓글은 새로 만들어야 함.
5. **1:1 채팅 없음.** SPEC 6·로드맵 10의 "채팅 처리"는 해당 없음.
6. **사진은 로컬 저장.** S3 모듈은 새로 만들어야 하고, 기존 `/images/**` 파일·URL을 어떻게 옮길지 결정 필요.
7. **비공개 정보 노출.** `MemberResDto`가 비로그인 응답에도 이메일 등을 담고 있음(3단계 DTO 분리에서 해결).
8. **커밋된 비밀값** (값은 여기 적지 않음):
   - `application.properties`: LiveKit api-key·api-secret, JWT 기본 secret(dev용)
   - `application-dev.properties`: 로컬 DB 비밀번호
   - `docker-compose.yml`: `MYSQL_ROOT_PASSWORD`
   - CLAUDE.md 규칙 5와 충돌. 특히 LiveKit secret은 이미 GitHub에 올라가 있으므로 재발급 + 환경변수화를 권장. (손대지 않았음, 사용자 확인 필요)
9. **스키마 관리 도구 없음**(`ddl-auto=none`). 이후 단계마다 테이블이 늘어나므로 반영 방법을 먼저 정해야 함.
10. **작업 트리에 이전 변경이 남아 있음**: `docker-compose.yml` 프론트 포트 `80→8080`(미스테이징), `frontend/src/assets/generated_picnic.png` 삭제(스테이징됨). 0단계에서 만든 변경 아님 → 건드리지 않음.
