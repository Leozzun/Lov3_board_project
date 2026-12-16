# S3 버킷·IAM 설정 (콘솔 순서)

결정 사항: EC2와 같은 개인 AWS 계정, 서울 리전(`ap-northeast-2`), 버킷 하나에 `dev/`·`prod/` 경로 분리,
비공개 버킷 + 1시간 서명 URL, 운영은 EC2 IAM 역할, 로컬은 `~/.aws` 프로필.

순서: ① 버킷 → ② 권한 정책 2개 → ③ EC2 역할 → ④ EC2 메타데이터 설정 → ⑤ 로컬 IAM 사용자 → ⑥ 결과 알려주기

---

## ① 버킷 만들기

S3 콘솔 → **Create bucket**

| 항목 | 값 |
|---|---|
| AWS Region | Asia Pacific (Seoul) `ap-northeast-2` |
| Bucket type | General purpose |
| Bucket name | 예: `lov3-uploads-<임의 문자열>` (전 세계에서 유일해야 함) |
| Object Ownership | **ACLs disabled** (기본값) |
| Block Public Access | **Block all public access 체크 유지** (기본값) |
| Bucket Versioning | Disable |
| Default encryption | SSE-S3 (기본값) |

- 버킷 정책·CORS는 설정하지 않음. 업로드는 서버를 거치고, 조회는 서명 URL이라 공개 설정이 필요 없음.
- `dev/`, `prod/` 폴더는 따로 만들지 않아도 됨. 첫 업로드 때 경로가 생김.

---

## ② 권한 정책 2개 만들기

IAM 콘솔 → Policies → **Create policy** → JSON 탭. `BUCKET_NAME`을 ①의 버킷 이름으로 바꿔서 붙여넣기.

**정책 1: `lov3-s3-prod`** (운영 서버용, `prod/` 경로만)
```json
{
  "Version": "2012-10-17",
  "Statement": [
    {
      "Effect": "Allow",
      "Action": ["s3:PutObject", "s3:GetObject", "s3:DeleteObject"],
      "Resource": "arn:aws:s3:::BUCKET_NAME/prod/*"
    }
  ]
}
```

**정책 2: `lov3-s3-dev`** (로컬 개발용, `dev/` 경로만)
```json
{
  "Version": "2012-10-17",
  "Statement": [
    {
      "Effect": "Allow",
      "Action": ["s3:PutObject", "s3:GetObject", "s3:DeleteObject"],
      "Resource": "arn:aws:s3:::BUCKET_NAME/dev/*"
    }
  ]
}
```

- 로컬 키가 유출돼도 운영 사진(`prod/`)에는 접근할 수 없게 나눈 것.
- 버킷 목록 조회(`ListBucket`) 권한은 앱에 필요 없어서 넣지 않음.

---

## ③ EC2 IAM 역할 만들고 연결

1. IAM 콘솔 → Roles → **Create role**
   - Trusted entity type: **AWS service**, Use case: **EC2**
   - Permissions: `lov3-s3-prod` 체크
   - Role name: `lov3-ec2-role`
2. EC2 콘솔 → 인스턴스 선택 → Actions → Security → **Modify IAM role** → `lov3-ec2-role` 선택 → Update IAM role

---

## ④ EC2 메타데이터 hop limit을 2로 (중요)

백엔드는 Docker 컨테이너 안에서 돌기 때문에, 컨테이너 → EC2 메타데이터 서버까지 네트워크 단계가 하나 더 있음.
기본값(1)이면 **컨테이너가 IAM 역할 자격 증명을 못 받아서 S3 호출이 실패**함.

EC2 콘솔 → 인스턴스 선택 → Actions → Instance settings → **Modify instance metadata options**
- Instance metadata service: Enabled
- IMDSv2: Required (기본값 유지)
- **Metadata response hop limit: `2`**

확인 (EC2에서, 한 줄씩):
```
TOKEN=$(curl -sX PUT http://169.254.169.254/latest/api/token -H "X-aws-ec2-metadata-token-ttl-seconds: 60")
```
```
curl -s -H "X-aws-ec2-metadata-token: $TOKEN" http://169.254.169.254/latest/meta-data/iam/security-credentials/
```
`lov3-ec2-role`이 출력되면 정상.

---

## ⑤ 로컬 개발용 IAM 사용자

1. IAM 콘솔 → Users → **Create user**
   - User name: `lov3-dev-local`
   - Provide user access to the AWS Management Console: **체크 안 함**
   - Permissions: Attach policies directly → `lov3-s3-dev`
2. 만든 사용자 → Security credentials → **Create access key** → Use case: Command Line Interface (CLI) → 키 2개 확인
3. 로컬 터미널:
   ```
   aws configure --profile lov3-dev
   ```
   Access key, Secret key 입력, Region `ap-northeast-2`, output `json`
4. 확인: `aws sts get-caller-identity --profile lov3-dev` → `lov3-dev-local`이 나오면 정상

- 키는 `~/.aws/credentials`에만 저장됨. 프로젝트 폴더·`.env`·채팅에 붙여넣지 말 것.
- 앱을 로컬에서 실행할 때는 환경변수 `AWS_PROFILE=lov3-dev`를 같이 줌 (2-5에서 `docs/DEPLOY_ENV.md`에 추가).

---

## ⑦ 임시 업로드 자동 삭제 (수명 주기 규칙, 4-4)

사진은 `tmp/{회원번호}/`에 먼저 올라가고, 사진 저장·장소 등록 때 `profile/`·`place/`로 복사됨.
저장하지 않고 떠난 업로드가 쌓이지 않게 `tmp/`를 1일 뒤 자동 삭제.

S3 콘솔 → 버킷 `lov3-uploads-47` → **Management** 탭 → **Create lifecycle rule**

| 항목 | 값 |
|---|---|
| Lifecycle rule name | `prod-tmp-1day` |
| Choose a rule scope | Limit the scope of this rule using one or more filters |
| Prefix | `prod/tmp/` |
| Lifecycle rule actions | **Expire current versions of objects** 체크 |
| Days after object creation | `1` |

같은 방법으로 하나 더: 이름 `dev-tmp-1day`, Prefix `dev/tmp/`.

- 버킷 버전 관리를 끈 상태(①)라 "noncurrent versions" 설정은 필요 없음.
- S3가 하루에 한 번 정도 몰아서 지우므로 실제 삭제는 1~2일 걸릴 수 있음.
- 확인: Management 탭에 두 규칙이 `Enabled`로 보이면 됨.

---

## ⑧ 본인확인 셀카 자동 삭제 (수명 주기 규칙, 5단계)

> **[기록용]** 2026-12-09 이후 본인확인을 꺼 둬서 셀카를 받지 않음(`feature.identity-verification=false`, 0a4dc44, SPEC 5-0). 이 수명 주기 규칙은 그대로 둠(다시 켤 때 필요).

셀카는 `verify/{회원번호}/`에 저장되고, 검수·만료·취소되면 서버가 바로 지운다(검수 안 되면 7일 뒤 만료 작업이 삭제).
서버가 놓친 경우를 위한 안전장치로 `verify/`를 8일 뒤 자동 삭제.

S3 콘솔 → 버킷 `lov3-uploads-47` → **관리** 탭 → **수명 주기 규칙 생성**

| 항목 | 값 |
|---|---|
| 수명 주기 규칙 이름 | `prod-verify-8days` |
| 규칙 범위 선택 | **하나 이상의 필터를 사용하여 이 규칙의 범위 제한** |
| 필터 유형 → 접두사 | `prod/verify/` |
| 수명 주기 규칙 작업 | **객체의 현재 버전 만료** 체크 |
| 객체 생성 후 경과 일수 | `8` |

**규칙 생성** 클릭. 같은 방법으로 하나 더: 이름 `dev-verify-8days`, 접두사 `dev/verify/`.

- 접두사 끝의 `/`를 빠뜨리지 말 것 (`prod/verify`만 쓰면 `prod/verify-backup/` 같은 다른 경로도 포함됨).
- 확인: 관리 탭 수명 주기 규칙 목록에 ⑦의 2개 + 이번 2개, 상태 **활성화됨**.

---

## ⑥ 끝나면 알려줄 것

- 버킷 이름
- ④의 확인 결과 (`lov3-ec2-role` 출력 여부)
- ⑤의 `get-caller-identity` 결과에서 사용자 이름만 (계정 번호·키는 보내지 않아도 됨)

비용: 사진 몇 GB 수준이면 월 몇백 원 수준. 서명 URL 조회도 GET 요청 요금만 발생.
