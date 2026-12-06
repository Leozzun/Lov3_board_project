# LOV3 작업 로드맵

한 번에 한 단계씩. 시작 전에 계획을 보여주고 확인받은 뒤 진행. 끝나면 체크하고 맨 아래 "진행 로그"에 날짜와 한 줄 요약.
상세 동작은 `docs/LOV3_SPEC.md`의 해당 장을 따름.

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
- [ ] 가입 입력 확장: 성별, 생년월일(`birth_date`, 만 19세 미만 거부), 약관 동의 기록. `name` 컬럼은 유지하고 화면에서 "닉네임"으로 표시
- [ ] 기존 회원: `birth_date`가 없으면 다음 로그인 때 입력받기
- [x] 시작 전 정리: EC2의 예전 업로드 볼륨(`<프로젝트>_upload-images`) 삭제 — 2-7에서 컨테이너 연결만 끊고 남겨둠. 사본: `~/backup/<날짜>/upload-images.tgz`, S3 `prod/legacy/`. 명령은 `docs/DEPLOY_ENV.md` 7장
- [ ] 탈퇴 시 개인정보 삭제 (S3 프로필 사진 삭제 포함) [미확정: `legacy/` 프로필 사진도 지울지 — 사진 교체 때는 `legacy/` 제외]

## 4. 지역과 프로필 확장 (SPEC 2)
- [ ] `region` 테이블 + 시드 데이터(수도권)
- [ ] 프로필 항목 확장, 사진 최대 6장(대표 1 + 추가 5) S3 저장·순서 변경·삭제
- [ ] 사진 교체·삭제 시 예전 S3 객체 삭제 (`legacy/`는 삭제하지 않음). 장소 사진 교체에도 적용
- [ ] 업로드는 `tmp/`에 먼저 저장 → 장소 등록·프로필 저장 시 정식 경로(`place/`, `profile/`)로 이동(S3 복사 후 tmp 삭제). 저장 안 한 업로드는 `tmp/`에 남음
- [ ] S3 수명 주기 규칙: `dev/tmp/`, `prod/tmp/` 1일 후 자동 삭제 (콘솔 설정 순서는 `docs/AWS_S3_SETUP.md`에 추가)
- [ ] 연락처(카카오톡 ID / 인스타그램 ID) 형식 검증 + 암호화 저장, 공개할 연락처 선택
- [ ] 공개 범위대로 응답 DTO 분리 (공개용 / 로그인 사용자용 / 본인용) — 1단계에서 만든 공개용 DTO를 확장
- [ ] 프론트: 프로필 편집, 프로필 보기 화면

## 5. 본인확인 배지 (SPEC 1-2)
- [ ] 포즈 제시 → 셀카 업로드(비공개) → 관리자 승인/거절 → 셀카 삭제
- [ ] 대표 사진 변경 시 배지 처리 (미확정 항목 확인)
- [ ] 관리자 검수 화면

## 6. 장소 추출 Lambda (수업 실습 구조)
- 시작 전 확인: 학교 계정의 Lambda 생성 권한, 함수 이름 규칙, EC2의 Lambda 호출 자격 증명
- [ ] `lambda/place_extract/lambda_function.py` (실습 1 구조). 입력 `{"text"}`, 출력 body에 `overall_region`, `places`, 토큰 수. 프롬프트는 lab의 `BedrockPlaceExtractor.SYSTEM_PROMPT`, temperature 0, maxTokens 1024, 모델 ID는 환경변수
- [ ] 오류 시 statusCode 400/502와 메시지
- [ ] `lambda/README.md`: 콘솔 생성 방법(런타임, 실행 역할, 타임아웃 30초, 환경변수, 테스트 이벤트)
- [ ] 사용자가 콘솔 테스트 결과를 알려주면 다음 단계

## 7. 장소 확정 이식 + 장소 저장 (SPEC 3)
- [ ] lab의 `core/ extract/ search/ resolve/` 이식, 의존성 맞추기(AWS SDK v2 lambda)
- [ ] `LambdaPlaceExtractor`, Google Places Text Search 구현체
- [ ] lab 단위 테스트 이식 후 통과
- [ ] 기존 `place` 테이블에 `google_place_id`(nullable, unique) 추가. 기존 컬럼과 관리자 수동 입력 장소는 그대로 유지. AI로 확정한 장소는 `google_place_id`만 저장(`place_name` NOT NULL 처리 방법 확인). 지역·카테고리 컬럼은 기존 네이밍으로 제안
- [ ] 관리자 API: 장소 추출·확정, 장소 Details 조회(저장 없이), 하루 호출 제한
- [ ] 관리자 화면: 신뢰도별 선택 UI, 공개 장소 확인, 숙박 유형 경고
- [ ] 장소 탭: 수동 장소는 저장된 정보, Google 장소는 Details 조회 + Google 출처 표시. 장소 생성은 관리자만, 장소별 사용자 글(기존 게시판)은 유지

## 8. 코스 게시물 (SPEC 4) — 기존 사용자 게시판과 별도 피드
- [ ] 코스, 코스-장소(순서, 메모), 코스 게시물(상태, 마감, 허용 형태, 최대 인원, 지역, 썸네일, 인스타 URL). 기존 `board`와 별도 테이블
- [ ] AI 코스 초안 Lambda task (순서, 장소별 메모, 소개글)
- [ ] 관리자 작성·수정·취소 화면
- [ ] 썸네일: 업로드 → 없으면 Google 장소 사진(작성자 표시)
- [ ] 사용자 코스 피드(카드형, 지역 필터, 정렬), 상세(지도, 인스타 embed, 댓글)

## 9. 사용자 안전 AI (SPEC 7)
- 매칭보다 먼저 하는 이유: 댓글·신청 메시지·프로필 저장이 모두 이 검사를 거쳐야 함
- [ ] 규칙 검사기 (우회 표기 포함) + 단위 테스트
- [ ] 안전 검사 Lambda task (분류, 근거, 위험도, 바꿔 쓴 문장)
- [ ] 위험도별 처리, 위험도 컬럼, 하루 호출 제한
- [ ] 적용: 댓글, 신청 메시지, 자기소개, 한 줄 메시지, 닉네임
- [ ] 프론트: 글쓰기 도우미 표시, 받는 사람 화면의 "주의" 표시

## 10. 코스 신청과 자동 매칭 (SPEC 5)
- [ ] 신청·취소 (허용 형태, 배지 옵션, 신청 메시지). 성별이 남/여인 회원만 신청 가능
- [ ] 그룹 크기 결정 순수 함수 + 단위 테스트 (미확정 우선순위 먼저 확인)
- [ ] 그룹 배정 Lambda task (자기소개·취향 기반 조합 + 그룹 소개글) + 서버 검증 + 실패 시 대체 배정
- [ ] 매칭 결과 화면에 AI 그룹 소개와 공통 태그 표시
- [ ] 마감 스케줄러 (중복 처리 방지, 최소 인원 미달이면 취소)
- [ ] 참여 확정 24시간, 불참·무응답 처리(미확정 확인), 연락처 공개(1:1 / 그룹 오픈채팅 대표)
- [ ] 미매칭 알림 + 대체 코스 추천
- [ ] 프론트: 신청, 매칭 결과, 참여 확정, 연락처 보기

## 11. 개인 신청 확장 (SPEC 6) — 기존 게시판 글 + `date_request` 재사용
- [ ] 기존 신청 기능에 안전 검사 적용
- [ ] 수락 시 연락처 공개 (확인 절차 포함)

## 12. 신고·차단 (SPEC 8)
- [ ] 신고(대상, 사유), 자동 숨김 기준, 관리자 큐 + AI 요약, 제재
- [ ] 차단과 차단 관계의 전역 적용 (피드, 프로필, 신청, 매칭)

## 13. 오늘의 코스 (SPEC 9)
- [ ] 추천 테이블, 새벽 배치, 규칙 필터
- [ ] 추천 Lambda task (선택 + 이유), 취향 없을 때 대체
- [ ] 홈 상단 카드 → 신청

## 14. 알림 (SPEC 10)
- [ ] 알림 테이블, 이벤트별 생성, 목록·읽음 API, 종 아이콘

## 15. 만남 후 확인과 노쇼 (SPEC 11)
- [ ] 만남 다음 날 확인 요청, 노쇼 집계와 신청 제한, 장소 한 줄 후기

## 16. 관리자 지표와 정리 (SPEC 12)
- [ ] 지표 화면
- [ ] 개인정보처리방침·약관 페이지 초안(국외 이전 고지 포함) — 법률 검토가 아니라 초안이라고 표시

## 17. 측정 (SPEC 13)
- [ ] 장소 확정 테스트셋 측정
- [ ] 안전 검사 테스트셋 측정 (규칙만 vs 규칙+LLM)
- [ ] 결과를 `docs/MEASUREMENT.md`에 정리

## 18. 운영 준비
- [ ] 자체 도메인 메일로 전환: Gmail SMTP → AWS SES (`EmailSender`·`spring.mail.*`만 교체), 도메인에 SPF·DKIM·DMARC 레코드 설정 (새 Gmail 계정 발송이 스팸함으로 분류되는 문제 해결)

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
