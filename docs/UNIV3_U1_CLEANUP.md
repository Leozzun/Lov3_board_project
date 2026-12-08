# U1 구조 정리: 지울 것·바꿀 것·Flyway 순서·백업 (UNIV3)

2026-12-08 작성. 코드는 아직 안 바꿈 (사용자가 문서 확인 후 시작하라고 할 때).
기준 커밋: 태그 `lov3-final-before-univ3` (= `feature/ai-course` 9926922). 삭제한 코드는 이 태그에서 다시 볼 수 있음.

U1 목표: ① 삭제할 기능 제거 ② 하단 탭 틀(홈 / 시간표 / 게시판 / 과팅·학팅 / 설정 + 관리자) ③ 화면 이름 UNIV3.
새 기능(학교 인증·시간표·과팅)은 넣지 않고, 빈 탭은 "준비 중" 화면.

---

## 1. 삭제

### 1-1. 개인 데이트 신청 (`date_request`)
| 종류 | 대상 |
|---|---|
| DB | 테이블 `date_request` (V1에서 생성, FK: board·member) |
| API (7개) | `POST/GET /boards/{boardId}/date-requests`, `GET /date-requests/received`, `GET /date-requests/sent`, `PUT /date-requests/{id}/accept`, `PUT /date-requests/{id}/reject`, `DELETE /date-requests/{id}` |
| 백엔드 | `DateRequestController`, `domain/DateRequest`, `dto/dateRequest/*`(2개), `exception/DateRequestException`, `DateRequestRepository`, `DateRequestService(Impl)`, `GlobalExceptionAdvice`의 `DateRequestException` 핸들러 |
| 백엔드 수정 | `MemberServiceImpl` 탈퇴 처리의 신청 삭제 부분 |
| 프론트 | `BoardDetail.jsx` 신청 보내기, `MyPage.jsx` 받은·보낸 신청 탭, `Home.jsx` 받은 신청 표시, `api/axios.js` 신청 함수 7개 |
| 테스트 수정 | `WithdrawApiTest`(신청 삭제 확인 부분), `MemberExposureTest`(신청 응답 노출 확인 부분) |

### 1-2. 회원 활동 지역 (`member_region`)
| 종류 | 대상 |
|---|---|
| DB | 테이블 `member_region` (V7, FK: member CASCADE·region) |
| API | `PUT /members/my/regions` |
| 백엔드 | `domain/MemberRegion`, `MemberRegionRepository`, `Member.memberRegions`·`STEP_REGION`·온보딩 단계 계산의 지역 부분, `MemberRepository.findWithRegionsById`(→ 일반 조회로), `MemberResDto.regions`, `MemberPublicResDto.regions`, `MemberService(Impl)`의 지역 저장 |
| 프론트 | `Onboarding.jsx` 지역 단계, `MyPage.jsx` 지역 수정, `components/RegionSelector.jsx`(회원 지역 고르기 전용이라 삭제), `api/axios.js` `updateMyRegions`, 프로필 카드의 지역 표시 |
| 테스트 수정 | `OnboardingApiTest`(지역 단계), `RegionApiTest`(회원 지역 저장 부분 삭제, `/regions` 목록 확인은 유지), `WithdrawApiTest` |
| **유지** | `region` 테이블·데이터(V7·V8·V18), `GET /regions`(학교 관리·장소 관리에서 사용), `utils/regionLabel.js` |

### 1-3. 사용자 장소 탭
| 종류 | 대상 |
|---|---|
| 프론트 | `pages/Places.jsx`, `pages/PlaceDetail.jsx`, `App.jsx`의 `/places`·`/places/:placeId` 라우트, `Navbar.jsx`의 장소 메뉴, `utils/placeGoogleMemory.js` |
| 백엔드 | 없음 (아래 "유지" 참고) |
| **유지** | `place` 테이블, 관리자 장소 API(`/admin/places/*`, `POST/PUT/DELETE /places`), 관리자 탭 "AI 장소 추출"·"장소 관리", `GoogleMapsAttribution`, `externalMaps.js` |
| **유지 [제안]** | `GET /places/{id}/google`(로그인, Details Essentials) + `member_daily_usage`(V17): 과팅 모임에 붙은 장소를 결과 화면에 보여줄 때(주소·지도 버튼) 재사용. 쓰지 않기로 하면 U5에서 삭제 |
| 변경 | `GET /places`, `GET /places/search`는 지금 공개(게시판 글쓰기의 장소 선택에서 사용). 1-4로 게시판이 장소와 끊기면 **관리자 전용**으로 바꿈 |

### 1-4. 게시판의 장소 연결 끊기 (U3 전까지 임시)
- 지금 `board.place_id`는 NOT NULL + FK → 장소 탭이 없어지면 글쓰기에서 장소를 고를 이유가 없음
- U1: `board.place_id`를 NULL 허용으로, 글쓰기 화면의 장소 선택 제거, `GET /boards/place/{placeId}` 삭제. U3 전까지 모든 글은 "전체 게시판" 하나처럼 보임
- U3에서 게시판 종류·학교 컬럼을 넣고 `place_id`는 삭제
- 기존 게시글(데이트 장소 글) 처리 [미확정 → ROADMAP 질문]: 지우기 / 남겨서 전체 게시판으로

### 1-5. 기타
- `member.age` 컬럼: 예전 직접 입력 값, 지금 안 씀 (`Member` 주석) → 삭제
- `member.wanted_date`(원하는 데이트): [미확정 → 질문] 삭제하면 같은 마이그레이션에 포함
- 사용하지 않게 되는 프론트 코드: `MyPage`의 데이트 관련 문구, 홈의 데이트 소개 영역(새 홈은 U6, U1에서는 "준비 중")
- 문서: `CURRENT_STRUCTURE.md`는 0단계 기록이라 그대로 두고 맨 위에 "LOV3 기준" 한 줄

## 2. 바꿀 것
- **하단 탭 틀**: `Navbar.jsx` → 하단 고정 탭(홈 `/`, 시간표 `/timetable`, 게시판 `/boards`, 과팅·학팅 `/meetings`, 설정 `/settings`, 관리자 `/admin`은 관리자만). 넓은 화면 배치는 시안 후 확정
- `/mypage` → `/settings` (예전 주소는 `/settings`로 이동시킴)
- 빈 탭(시간표·과팅·학팅): "준비 중" 화면
- 온보딩: 생년월일(없는 기존 회원) → 성별. 학교 인증 단계는 U2에서 추가
- **이름 UNIV3** (화면에 보이는 곳만): `frontend/index.html` 타이틀, `Navbar` 로고, `Login`·`Register`·`Onboarding`·`Home` 문구, `VerifiedBadge` 안내 문구, 인증 메일(`EmailVerificationServiceImpl` 제목·본문 `[LOV3]` → `[UNIV3]`)
- 그대로: 패키지·클래스 이름(`Lov3BoardProjectApplication`), `application*.properties`의 `lov3-*` 값(S3 버킷·Lambda 이름), 도메인, Docker 이미지 이름

## 3. Flyway 순서 (U1)
`spring.jpa.hibernate.ddl-auto=none`이라 엔티티 삭제와 테이블 삭제 순서가 서로 막지 않음. 코드와 마이그레이션은 **같은 배포**로 나감 (앱이 뜰 때 Flyway가 먼저 실행).
MySQL DDL은 트랜잭션으로 묶이지 않아 중간에 실패하면 앞부분만 적용됨 → 파일을 나눠서 실패 지점을 바로 알 수 있게.

| 순서 | 파일 | 내용 |
|---|---|---|
| (운영 미적용) | `V18__region_nationwide.sql` | 비수도권 시/도 14줄 (이미 저장소에 있음, U1 배포 때 같이 적용) |
| 1 | `V19__drop_date_request.sql` | `DROP TABLE date_request` |
| 2 | `V20__drop_member_region.sql` | `DROP TABLE member_region` |
| 3 | `V21__board_place_optional.sql` | `board.place_id` NULL 허용 (FK는 유지, U3에서 컬럼째 삭제) |
| 4 | `V22__drop_member_unused_columns.sql` | `member.age` 삭제 (+ `wanted_date` 삭제로 정하면 여기) |
- 기존 게시글을 지우기로 하면 V21 앞에 `DELETE FROM board` (date_request가 먼저 없어져야 FK에 안 걸림 → V19 다음)

## 4. 운영 DB 백업 (U1 머지 전, 데이터가 지워지는 첫 배포)
EC2에서 (`DEPLOY_ENV.md` 14장과 같은 방법 + 지워질 표만 따로):
```
BK=~/backup/$(date +%Y%m%d)-pre-univ3 && mkdir -p $BK
docker exec mysql_db sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysqldump -u "$MYSQL_USER" --single-transaction --no-tablespaces --default-character-set=utf8mb4 jpa' | gzip > $BK/jpa-full.sql.gz
docker exec mysql_db sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysqldump -u "$MYSQL_USER" --single-transaction --no-tablespaces --default-character-set=utf8mb4 jpa date_request member_region board member' | gzip > $BK/jpa-dropped-tables.sql.gz
gunzip -t $BK/jpa-full.sql.gz && gunzip -t $BK/jpa-dropped-tables.sql.gz && ls -lh $BK
```
- 로컬 PC로도 한 부 복사 (`scp`), 비밀번호 관리자 메모에 경로 기록
- 14-5의 자동 정리 대상이 아니게 파일 이름 `jpa-full.sql.gz`를 다른 폴더(`-pre-univ3`)에 둠. U3까지 지우지 않음

### 되돌리기 (U1 배포가 잘못됐을 때)
1. **DB 먼저**: 전체 덤프 복원 (V19~V22가 적용된 DB에서는 옛 코드의 Flyway 검증이 "로컬에 없는 마이그레이션"으로 실패하므로, 덤프로 `flyway_schema_history`까지 되돌려야 함)
2. **코드**: main에 되돌리기 커밋(`git revert`)을 올려 다시 배포 (강제 푸시 안 함). 태그 `lov3-final-before-univ3`와 같은 코드가 됨
- 복원 명령은 U1 배포 문서(`DEPLOY_ENV.md` 23장 예정)에 적음

## 5. 테스트
- 지운 기능의 테스트는 삭제, 남는 기능 테스트는 그대로 통과해야 함 (지금 297개)
- 추가: 지운 API가 404인지(`/date-requests/*`, `/members/my/regions`, `/boards/place/*`), 온보딩 단계에 지역이 없는지, 비관리자의 `GET /places` 403
- 프론트 빌드 + 하단 탭 이동·관리자 탭 노출 확인 체크리스트
