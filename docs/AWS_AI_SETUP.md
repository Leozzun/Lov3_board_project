# AI 설정 (Lambda + Bedrock, 콘솔 순서)

결정 사항 (2026-12-07, 6단계): EC2·S3와 같은 **개인 계정, 서울(ap-northeast-2)**. 학교 계정은 쓰지 않음.
함수 하나 + `task`로 기능 구분, dev·prod 함수 분리, 모델 ID는 Lambda 환경변수, 키 저장 없음.

```
EC2 Spring (lov3-ec2-role)      ──InvokeFunction──▶ lov3-ai-prod ─┐
로컬 Spring (lov3-dev-local)     ──InvokeFunction──▶ lov3-ai-dev  ─┴─ lov3-ai-lambda-role ──InvokeModel──▶ Bedrock (global 추론 프로필)
```

순서: ① 모델 동작 확인 → ② 실행 역할 → ③ Lambda 함수 2개 → ④ 호출 권한 → ⑤ 로컬 확인 → ⑥ Budgets
(모델 바꾸기 ⑦, 비용 예시 ⑧, 문제 해결 ⑨)

- 문서·채팅·커밋에 **계정 ID를 쓰지 말 것.** 아래 `<계정ID>`는 콘솔 오른쪽 위 계정 메뉴에서 확인해 직접 바꿔 넣음.
- 모든 작업은 콘솔 오른쪽 위 리전을 **아시아 태평양(서울)** 으로 두고 진행.

---

## ① 모델 동작 확인 (워크벤치에서 한 번 호출)

서울은 Claude를 **global 추론 프로필로만** 호출할 수 있다 (서울 안에서만 처리하는 방식이 없음).

1. Bedrock 콘솔 → 왼쪽 **플레이그라운드**(워크벤치) → 채팅 → 모델 선택 → Anthropic → **Claude Haiku 4.5** → 추론: **글로벌**
2. "안녕"을 보내서 응답이 오면 이 계정에서 사용 가능
3. **추론 프로필 ID 확인**: Bedrock → **모델 카탈로그** → Claude Haiku 4.5 → **추론 라우팅** 탭 → 글로벌 행의 ID
   - 지금 쓰는 값: `global.anthropic.claude-haiku-4-5-20251001-v1:0`
   - 목표(5.5): `global.anthropic.claude-haiku-5-5` (현재 계정 단위 403 → ⑨, 지원 케이스 진행 중)
   - 기본 모델 ID(`anthropic.claude-haiku-4-5` 등)는 Lambda 환경변수에 쓰지 않음. **`global.`로 시작하는 프로필 ID**를 씀

---

## ② 실행 역할 `lov3-ai-lambda-role`

IAM 콘솔 → **역할** → **역할 생성**
1. 신뢰할 수 있는 엔터티 유형: **AWS 서비스**, 사용 사례: **Lambda** → 다음
2. 권한 정책: **AWSLambdaBasicExecutionRole** 체크 (CloudWatch 로그 쓰기만) → 다음
3. 역할 이름: `lov3-ai-lambda-role` → 역할 생성
4. 만든 역할 → **권한 추가** → **인라인 정책 생성** → JSON 탭 → 아래 붙여넣기(`<계정ID>` 3곳 바꾸기: Resource 2곳 + Condition 1곳) → 이름 `lov3-ai-bedrock-invoke`

```json
{
  "Version": "2012-10-17",
  "Statement": [
    {
      "Sid": "InvokeGlobalProfiles",
      "Effect": "Allow",
      "Action": "bedrock:InvokeModel",
      "Resource": [
        "arn:aws:bedrock:ap-northeast-2:<계정ID>:inference-profile/global.anthropic.claude-haiku-4-5*",
        "arn:aws:bedrock:ap-northeast-2:<계정ID>:inference-profile/global.anthropic.claude-haiku-5-5*"
      ]
    },
    {
      "Sid": "InvokeModelsRoutedByThoseProfiles",
      "Effect": "Allow",
      "Action": "bedrock:InvokeModel",
      "Resource": [
        "arn:aws:bedrock:*::foundation-model/anthropic.claude-haiku-4-5*",
        "arn:aws:bedrock:*::foundation-model/anthropic.claude-haiku-5-5*",
        "arn:aws:bedrock:::foundation-model/anthropic.claude-haiku-4-5*",
        "arn:aws:bedrock:::foundation-model/anthropic.claude-haiku-5-5*"
      ],
      "Condition": {
        "ArnLike": {
          "bedrock:InferenceProfileArn": "arn:aws:bedrock:ap-northeast-2:<계정ID>:inference-profile/global.anthropic.claude-haiku-*"
        }
      }
    }
  ]
}
```

- 첫 문장: 서울의 global 추론 프로필 호출 허용. 두 번째 문장: 그 프로필이 요청을 보내는 **모든 리전의 기반 모델**(리전 와일드카드 `*`, global은 리전 없는 ARN도 사용) 허용.
- 두 번째 문장의 `Condition` 때문에 기반 모델을 **프로필 없이 직접** 부르는 것은 막힌다. ARN 값이므로 `StringLike`가 아니라 `ArnLike` (정책 편집기 경고 방지).
- Haiku 4.5와 5.5를 둘 다 넣어 두었으므로 **모델을 바꿀 때 IAM은 다시 건드리지 않음** (⑦).
- Converse API도 권한은 `bedrock:InvokeModel`. 스트리밍은 쓰지 않으므로 `InvokeModelWithResponseStream`은 넣지 않음.
- 그룹 소개(10단계)에 Sonnet을 쓰기로 하면 그때 Sonnet 프로필·모델을 이 정책에 추가.

---

## ③ Lambda 함수 2개 (`lov3-ai-dev`, `lov3-ai-prod`)

같은 순서를 두 번 반복 (이름과 예약 동시성만 다름).

Lambda 콘솔 → **함수 생성**
1. **새로 작성**, 함수 이름 `lov3-ai-prod` (두 번째는 `lov3-ai-dev`)
2. 런타임 **Python 3.15** (3.13도 가능), 아키텍처 **arm64**
3. **기본 실행 역할 변경** → **기존 역할 사용** → `lov3-ai-lambda-role` → 함수 생성
4. **코드** 탭: `lambda_function.py` 내용을 저장소의 `lambda/lov3_ai/lambda_function.py`로 전부 바꿔 붙여넣기 → **Deploy**
   (테스트 파일 `test_lambda_function.py`는 올리지 않음. boto3는 Lambda에 이미 있어서 따로 올릴 것 없음)
5. **구성** 탭 → **일반 구성** → 편집 → 메모리 **256MB**, 제한 시간 **30초** → 저장
6. **구성** 탭 → **환경 변수** → 편집 → 추가

   | 키 | 값 |
   |---|---|
   | `MODEL_PLACE_EXTRACT` | `global.anthropic.claude-haiku-4-5-20251001-v1:0` |
   | `MODEL_TIMETABLE_PARSE` | `global.anthropic.claude-haiku-4-5-20251001-v1:0` (U4-4 시간표 글 정리, 2026-12-09 추가) |

   (`MODEL_SAFETY_CHECK`, `MODEL_SELFIE_SCREEN`, `MODEL_GROUP_INTRO`는 해당 단계에서 추가. 없으면 그 task는 `MODEL_NOT_CONFIGURED`)
7. **구성** 탭 → **동시성** → 편집 → **동시성 예약** → prod **5**, dev **2** → 저장
   - 동시에 실행되는 수의 상한 (Spring도 동시 3개로 막지만, 다른 경로로 호출돼도 비용이 폭주하지 않게)
   - "계정의 예약되지 않은 동시성이 최솟값보다 작아진다"는 오류가 나면 ⑨ 참고
8. **로그 보관 기간**: CloudWatch 콘솔 → **로그 그룹** → `/aws/lambda/lov3-ai-prod` → 작업 → **보존 설정 편집** → **2주(14일)**
   (로그 그룹은 함수를 한 번 실행해야 생김 → 9번 테스트 후에 설정)
9. **테스트** 탭 → 새 이벤트 → 이름 `ping`, JSON `{"task":"ping"}` → 테스트
   → `"statusCode": 200`, body에 `"place_extract": "global.anthropic.claude-haiku-4-5-20251001-v1:0"`
   이벤트를 하나 더: 이름 `place`, JSON
   ```json
   {"task":"place_extract","text":"성수동 카페 어니언 갔다가 서울숲 산책하고 저녁은 을지로 노가리골목"}
   ```
   → `"statusCode": 200`, body의 `text`에 `{"overall_region":...,"places":[...]}` JSON, `inputTokens`·`outputTokens`
   - 로그(실행 결과 아래)에는 task·토큰 수·시간만 나오고 글 내용은 안 나와야 정상
   - **모델을 처음 쓰면 오류가 날 수 있음** (정책 반영 지연, 사용 사례 미제출, Marketplace 구독) → ⑨의 "처음 호출할 때" 표

---

## ④ 호출 권한 (키 저장 없음)

**운영**: IAM → 역할 → `lov3-ec2-role` → 권한 추가 → 인라인 정책 생성 → JSON → 이름 `lov3-ai-invoke-prod`
```json
{
  "Version": "2012-10-17",
  "Statement": [
    {
      "Effect": "Allow",
      "Action": "lambda:InvokeFunction",
      "Resource": "arn:aws:lambda:ap-northeast-2:<계정ID>:function:lov3-ai-prod"
    }
  ]
}
```

**로컬**: IAM → 사용자 → `lov3-dev-local` → 권한 추가 → 인라인 정책 생성 → JSON → 이름 `lov3-ai-invoke-dev`
(위와 같고 마지막만 `function:lov3-ai-dev`)

- 로컬 키로는 운영 함수를, 운영 서버로는 dev 함수를 부를 수 없다.
- Spring은 함수 **이름**으로 호출하므로 저장소·설정에 계정 ID가 들어가지 않음 (`ai.lambda.function-name`: dev `lov3-ai-dev`, 운영 `${AI_LAMBDA_FUNCTION:lov3-ai-prod}`)

---

## ⑤ 로컬 확인

터미널 (한 줄씩):
```
aws lambda invoke --function-name lov3-ai-dev --payload '{"task":"ping"}' --cli-binary-format raw-in-base64-out --profile lov3-dev --region ap-northeast-2 /tmp/ai-ping.json && cat /tmp/ai-ping.json
```
→ `{"statusCode": 200, "body": "{\"models\": ...}"}`

앱: 로컬 백엔드를 실행한 뒤 관리자 토큰 받기 (비밀번호는 기록에 남지 않게 입력받음, `admin` 자리는 로컬 관리자 아이디)
```
read -s "PW?관리자 비밀번호: "; echo
```
(맥 기본 셸 zsh 기준. zsh의 `read -p`는 다른 뜻이라 안 됨. EC2 bash에서는 `read -s -p "관리자 비밀번호: " PW; echo` → `DEPLOY_ENV.md` 19-1)
```
TOKEN=$(curl -s -D - -o /dev/null -X POST localhost:8087/login --data-urlencode "username=admin" --data-urlencode "password=$PW" | grep -i '^authorization:' | awk '{print $3}' | tr -d '\r') && unset PW && echo ${TOKEN:0:12}...
```
```
curl -s -X POST -H "Authorization: Bearer $TOKEN" localhost:8087/admin/ai/ping; echo
```
→ `"ok":true`, `"functionName":"lov3-ai-dev"`, `models`, 오늘 호출 수 `todayCounts`, 한도 `limits`
(`ok:false`면 `message`가 `NOT_CONFIGURED` / `FAILED` / `TIMEOUT` → 백엔드 로그의 `AI 호출 실패` 줄 확인)

---

## ⑥ AWS Budgets (월 $5, $10 메일 알림)

결제 및 비용 관리 콘솔 → **예산** → **예산 생성**
1. 예산 설정: **템플릿 사용(간소화)** → **월별 비용 예산**
2. 예산 이름 `lov3-monthly-5`, 예산 금액 **5.00** USD, 이메일 수신자: 내 메일 → 예산 생성
3. 같은 방법으로 `lov3-monthly-10`, **10.00** USD
- 템플릿은 실제 비용 85%·100%, 예측 비용 100%에서 메일을 보낸다.
- **Budgets는 비용 집계가 하루 정도 늦다.** 실제 방어선은 Spring의 하루 호출 제한(`ai.limit.*`, 아래 ⑧).

---

## ⑦ 모델 바꾸기 (임시 전환 포함)

Lambda 콘솔 → `lov3-ai-prod` (그리고 `lov3-ai-dev`) → 구성 → 환경 변수 → 편집 → `MODEL_PLACE_EXTRACT` 값 변경 → 저장
- 코드 배포·Spring 재시작 필요 없음. 다음 호출부터 적용
- Haiku 4.5 ↔ 5.5는 ②의 정책에 둘 다 있어서 IAM 수정 없음
- 확인: ③-9의 `ping` 테스트 또는 `/admin/ai/ping`에서 모델 ID 확인
- 5.5가 풀리면: 값을 `global.anthropic.claude-haiku-5-5`로 (①에서 추론 라우팅 탭의 정확한 ID 확인 후)
- **새 모델(5.5, Sonnet 등)은 모델마다 처음 한 번 Marketplace 구독이 필요** → 바꾸기 전에 dev에서 ⑨ "Marketplace 구독" 순서대로 한 번 호출해 두고, 그다음 prod 환경변수 변경

---

## ⑧ 비용 예시 (2026-12 기준, 외부 정리 자료 → 콘솔의 Bedrock 요금 페이지에서 한 번 더 확인)

global 프로필, 100만 토큰당 입력 / 출력:
- Haiku 4.5: **$1 / $5** (지금 임시 운영)
- Haiku 5.5: **$0.10 / $0.50** (목표, 10만 토큰 이하 요청 기준)

**실측 (2026-12-07, Haiku 4.5, ③-9의 `place` 테스트 글)**: 입력 약 700 / 출력 약 120 토큰, 약 2초, **약 $0.0013**

| 호출 | 토큰(입력 / 출력) | Haiku 4.5 | Haiku 5.5 |
|---|---|---|---|
| 장소 추출 1번 (짧은 글, 실측) | 700 / 120 | 약 $0.0013 | 약 $0.00013 |
| 장소 추출 1번 (긴 글, 예상) | 1,500 / 500 | 약 $0.004 | 약 $0.0004 |
| 장소 추출 하루 한도 50번 (긴 글 기준) | | 약 $0.20 | 약 $0.02 |
| 전체 하루 한도 1000번을 모두 긴 장소 추출 크기로 쓴 최악의 경우 | | 약 $4 / 일 (월 약 $120) | 약 $0.40 / 일 (월 약 $12) |

- 실제로는 한도까지 쓰는 날이 거의 없겠지만, **4.5로 운영하는 동안 최악의 경우는 월 $10 알림을 넘을 수 있다.** 한도에 자주 닿으면 `ai.limit.*`를 낮출 것.
- Lambda 실행 요금(256MB, 1회 수 초)과 CloudWatch 로그는 이 규모에서 무료 한도 안.
- Marketplace 구독(⑨)은 **월정액 없음**. 쓴 토큰만 청구된다.

---

## ⑨ 문제 해결

| 증상 | 확인 |
|---|---|
| 워크벤치·Lambda에서 `403 ... is not available for this account` | 같은 리전에서 **다른 모델**(Claude Haiku 4.5, Amazon Nova Lite)을 워크벤치로 호출 → 다른 모델은 되면 **계정 단위 제한** → 지원 센터 → 케이스 생성 → **계정 및 결제** (모델 이름·리전·오류 문구 첨부). 그동안 ⑦로 4.5 사용 |
| 워크벤치는 되는데 Lambda 로그에 `BEDROCK_ERROR`, `awsCode: AccessDeniedException` | 로그의 `awsMessage`(AWS 오류 설명)부터 확인. 아래 "처음 호출할 때" 표에 해당하지 않으면 ②의 인라인 정책: 프로필 ARN의 `<계정ID>`·리전, 기반 모델 ARN 4줄 확인 |
| `awsCode: ValidationException` (model identifier is invalid) | 환경변수에 기반 모델 ID를 넣었는지 → `global.`로 시작하는 프로필 ID로 (①-3) |
| `MODEL_NOT_CONFIGURED` | ③-6 환경 변수 이름 오타 |
| Lambda `Task timed out after 30 seconds` / Spring `TIMEOUT` | ③-5 제한 시간 30초인지. 반복되면 입력 글 길이 확인 (최대 6000자) |
| Spring `AI 호출 실패: ... AccessDeniedException` (Lambda 호출 단계) | ④의 호출 권한: 운영은 `lov3-ec2-role`→`lov3-ai-prod`, 로컬은 `lov3-dev-local`→`lov3-ai-dev` |
| 예약 동시성 저장 시 "예약되지 않은 동시성이 최솟값보다 작아짐" | 서비스 할당량 콘솔 → AWS Lambda → **동시 실행**이 10이면(새 계정) 예약을 할 수 없음 → 예약 없이 진행(Spring이 동시 3개로 제한)하고 할당량 증가 요청 |
| `/admin/ai/ping`이 `DAILY_LIMIT` 없이 `ok:true`인데 기능은 한도 안내 | 오늘 호출 수 `todayCounts`가 `limits`에 닿음 → 다음 날 자정(서울) 초기화 |

### 처음 호출할 때 (실제로 겪은 순서)

Lambda 로그의 `awsMessage`로 구분한다.

**1. 정책을 막 저장한 직후 `AccessDeniedException`**
IAM 정책은 반영까지 몇 분 걸릴 수 있다 → 몇 분 뒤 다시 테스트.

**2. `Model use case details have not been submitted for this account`** (Anthropic 모델 첫 사용 양식, FTU)
- 콘솔(모델 카탈로그·워크벤치)에 사용 사례 제출 버튼이 보이면 거기서 제출
- 버튼이 없으면 **CloudShell**(콘솔 위쪽 `>_` 아이콘, 리전 서울)에서:
  ```
  aws bedrock get-use-case-for-model-access
  ```
  → 제출한 적이 없으면 오류나 빈 값. 아래 `form.json`을 만들고 제출 (계정 ID 넣지 않음, 회사·URL은 개인 프로젝트 정보로)
  ```
  cat > form.json <<'JSON'
  {
    "companyName": "LOV3 (personal project)",
    "companyWebsite": "https://<서비스 도메인>",
    "intendedUsers": "0",
    "industryOption": "Education",
    "otherIndustryOption": "",
    "useCases": "Extracting place names from Korean social media posts for an admin-only tool in a student dating-course project."
  }
  JSON
  ```
  ```
  aws bedrock put-use-case-for-model-access --form-data fileb://form.json
  ```
  ```
  aws bedrock get-use-case-for-model-access
  ```
  → 제출한 내용이 보이면 완료
- 반영까지 **15~20분** → 그 뒤 다시 테스트. 계정당 한 번이면 됨

**3. `AccessDeniedException` + 메시지에 `aws-marketplace:ViewSubscriptions` / `aws-marketplace:Subscribe`** (모델 첫 사용 시 Marketplace 구독)
Bedrock은 모델을 처음 호출할 때 **호출한 역할 권한으로** Marketplace 구독을 만든다. 실행 역할에는 이 권한을 평소에 두지 않으므로 잠깐만 준다.
1. IAM → 역할 → `lov3-ai-lambda-role` → 인라인 정책 생성 → JSON → 이름 `lov3-ai-marketplace-temp`
   ```json
   {
     "Version": "2012-10-17",
     "Statement": [
       {
         "Effect": "Allow",
         "Action": ["aws-marketplace:ViewSubscriptions", "aws-marketplace:Subscribe"],
         "Resource": "*"
       }
     ]
   }
   ```
2. ③-9의 `place` 테스트 → 성공 (계정 메일로 Marketplace 구독 안내 메일이 옴)
3. **`lov3-ai-marketplace-temp` 정책 삭제**
4. 다시 `place` 테스트 → 성공하면 끝 (구독은 계정에 남아 있어서 권한 없이도 호출됨)
- **모델마다 한 번** 필요: Haiku 5.5로 바꿀 때, Sonnet을 추가할 때 같은 순서 반복 (⑦)
- 구독은 월정액 없이 토큰 사용량만 청구 (⑧)

## ⑩ U4-4 시간표 글 정리 task 추가 (`timetable_parse`, 2026-12-09)
- **새 함수·IAM 없음**: 기존 `lov3-ai-dev`/`lov3-ai-prod`에 task만 추가. 실행 역할 `lov3-ai-lambda-role`이 이미 Haiku 4.5 global 프로필 호출을 허용하고, Spring의 호출 권한도 함수 단위라 그대로
- 순서 (dev 먼저, prod는 U4 배포 때 DEPLOY_ENV에서):
  1. Lambda → 함수 → **코드** 탭: 저장소 `lambda/lov3_ai/lambda_function.py` 전체를 붙여넣기 → **Deploy**
  2. **구성 → 환경 변수 → 편집 → 환경 변수 추가**: `MODEL_TIMETABLE_PARSE` = `global.anthropic.claude-haiku-4-5-20251001-v1:0` → 저장
  3. **테스트** 탭: `{"task":"ping"}` → body `models`에 `"timetable_parse": "global.anthropic.claude-haiku-4-5-20251001-v1:0"`
  4. **테스트** 탭: `{"task":"timetable_parse","mode":"text","text":"자료구조 김교수 월 09:00-10:15 공학관101 3학점"}` → `statusCode` 200, body `text`에 `{"courses":[{"name":"자료구조",...}]}`
  5. 실행 결과의 로그: `{"task": "timetable_parse", "model": ..., "inputTokens": ..., "outputTokens": ..., "ms": ...}`만 있고 붙여넣은 글·모델 출력이 없는지
- 제한 시간 30초·메모리 256MB·예약 동시성은 그대로 (같은 동시성을 나눠 씀)
- Spring 쪽 한도: 전체 하루 `ai.limit.timetable-text`(300), 회원당 `ai.limit.timetable-text-per-member`(10)

## ⑪ U4-5 시간표 사진 인식 (`timetable_parse`의 `mode: "image"`, 2026-12-09)
- **환경변수 추가 없음**: 사진도 `MODEL_TIMETABLE_PARSE`(Haiku 4.5, 이미지 입력 가능)를 같이 씀. IAM·동시성·제한 시간 그대로
- 순서 (dev 먼저):
  1. Lambda → `lov3-ai-dev` → **코드** 탭: 저장소 `lambda/lov3_ai/lambda_function.py` 전체를 붙여넣기 → **Deploy**
  2. **테스트** 탭: `{"task":"timetable_parse","mode":"image","format":"jpeg","image":"!!!"}` → `statusCode` 400, `{"error": "IMAGE_INVALID"}` (Bedrock 호출 없이 검사만, 비용 없음)
  3. 실제 사진 확인은 로컬 화면에서 (콘솔 테스트 이벤트에 base64 사진을 붙이기 번거로움)
  4. CloudWatch 로그에 `{"task": "timetable_parse", ..., "inputTokens": ...}`만 있고 base64·모델 출력이 없는지
- 사진 1장 입력 토큰은 대략 1,500~2,500 (긴 변 1600px 기준) → 글 붙여넣기보다 몇 배라서 한도를 따로 둠
- **사진만 다른 모델로 (선택, 2026-12-09)**: 환경변수 `MODEL_TIMETABLE_IMAGE`를 넣으면 사진(`mode: image`)만 그 모델을 씀, 없으면 `MODEL_TIMETABLE_PARSE`. `{"task":"ping"}`의 `models["timetable_parse:image"]`에 실제로 쓰는 모델이 보임
  - Sonnet 같은 **다른 모델로 바꾸려면 실행 역할 `lov3-ai-lambda-role`의 Bedrock 정책에 그 모델의 global 프로필 ARN과 foundation-model ARN을 먼저 추가**해야 함(②와 같은 방식). 안 하면 `AccessDeniedException` → 화면은 "지금은 사진을 읽을 수 없어요"
- **사진 출력 형식 변경 (2026-12-09)**: 사진은 과목 대신 표를 칸 그대로 옮긴 `{"header":[...],"rows":[[...]]}`를 냄(계산은 Spring). `maxTokens` 4000 (예시 포털 캡처 8행×7열은 출력 약 300~500토큰 예상, 꽉 찬 시간표도 4000이면 충분). 실제 출력 토큰은 CloudWatch 로그의 `outputTokens`로 확인
- **과목 칸 객체 + 목록형 (2026-12-09, 고려대 캡처)**: 격자형의 과목 칸은 `{"code","name","professor","room"}` 객체로(칸 안 줄 순서가 학교마다 달라서), 한 행이 한 과목인 목록형(수강신청 내역)은 `header`·`rows`를 빈 배열로 두고 `courses`(요일 글자 그대로, 교시는 `periods`)로 냄. Spring은 객체·문자열 칸, 목록형 header/rows 모두 처리. **콘솔에서는 코드만 다시 Deploy** (환경변수·IAM 그대로). `maxTokens` 4000 그대로 — 객체라 출력이 늘어나니 꽉 찬 시간표에서 `outputTokens`가 4000에 가까우면 알려 주기
- **schedule·col (2026-12-10)**: 글(`mode: text`)·사진 목록형은 강의시간을 `schedule`에 글자 그대로(times·periods는 비움, 계산은 Spring), 사진 격자형 과목 칸에 `col`(바로 위 머리글 글자). **콘솔에서는 코드만 다시 Deploy** (환경변수·IAM 그대로)

