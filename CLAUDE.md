# LOV3 — Claude Code 작업 안내

claude.ai 대화에서 정한 내용을 Claude Code로 넘기는 문서야.
세션을 시작하면 이 파일, `docs/LOV3_SPEC.md`(기능 명세), `docs/LOV3_ROADMAP.md`(작업 순서)를 먼저 읽고, 로드맵의 **다음 미완료 단계 하나만** 진행해.

## 사용자
- 준화. 백엔드(Java/Spring Boot) 개발자. 한국어 반말로 짧고 직접적으로 대화해.
- 개념 설명은 코드 덤프보다 짧은 설명과 비유를 선호해.
- **코드나 파일을 직접 보지 않고 추측하지 마.** 모르면 먼저 읽고, 그래도 모르면 물어봐.

## 작업 규칙
1. 한 번에 로드맵 단계 하나만 해. 시작 전에 "읽은 파일, 바꿀 파일, 계획"을 짧게 보여주고 확인받아.
2. 요청받지 않은 부분은 건드리지 마. (리팩터링, 포맷 변경, 이름 변경 포함)
3. 기존 기능을 지우거나 바꿔야 하면(예: 기존 1:1 채팅) 먼저 물어봐.
4. 단계가 끝나면 빌드와 테스트를 돌리고 결과를 알려줘. 그다음 로드맵 체크박스와 "진행 로그"를 업데이트해.
5. API 키, AWS 자격 증명, DB 비밀번호는 절대 커밋하지 마. 환경변수로만 받아.
6. **커밋·푸시는 기능 단위로 자동으로 해.** 로드맵 체크박스 하나(기능 하나)가 끝나고 빌드·테스트가 통과하면:
   - 그 기능의 변경만 커밋. 메시지 형식: `feat(단계번호): 기능 요약` (예: `feat(3): 프로필 사진 S3 업로드`), 수정은 `fix`, 문서는 `docs`
   - 현재 작업 브랜치(`feature/...`)로 푸시
   - 커밋 전에 `git status`로 키·`.env`·`_reference/`가 포함되지 않았는지 확인
   - **`main`(또는 배포 브랜치)에는 직접 커밋·푸시·머지하지 마.** 배포가 GitHub Actions로 자동 실행되기 때문. 머지는 사용자가 요청할 때만.
   - 빌드나 테스트가 실패하면 커밋하지 말고 보고
7. 명세에 **[미확정]**이라고 적힌 항목은 마음대로 정하지 말고, 기본안을 제시한 뒤 사용자에게 확인받아.
8. 테이블, 컬럼 이름은 명세의 제안을 그대로 쓰지 말고 기존 코드의 네이밍 규칙에 맞춰 제안해.
9. 계층 구조를 지켜: Controller(요청/응답) → Service(비즈니스 로직) → Repository(JPA), 응답은 DTO로. 엔티티를 그대로 응답하지 마. (중간 평가에서 구조·MVC 이해 부족을 지적받았음)

## 프로젝트 개요 (확인된 사실)
- 스택: Spring Boot 3.3 / Java 21 / JWT / JPA / MySQL 8, React 18 + Vite
- 배포: Docker Compose로 단일 EC2, GitHub Actions → Docker Hub → EC2 SSH, 호스트 Nginx + Let's Encrypt, Elastic IP
- 현재 규모: 테이블 4개, API 31개
- 현재 기능: 관리자가 장소를 등록하고 장소별 게시물에 사용자가 글·댓글을 다는 게시판, 개인 데이트 신청 기능, 간단한 프로필(사진 1장)
- LiveKit(관리자 음성채팅 테스트)은 전체 삭제하기로 함(로드맵 1단계).
- 실제 패키지 구조, 빌드 도구, 엔티티, API 목록은 `docs/CURRENT_STRUCTURE.md` 참고(0단계 완료). 0단계 이후 결정 사항은 `docs/LOV3_SPEC.md`의 0장.

## 확정된 서비스 방향
- 한 줄: **"AI가 코스를 만들고, AI가 나에게 맞는 코스를 골라주고, 연락처 공개 전까지 AI가 지킨다."**
- 대상: 성인(만 19세 이상). 대학교 인증은 **하지 않음**. 대신 **본인확인 배지**.
- 지역 기반: 프로필에서 고른 지역(시/구)이 피드, 장소 탭, 매칭, 오늘의 코스의 기준. 실시간 위치는 쓰지 않음(위치정보법 신고·동의 회피).
- 관리자: AI로 장소 추출·확정 → 코스 구성 → 게시물 등록. 사용자는 장소나 코스를 만들 수 없음.
- 사용자: 코스 게시물 열람, 댓글, 신청 → 마감 후 자동 매칭(1:1, 2:2, 3:3) → 참여 확정 → 연락처 공개
- 서비스 안 채팅 없음. 쌍방 수락/확정 후에만 **카카오톡 ID 또는 인스타그램 ID** 공개. 그룹 매칭은 대표가 카카오톡 오픈채팅 링크를 등록해서 공개.
- 매칭에서 AI의 역할: 그룹 크기·인원은 규칙으로 정하고, AI는 자기소개·취향을 보고 **누구끼리 묶을지 + 그룹 소개글**을 만듦(평가에서 'AI가 왜 필요한가'에 대한 핵심 답).
- 하지 않는 것: 사용자 장소 추출, 사용자 코스 생성, 대학 인증, 서비스 내 채팅, DynamoDB, 실시간 위치

## 외부 서비스 규칙
- **Google Places API (New)**
  - DB에는 `place_id`만 영구 저장. 이름, 주소, 좌표, 사진 같은 Places 데이터는 캐시·저장 금지 → 보여줄 때 조회.
  - Google 출처 표시 필요. 사진을 쓰면 사진 작성자 표시(authorAttributions)도 필요.
  - 지도에 결과를 표시하면 Google Map 위에 표시.
- **AWS Bedrock은 개인 계정 Lambda 구조 (2026-12-07 확정, 6단계)**
  - 학교 계정은 쓰지 않음 (내년 2월 전에 닫힘, 사용자 데이터·로그가 학교 계정에 남지 않게). EC2·S3와 같은 **개인 계정, 서울(ap-northeast-2)**
  - Spring(EC2) → AWS SDK v2 `LambdaClient.invoke`(함수 이름으로, ARN·계정 ID는 저장소에 남기지 않음) → Lambda(Python, boto3) → Bedrock Converse API
  - **함수 하나 + `task`로 구분** (`place_extract`, 이후 `safety_check`, `selfie_screen`, `group_intro`). dev·prod 분리: `lov3-ai-dev`(로컬, `lov3-dev-local`만 호출), `lov3-ai-prod`(EC2, `lov3-ec2-role`만 호출). 키 저장 없음
  - 응답 `{"statusCode":200,"body":"<JSON 문자열>"}` → Spring에서 body를 한 번 더 파싱 (수업 실습과 같은 모양)
  - **모델 ID는 Lambda 환경변수**(task별 `MODEL_*`). 코드에 하드코딩 금지. 서울은 **global 추론 프로필만** 지원
    - 목표 모델: Claude Haiku 5.5 `global.anthropic.claude-haiku-5-5` (계정 단위 403으로 지원 케이스 진행 중)
    - **현재 임시 운영: Claude Haiku 4.5 `global.anthropic.claude-haiku-4-5-20251001-v1:0`** → 5.5가 풀리면 Lambda 환경변수만 변경
    - 그룹 소개 글은 Sonnet 5.5 후보 (10단계에서 결정)
  - 실행 역할 `lov3-ai-lambda-role`: `bedrock:InvokeModel`만, 대상은 global 프로필 ARN + 그 프로필이 라우팅하는 foundation-model ARN(리전 와일드카드), 4.5·5.5 모두 (`docs/AWS_AI_SETUP.md`)
  - **단발성 호출만.** 멀티턴·DynamoDB는 쓰지 않음. Lambda는 AI 호출만. Google 검색, 점수, 매칭 규칙, DB 저장은 Spring.
  - Lambda 타임아웃 30초, 예약 동시성 prod 5 / dev 2. Spring은 동시 호출 3개, 전체 35초 제한
  - **비용 방어는 하루 호출 제한**(기능별 + 전체, `ai_daily_usage`). Budgets 알림은 늦게 오므로 보조
  - **AI 실패·시간 초과·한도 초과 시 사이트가 멈추지 않게 대체 동작** (장소 추출은 "지금은 사용할 수 없어요", 매칭은 규칙 기반)
  - Bedrock으로 보내는 데이터는 최소화: 회원 ID 대신 임시 번호, 실명·연락처·사진은 절대 보내지 않음. global 프로필은 해외 리전에서 처리될 수 있으므로 개인정보처리방침의 국외 이전 고지 필요(16단계). Lambda 로그에 사용자 글·프롬프트 원문을 남기지 않음
- **AWS S3**: 프로필 사진, 본인확인 셀카, 게시물 썸네일 저장.
- **이메일 발송**: 가입 인증 코드용. SMTP(예: Gmail 앱 비밀번호) 또는 SES 중 사용자와 결정.

## 참고 코드: place-resolver-lab
- `_reference/place-resolver-lab/`에 있음 (`.gitignore`에 `_reference/` 추가).
- 흐름: 글 → [extract] Bedrock이 장소명·지역·카테고리·근거 JSON 추출 → [search] 후보 검색(현재 카카오) → [core] 점수 → 거리 보정 → 신뢰도
- 점수: 이름 0.55 / 지역 0.25 / 카테고리 0.20, 힌트가 없으면 그 항목을 빼고 정규화
- 거리 보정: 5km부터 벌점, 20km에서 최대 0.25
- 신뢰도: HIGH(≥0.85 그리고 1·2위 차이 ≥0.10) / MEDIUM(≥0.60) / LOW(<0.60) / NOT_FOUND
- 검증된 것: 순수 로직 단위 테스트 8개, 빌드, 앱 실행. **실제 Google/Bedrock 정확도·속도는 아직 측정 안 함.**
- 이식: `core/ extract/ search/ resolve/`, `LabConfig`의 빈 정의, `LabProperties`.
  - `BedrockPlaceExtractor`(직접 호출)는 가져오지 않고 `LambdaPlaceExtractor implements PlaceExtractor`를 새로 만듦. 시스템 프롬프트와 출력 형식(`{"overall_region":"","places":[{"name","region","category","evidence"}]}`)은 Lambda 코드(`lambda/lov3_ai/`의 `place_extract` task)로 옮기고, `parse` 로직은 Spring에서 재사용.
  - `KakaoPlaceSearchClient`는 가져오지 않고 Google Places Text Search 구현체를 새로 만듦.
