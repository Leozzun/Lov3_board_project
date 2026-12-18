# 환경변수와 비밀값

비밀값은 저장소에 커밋하지 않고 환경변수로만 받는다. (CLAUDE.md 작업 규칙 5)

---

## 1. GitHub Secrets (운영 배포)

`.github/workflows/deploy.yml`이 사용하는 값. GitHub 저장소 → Settings → Secrets and variables → Actions.

| 이름 | 용도 | 비고 |
|---|---|---|
| `SPRING_JWT_SECRET` | JWT 서명 키 | **32바이트 이상**. 없거나 짧으면 백엔드가 시작 단계에서 실패 |
| `MYSQL_URL` | 백엔드 → DB 접속 URL | |
| `MYSQL_USER` | 앱용 DB 계정 | |
| `MYSQL_PASSWORD` | 앱용 DB 비밀번호 | |
| `MYSQL_ROOT_PASSWORD` | MySQL 컨테이너 root 비밀번호 | **1단계에서 추가.** 아래 3번 주의 참고 |
| `MAIL_USERNAME` | 인증 메일 발송 Gmail 계정 (메일 전용 계정) | **3단계에서 추가.** 없으면 백엔드가 시작 단계에서 실패 |
| `MAIL_PASSWORD` | 위 계정의 Gmail **앱 비밀번호** (계정 비밀번호 아님) | **3단계에서 추가** |
| `DOCKER_USERNAME` | Docker Hub 사용자 이름 | |
| `DOCKER_ACCESS_TOKEN` | Docker Hub 토큰 | 빌드·푸시에만 사용 (`.env`에는 안 들어감) |
| `EC2_HOST` | 배포 서버 주소 | |
| `EC2_USERNAME` | 배포 서버 SSH 사용자 | |
| `EC2_PRIVATE_KEY` | 배포 서버 SSH 키 | |

새 비밀값을 추가할 때는 세 군데를 같이 고친다.
1. GitHub Secrets에 값 추가
2. `deploy.yml`의 ".env 파일 생성" 단계에 `echo "이름=${{ secrets.이름 }}" >> .env` 추가
3. `docker-compose.yml`에서 그 값을 쓰는 서비스의 `environment`에 `이름: ${이름}` 추가

JWT 키 생성 예: `openssl rand -base64 48`

---

## 2. 운영 컨테이너가 받는 환경변수

| 서비스 | 환경변수 | 쓰는 곳 |
|---|---|---|
| `db` (mysql) | `MYSQL_ROOT_PASSWORD`, `MYSQL_USER`, `MYSQL_PASSWORD` | MySQL 이미지 초기화 |
| `backend` | `SPRING_JWT_SECRET`, `MYSQL_URL`, `MYSQL_USER`, `MYSQL_PASSWORD`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `SPRING_PROFILES_ACTIVE=prod` | `application.properties`, `application-prod.properties` |

---

## 2-1. AWS S3 (2단계에서 추가, 환경변수·Secret 없음)

비밀값이 아니라서 설정 파일에 직접 적음. 콘솔 설정 순서는 `docs/AWS_S3_SETUP.md`.

| 설정 | 위치 | 값 |
|---|---|---|
| `aws.region` | `application.properties` | `ap-northeast-2` |
| `aws.s3.bucket` | `application.properties` | `lov3-uploads-47` |
| `aws.s3.url-expiration-minutes` | `application.properties` | `60` (서명 URL 유효 시간) |
| `aws.s3.prefix` | `application-dev.properties` / `application-prod.properties` | `dev` / `prod` |
| `aws.profile` | `application-dev.properties`만 | `lov3-dev` (`~/.aws`의 로컬 프로필) |

- 운영: `aws.profile`이 없으므로 EC2 IAM 역할(`lov3-ec2-role`)로 자격 증명을 받음. 서버에 AWS 키를 두지 않음.
  컨테이너에서 역할을 받으려면 EC2 메타데이터 hop limit이 2여야 함.
- 로컬: `aws configure --profile lov3-dev`로 만든 프로필을 앱이 직접 읽음. 별도 환경변수 필요 없음.

---

## 3. 주의: 운영 MySQL root 비밀번호

- **현재 운영 DB의 실제 root 비밀번호는 Secret 값과 다름(볼륨 생성 시점 값). 필요하면 ALTER USER로 맞출 것.**
- 이유: MySQL 이미지는 `MYSQL_ROOT_PASSWORD`를 데이터 볼륨(`mysql-data`)을 **처음 만들 때만** 읽는다. 볼륨이 이미 있으면 환경변수를 바꿔도 실제 비밀번호는 바뀌지 않는다.
- 예전 값은 git 히스토리에 남아 있다. 히스토리는 다시 쓰지 않기로 했으므로, 맞출 때는 새 값으로 바꾸는 것으로 대응한다.
- DB 컨테이너는 포트를 외부에 열지 않고 `mynet` 네트워크 안에서만 접근된다.

---

## 4. 로컬 개발 (dev 프로필)

앱을 실행하거나 테스트를 돌리려면 아래 환경변수가 필요하다.

| 환경변수 | 앱 실행 | 테스트(`./mvnw test`) |
|---|---|---|
| `SPRING_JWT_SECRET` | 필요 (32바이트 이상, 아무 값) | 불필요 — `src/test/resources/config/application.properties`의 테스트 전용 더미 값 사용 |
| `MYSQL_PASSWORD` | 필요 (로컬 MySQL `hong` 계정 비밀번호) | 필요 (`contextLoads`가 로컬 MySQL에 접속) |

- 터미널: `SPRING_JWT_SECRET=... MYSQL_PASSWORD=... ./mvnw spring-boot:run`
- IntelliJ: Run Configuration → Environment variables에 같은 값 입력
- 메일: dev 프로필은 실제로 보내지 않고 내용을 로그로 출력(`LogEmailSender`) → 인증 코드는 앱 로그에서 `[DEV 메일]`로 확인. 메일 환경변수 필요 없음
- S3 실제 업로드 확인(선택): `S3_IT=true MYSQL_PASSWORD=... ./mvnw test -Dtest=S3FileServiceIntegrationTest` — `dev/test/`에 올렸다가 지움
- 로컬 값도 커밋하지 않는다. `.env` 파일을 쓰면 `.gitignore`에 들어 있는지 먼저 확인.
- **시간표 AI 출력 원문 로그 (`timetable.ai.log-raw-output`, 2026-12-10)**: 사진·글 AI 정리에서 Spring이 받은 모델 출력 원문을 앱 로그에 `시간표 AI 출력 원문 (...)`으로 남김. **로컬 dev에서만 켜짐**(`application-dev.properties` true, 기본·`application-prod.properties` false). 과목 이름·교수·강의실이 로그에 남으니 로컬 로그만 보고 공유하지 않음. **운영(prod)에서는 절대 켜지 않음**: prod 프로필이면 설정을 true로 바꿔도 코드(`TimetableParseServiceImpl.rawOutputLogEnabled`)가 끄고 경고만 남김 (테스트 `TimetableRawOutputLogTest`)

---

## 5. 삭제된 비밀값

- LiveKit api-key / api-secret: 기능 삭제(1단계)와 함께 설정에서 제거. git 히스토리에 남아 있으므로 LiveKit 콘솔에서 키 폐기(사용자 담당).
- `application.properties`의 JWT 기본 secret, `application-dev.properties`의 DB 비밀번호, `docker-compose.yml`의 root 비밀번호: 환경변수로 변경(1단계).

---

## 6. 2-6 배포 절차: 사진을 로컬 디스크에서 S3로 이전

이 배포에서 Flyway `V2`가 DB의 `/images/파일명`을 `legacy/파일명`(S3 키)으로 바꾼다.
그 전에 기존 파일을 S3 `prod/legacy/`에 올려두고, 빠진 파일이 0개인지 확인한 뒤 배포한다.

EC2에서 root로, **한 줄씩** 실행. 순서를 지킬 것.

### 6-0. 변수 준비
```
BK=~/backup/$(date +%Y%m%d-%H%M) && mkdir -p $BK && echo $BK
```
```
VOL=$(docker volume ls -q | grep upload-images) && echo $VOL
```
```
D=$(docker inspect backend --format '{{ index .Config.Labels "com.docker.compose.project.working_dir" }}') && echo $D
```
```
U=$(grep DOCKER_USERNAME $D/.env | cut -d= -f2) && echo $U
```
- `VOL`은 업로드 볼륨 이름(예: `cicd-docker_upload-images`), `D`는 `docker-compose.yml`이 있는 폴더.
- 새 터미널을 열면 변수가 사라지므로 이 4줄을 다시 실행 (`BK`는 기존 폴더 경로를 직접 넣기: `ls ~/backup`).

### 6-1. 배포 전 백업 (저장 위치: EC2 `~/backup/<날짜-시각>/`)
DB 전체 덤프(데이터 포함). root 비밀번호가 Secret과 달라서 앱 계정(`MYSQL_USER`)으로 덤프:
```
docker exec mysql_db sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysqldump -u "$MYSQL_USER" --single-transaction --no-tablespaces --default-character-set=utf8mb4 jpa' | gzip > $BK/jpa-full.sql.gz
```
업로드 볼륨 tar:
```
docker run --rm -v $VOL:/data:ro -v $BK:/backup alpine:3.20 tar czf /backup/upload-images.tgz -C /data .
```
확인 (파일 크기가 0이 아니고, 덤프에 INSERT가 있고, tar에 파일이 21개 + `./`):
```
ls -lh $BK && gunzip -c $BK/jpa-full.sql.gz | grep -c "INSERT INTO" && tar tzf $BK/upload-images.tgz | wc -l
```
(선택) 서버 밖에도 보관 — S3 `prod/backup/` (비공개 버킷, IAM 역할 사용):
```
docker run --rm -v $BK:/backup:ro amazon/aws-cli:2.40.4 s3 cp /backup s3://lov3-uploads-47/prod/backup/$(basename $BK)/ --recursive --only-show-errors
```

### 6-2. 롤백용 이미지 태그 (지금 돌고 있는 버전을 보관)
```
docker tag $U/univ3-backend:latest $U/univ3-backend:rollback && docker tag $U/univ3-frontend:latest $U/univ3-frontend:rollback && docker images | grep rollback
```
- 배포 스크립트의 `docker image prune -f`는 태그 없는 이미지만 지우므로 `rollback` 태그는 남는다.
- 이미지 이름은 2026-12-16부터 `univ3-backend`·`univ3-frontend` (예전 `jwt-app`·`lov3-frontend`). 이름을 바꾼 첫 배포 전에는 29장 방식으로 예전 이미지에 새 이름의 `rollback` 태그를 붙인다.

### 6-3. 기존 사진을 S3 `prod/legacy/`에 업로드
```
docker run --rm -v $VOL:/data:ro amazon/aws-cli:2.40.4 s3 cp /data s3://lov3-uploads-47/prod/legacy/ --recursive --only-show-errors
```
- `s3 sync`는 버킷 목록 조회(`ListBucket`) 권한이 필요한데 운영 역할에는 없음 → `cp --recursive`로 전부 다시 올림(약 36MB). 같은 파일은 덮어써서 결과는 같음.
- 파일명은 볼륨에 있는 바이트 그대로 키가 됨(한글 NFC/NFD 그대로). **DB 값과 바이트가 다른 파일이 있을 수 있음** → 6-4에서 확인하고 6-4-0에서 보정.
- 지금 운영에서 `/images/...` 사진이 보인다고 바이트가 같은 것은 아님. `WebMvcConfig`가 볼륨에서 못 찾으면 jar 안의 `static/images`(git에서 온 NFC 파일명)에서 응답하기 때문.
  실제로 2026-12-06에 타임스탬프 없는 한글 샘플 사진 10개가 볼륨에는 NFD(자모 분리형), DB에는 NFC(완성형)라 볼륨 파일로는 키가 맞지 않았음.

### 6-4. 빠진 파일 0개 확인 (DB 값 ↔ S3 `prod/legacy/`)
DB가 참조하는 파일명 목록 만들기:
```
printf "SELECT SUBSTRING(profile_img, 9) FROM member WHERE profile_img LIKE '/images/%%' UNION SELECT SUBSTRING(place_img, 9) FROM place WHERE place_img LIKE '/images/%%';\n" > $BK/legacy-keys.sql
```
```
docker exec -i mysql_db sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql -N --default-character-set=utf8mb4 -u "$MYSQL_USER" jpa' < $BK/legacy-keys.sql > $BK/legacy-keys.txt && wc -l < $BK/legacy-keys.txt
```
(2026-12-06 배포 시점 18개) S3에 하나씩 있는지 확인:
```
docker run --rm -v $BK:/w:ro --entrypoint sh amazon/aws-cli:2.40.4 -c 'm=0; while IFS= read -r f; do aws s3api head-object --bucket lov3-uploads-47 --key "prod/legacy/$f" >/dev/null 2>&1 || { echo "MISSING: $f"; m=$((m+1)); }; done < /w/legacy-keys.txt; echo "missing=$m"'
```
- **`missing=0`이 아니면 배포하지 않는다.** 한글 파일명이면 대부분 NFC/NFD 차이 → 6-4-0으로 보정 후 6-4 확인을 다시 실행.

### 6-4-0. 한글 파일명 표기(NFC/NFD) 보정 — 6-4에서 missing이 나오면
볼륨 파일 중 DB 값과 **바이트는 다르지만 NFC로 맞추면 같은 이름**인 파일을 찾아, DB 값 그대로의 이름으로 `$BK/fix/`에 복사한다.
(이름이 이미 바이트까지 같은 파일은 건너뜀, 볼륨에 아예 없는 파일은 `NOT FOUND`로 표시)
```
docker run --rm -v $VOL:/data:ro -v $BK:/w python:3.12-alpine python3 -c '
import os, shutil, unicodedata as u
names = set(os.listdir("/data"))
by_nfc = {u.normalize("NFC", f): f for f in names}
os.makedirs("/w/fix", exist_ok=True)
n = 0
for key in open("/w/legacy-keys.txt", encoding="utf-8").read().splitlines():
    if not key or key in names:
        continue
    src = by_nfc.get(u.normalize("NFC", key))
    if src:
        shutil.copy2(os.path.join("/data", src), os.path.join("/w/fix", key))
        n += 1
        print("fix:", key)
    else:
        print("NOT FOUND:", key)
print("fixed =", n)'
```
→ `fix: <파일명>` 줄과 `fixed = <개수>`. `NOT FOUND`가 있으면 배포하지 않고 원인 확인.
보정한 파일을 DB 값 그대로의 키로 올리기:
```
docker run --rm -v $BK/fix:/fix:ro amazon/aws-cli:2.40.4 s3 cp /fix s3://lov3-uploads-47/prod/legacy/ --recursive --only-show-errors
```
그다음 6-4의 확인 명령(`missing=`)을 다시 실행해서 `missing=0` 확인.
- 이 명령은 macOS에서 시험할 때 파일 존재 확인(`os.path.exists`)이 NFC/NFD를 같은 이름으로 취급해 결과가 달랐음 → 디렉터리 목록과 바이트 비교(`key in names`)로 작성.

### 6-4-1. 호스트 Nginx 업로드 크기 한도 (한 번만)
Nginx 기본 한도는 1MB라서, 설정이 없으면 1MB 넘는 사진이 백엔드에 닿기 전에 막힌다(413 HTML).
백엔드 multipart 요청 한도(12MB)와 같게 맞춘다. 프론트 컨테이너 Nginx(`frontend/nginx.conf`)는 이번 배포로 12M이 적용됨.

요청 흐름: 브라우저 → **호스트 Nginx**(80/443, Let's Encrypt) → **프론트 컨테이너 Nginx**(호스트 8080 → 컨테이너 80) → 백엔드(8087).
두 Nginx 모두 한도가 있어야 함. 프론트 컨테이너 쪽은 `frontend/nginx.conf`로 배포되고, 호스트 쪽은 EC2에서 직접 설정.

실제로 적용된 설정 전체를 보고(`nginx -T`), 어느 파일의 어느 server 블록인지와 현재 한도를 확인:
```
sudo nginx -T 2>/dev/null | grep -nE "^# configuration file|server_name|listen|client_max_body_size"
```
- `# configuration file /etc/nginx/sites-enabled/default:` 아래에 `listen 443 ssl`과 도메인 `server_name`이 보이면 그 파일이 대상.
- `client_max_body_size`가 안 보이면 기본값 1m.
- `sites-enabled/default`는 `sites-available/default`를 가리키는 심볼릭 링크라서 `grep -rl`로는 못 찾을 수 있음 → 위처럼 `nginx -T`로 찾는다. 실제 파일 확인: `readlink -f /etc/nginx/sites-enabled/default`

백업 후, `listen 443 ssl`이 있는 server 블록 안에 `client_max_body_size 12M;` 한 줄 추가:
```
sudo cp "$(readlink -f /etc/nginx/sites-enabled/default)" $BK/nginx-default.bak && sudo nano "$(readlink -f /etc/nginx/sites-enabled/default)"
```
문법 확인 후 무중단 반영, 반영 확인:
```
sudo nginx -t && sudo systemctl reload nginx && sudo nginx -T 2>/dev/null | grep -n "client_max_body_size"
```
- 2026-12-06 적용 완료 (호스트 443 블록, 백업 `$BK/nginx-default.bak`).

### 6-5. 배포 직전: 6-3 → 6-4 → (missing이 있으면) 6-4-0 → 6-4를 한 번 더
6-1 이후 사용자가 새로 올린 사진이 있을 수 있으므로, 배포 요청 직전에 다시 실행한다.
1. 6-3 볼륨 업로드
2. 6-4 목록 다시 만들기(`legacy-keys.txt`) + 확인
3. missing이 있으면 6-4-0 보정 (`$BK/fix`를 지우고 다시: `rm -rf $BK/fix`) → 업로드 → 6-4 확인
4. `missing=0`이면 main 머지·배포

### 6-6. 배포 후 확인
Flyway V2 적용:
```
docker logs backend 2>&1 | grep -E "Migrating schema|Successfully applied|Started Univ3"
```
→ `Migrating schema `jpa` to version "2 - image path to s3 key"`, `Successfully applied 1 migration`, `Started ...`
```
docker exec mysql_db sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql -u "$MYSQL_USER" jpa -e "SELECT version, type, success FROM flyway_schema_history; SELECT COUNT(*) AS images_left FROM place WHERE place_img LIKE \"/images/%\"; SELECT COUNT(*) AS legacy FROM place WHERE place_img LIKE \"legacy/%\";"'
```
→ V1 BASELINE + V2 SQL success=1, `images_left` 0
API가 서명 URL을 주고, 그 URL로 받아지는지:
```
U1=$(curl -s localhost:8087/places | grep -o '"placeImg":"[^"]*' | head -1 | cut -d'"' -f4) && echo ${U1:0:80} && curl -s -o /dev/null -w "%{http_code} %{content_type}\n" "$U1"
```
→ `https://lov3-uploads-47.s3.ap-northeast-2.amazonaws.com/prod/legacy/...`, `200 image/...`
화면: 장소 사진·프로필 사진이 보이는지, 관리자 장소 사진 새로 올리기·내 프로필 사진 바꾸기가 되는지.
S3 권한 오류가 있는지:
```
docker logs backend 2>&1 | grep -iE "AccessDenied|Unable to load credentials|S3Exception" | tail -5
```
→ 아무것도 안 나와야 정상 (나오면 IAM 역할·hop limit 확인)

### 6-7. 롤백 (문제가 생기면) — 순서: ① DB 되돌리기 → ② 이전 이미지로 재시작
① V2 되돌리기 (`legacy/파일명` → `/images/파일명`, Flyway 기록에서 V2 삭제):
```
printf "UPDATE member SET profile_img = CONCAT('/images/', SUBSTRING(profile_img, 8)) WHERE profile_img LIKE 'legacy/%%';\nUPDATE place SET place_img = CONCAT('/images/', SUBSTRING(place_img, 8)) WHERE place_img LIKE 'legacy/%%';\nDELETE FROM flyway_schema_history WHERE version = '2';\n" > $BK/rollback-v2.sql && cat $BK/rollback-v2.sql
```
```
docker exec -i mysql_db sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql --default-character-set=utf8mb4 -u "$MYSQL_USER" jpa' < $BK/rollback-v2.sql
```
- `legacy/`는 7글자 → 8번째 글자부터가 파일명. V2 → 롤백을 거치면 원래 값과 바이트까지 같음(임시 MySQL 8.0에서 한글 NFC/NFD 포함 검증, 2026-12-06).
- **V2 기록 삭제(마지막 줄 DELETE)는 빼면 안 됨.** 값만 되돌리고 V2 기록이 남으면, 나중에 새 코드를 다시 배포할 때 Flyway가 V2를 "이미 적용됨"으로 보고 건너뛰어서 DB에 `/images/...`가 남고 사진이 깨진다.

①-확인 (②로 넘어가기 전에):
```
docker exec mysql_db sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql -u "$MYSQL_USER" jpa -e "SELECT version, type FROM flyway_schema_history; SELECT COUNT(*) AS legacy_left FROM place WHERE place_img LIKE \"legacy/%\"; SELECT COUNT(*) AS legacy_left FROM member WHERE profile_img LIKE \"legacy/%\";"'
```
→ `flyway_schema_history`에 version `1`(BASELINE) **한 줄만**, `legacy_left` 둘 다 0

② 이전 이미지로 재시작:
```
docker tag $U/univ3-backend:rollback $U/univ3-backend:latest && docker tag $U/univ3-frontend:rollback $U/univ3-frontend:latest && cd $D && docker compose up -d
```
주의:
- 배포 후 새로 올린 사진(`place/…`, `profile/…` 키)은 예전 코드가 보여주지 못함. 롤백 전에 확인:
  `SELECT place_id, place_img FROM place WHERE place_img LIKE 'place/%'; SELECT member_no, profile_img FROM member WHERE profile_img LIKE 'profile/%';`
- 롤백한 상태에서 main에 다시 푸시하면 새 코드가 배포되고 V2가 다시 실행됨. 롤백을 유지하려면 main에서 해당 커밋을 되돌린 뒤 푸시.
- 최후 수단 — ① 대신 6-1 덤프 전체 복원 (데이터가 6-1 시점으로 돌아감, 그 이후 가입·글·신청 변경은 사라짐):
  ```
  gunzip -c $BK/jpa-full.sql.gz | docker exec -i mysql_db sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql --default-character-set=utf8mb4 -u "$MYSQL_USER" jpa'
  ```
  덤프에는 테이블마다 `DROP TABLE` + 데이터가 들어 있어서 `flyway_schema_history`도 6-1 시점(V1 BASELINE만)으로 돌아감 → V2 기록이 따로 남지 않음. 복원 후에도 ①-확인으로 V1 한 줄인지 확인.

---

## 7. 2-7 배포 후 정리 (로컬 사진 경로 제거)

2-7부터 백엔드는 `/app/images` 볼륨을 쓰지 않는다(compose에서 마운트 제거). **2-6 이전 버전으로의 롤백(6-7)은 더 이상 불가** — 예전 코드는 이 볼륨 마운트가 있어야 사진을 보여줌.

### 7-1. 배포 확인
```
docker inspect backend --format '{{range .Mounts}}{{.Name}} {{end}}'
```
→ 아무것도 안 나와야 함 (`upload-images` 연결 해제)
```
curl -s -o /dev/null -w "%{http_code}\n" localhost:8087/images/test.jpg
```
→ `401` (경로 자체가 없어서 로그인 필요 응답. 예전처럼 파일을 주지 않음)
사이트: 장소·프로필 사진이 지금처럼 보이는지(S3 서명 URL), 사진 업로드가 되는지.

### 7-2. 롤백용 이미지 삭제 (7-1 확인 후)
6-0의 `U` 변수가 필요 (`U=$(grep DOCKER_USERNAME $D/.env | cut -d= -f2)`):
```
docker images | grep rollback
```
```
docker image rm $U/univ3-backend:rollback $U/univ3-frontend:rollback && docker image prune -f && df -h /
```
- `rm`은 태그만 떼고, 다른 태그가 없는 이미지 데이터는 `prune`이 지움.

### 7-3. 예전 업로드 볼륨 삭제 — 3단계 시작할 때 (지금은 하지 않음)
사본이 남아 있는지 먼저 확인:
```
ls -lh ~/backup/*/upload-images.tgz
```
```
VOL=$(docker volume ls -q | grep upload-images) && echo $VOL && docker volume rm $VOL
```
- 컨테이너에 연결돼 있으면 `volume is in use` 오류가 나며 지워지지 않음 → 7-1에서 연결 해제를 먼저 확인.

---

## 8. 3-1 배포 전후 확인 (이메일 인증 코드)

### 8-1. 배포 전: 호스트 Nginx가 진짜 사용자 IP를 넘기는지 (IP별 발송 제한에 필요)
요청 흐름이 호스트 Nginx → 프론트 컨테이너 Nginx → 백엔드라서, 백엔드는 `X-Forwarded-For` 헤더로 사용자 IP를 찾는다
(`server.forward-headers-strategy=native`: Tomcat이 내부망 프록시를 건너뛰고 첫 외부 IP를 사용 → 헤더 위조는 무시됨).
호스트 Nginx가 이 헤더를 붙이지 않으면 모든 요청이 Docker 내부 IP로 보여서 **IP 제한이 꺼진 채로 동작**한다(사이트 전체 차단은 안 되게 막아둠, 경고 로그만 남음).
```
sudo nginx -T 2>/dev/null | grep -nE "^# configuration file|listen|proxy_pass|X-Forwarded-For"
```
- 443 server 블록의 `proxy_pass http://...:8080` 근처에 `proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;`가 있으면 됨.
- 없으면 그 `location` 안에 위 한 줄 추가 → `sudo nginx -t && sudo systemctl reload nginx` (6-4-1과 같은 파일)
- 2026-12-06 확인: 443 블록 location에 이미 있음(`proxy_pass` 바로 아래). 추가 작업 없음.
- IP 제한 횟수는 `application.properties`의 `email-verification.ip-hourly-limit`(기본 30), `email-verification.ip-daily-limit`(기본 100). 바꾸려면 값 수정 후 재배포.

### 8-2. 배포 후
백엔드가 메일 설정을 받고 떴는지 (`MAIL_USERNAME`이 없으면 `Could not resolve placeholder 'MAIL_USERNAME'`로 시작 실패):
```
docker logs backend 2>&1 | grep -E "Started Univ3|MAIL_|Migrating schema|Successfully applied"
```
→ `Migrating schema ... "3 - email verification"`, `Started ...`
실제 발송 확인 (본인 메일 주소로, 1분에 1번·하루 5번 제한 있음):
```
curl -s -X POST localhost:8087/members/email-verifications -H "Content-Type: application/json" -d '{"email":"본인메일@example.com"}'
```
→ `{"message":"인증 코드를 보냈어요..."}` + 메일 도착. 실패하면 `docker logs backend 2>&1 | grep -A3 "인증 메일 발송 실패"`
(Gmail 앱 비밀번호가 틀리면 `AuthenticationFailedException`)
사용자 IP가 제대로 기록되는지 — **내 공인 IP와 백엔드에 기록된 IP 비교**:
1. 내 맥(브라우저를 쓰는 PC)에서 내 공인 IP 확인: `curl -s https://checkip.amazonaws.com`
2. 같은 PC의 브라우저에서 인증 코드를 보냄 (3-2 가입 화면 전이면 브라우저 개발자도구 Console에서:
   `fetch('/api/members/email-verifications',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({email:'본인메일@example.com'})}).then(r=>r.json()).then(console.log)`)
3. EC2에서 기록된 IP 확인:
```
docker exec mysql_db sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql -u "$MYSQL_USER" jpa -e "SELECT request_ip, reg_date FROM email_verification ORDER BY verification_id DESC LIMIT 3;"'
```
→ 브라우저로 보낸 행의 `request_ip`가 1번의 공인 IP와 **같으면 정상**. `172.`·`10.`·`127.`로 시작하면 진짜 IP를 못 찾은 것(8-1 확인).
   EC2 안에서 curl로 보낸 행은 서버 안에서 보낸 것이라 내부 IP(`127.0.0.1` 등)로 찍히는 게 정상.
```
docker logs backend 2>&1 | grep "IP 제한을 건너뜀" | tail -3
```
→ 브라우저 요청에 대해 이 경고가 나오면 8-1 확인

---

## 9. 3-2 배포 전후 확인 (가입 입력 확장, V4)

### 9-1. 배포 직전: 닉네임 중복·길이 확인 (V4가 닉네임에 unique 제약을 검)
중복이 있으면 V4가 실패하고 **백엔드가 시작되지 않는다.** (MySQL DDL은 롤백되지 않아 `flyway_schema_history`에 실패 기록이 남음 → 수동 정리 필요)
```
docker exec mysql_db sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql -u "$MYSQL_USER" jpa -e "SELECT name, COUNT(*) FROM member GROUP BY name HAVING COUNT(*) > 1;"'
```
→ 아무것도 안 나와야 배포 (2026-12-06 확인 시 중복 0명)

### 9-2. 배포 후
```
docker logs backend 2>&1 | grep -E "Migrating schema|Successfully applied|Started Univ3"
```
→ `"4 - member signup fields"` 적용, `Started ...`
```
docker exec mysql_db sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql -u "$MYSQL_USER" jpa -e "SHOW INDEX FROM member WHERE Key_name = \"uk_member_name\"; SHOW TABLES LIKE \"member_agreement\";"'
```
→ `uk_member_name` 인덱스와 `member_agreement` 테이블이 보이면 정상
사이트에서: 회원가입(이메일 인증 → 가입) → 로그인. 받은 메일의 보내는 사람이 **UNIV3**로 보이는지, 본문이 정상인지.
가입 기록 확인 (방금 가입한 아이디로):
```
docker exec mysql_db sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql -u "$MYSQL_USER" jpa -e "SELECT a.agreement_type, a.agreement_version, a.agree_date FROM member_agreement a JOIN member m ON a.member_no = m.member_no ORDER BY a.agreement_id DESC LIMIT 3;"'
```
→ 약관 3종, 버전 `v1`

### 9-3. V4가 실패했을 때 (9-1을 건너뛰어 중복이 있었던 경우)
1. 중복 닉네임을 관리자가 정리 (`UPDATE member SET name = ... WHERE member_no = ...`)
2. 실패 기록 삭제: `DELETE FROM flyway_schema_history WHERE version = '4' AND success = 0;`
3. V4의 첫 ALTER(`member`)는 하나의 문장이라 통째로 실패했으므로 그대로 재시도 가능 → `docker compose restart backend`

---

## 10. 3-3 배포 후 확인 (회원 상태·생년월일 입력, V5)

```
docker logs backend 2>&1 | grep -E "Migrating schema|Started Univ3"
```
→ `"5 - member status"` 적용, `Started ...`
```
docker exec mysql_db sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql -u "$MYSQL_USER" jpa -e "SELECT status, COUNT(*) FROM member GROUP BY status; SELECT COUNT(*) AS no_birth_date FROM member WHERE birth_date IS NULL AND role <> \"ROLE_ADMIN\";"'
```
→ 기존 회원은 모두 `ACTIVE`. `no_birth_date` = 다음 로그인 때 생년월일 입력 화면으로 가는 회원 수

동작이 바뀌는 점:
- **배포 직후 모든 사용자의 요청이 DB에서 회원 상태를 확인**함 (요청당 회원 조회 1번). 정지·탈퇴·삭제된 회원의 토큰은 만료 전이어도 바로 401.
- 생년월일이 없는 기존 회원(관리자 제외)은 로그인하면 생년월일 입력 화면으로 이동하고, 입력 전에는 쓰기 요청이 403.
- 게시글 상세에서 없는 글의 응답이 400 → 404로 바뀜.

사이트에서 확인:
1. 생년월일 없는 기존 계정으로 로그인 → 입력 화면 → 입력 후 홈으로
2. 관리자 화면에서 테스트 계정 정지 → 그 계정으로 로그인하면 "이용이 정지된 계정이에요..." 안내, 그 계정의 게시글이 목록에서 사라짐(관리자에게는 보임) → 해제

---

## 11. 3-4 배포 후 확인 (탈퇴 익명화, V6)

```
docker logs backend 2>&1 | grep -E "Migrating schema|Started Univ3"
```
→ `"6 - member withdraw"` 적용, `Started ...`
```
docker exec mysql_db sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql -u "$MYSQL_USER" jpa -e "SHOW COLUMNS FROM member LIKE \"withdraw_date\"; SHOW TABLES LIKE \"blocked_email\";"'
```
동작이 바뀌는 점:
- 탈퇴(본인·관리자 강제)가 **하드 삭제 → 익명화**로 바뀜. 회원 행은 `withdrawn_<번호>`로 남고 개인정보는 NULL. **게시글과 데이트 신청은 삭제**.
- 생년월일을 입력하지 않은 회원도 탈퇴 가능 (생년월일 입력 화면 아래 "회원 탈퇴").
- 본인 탈퇴 API가 `DELETE /members/my` → `POST /members/my/withdraw`(비밀번호 필요)로 바뀜. 예전 API는 없음.
- 정지 상태에서 강제 탈퇴된 회원의 이메일은 해시로 `blocked_email`에 남아 같은 이메일로 재가입 불가.

사이트에서 확인 (테스트 계정으로):
1. MyPage → 회원 탈퇴 → 비밀번호 입력 → 탈퇴 → 로그아웃되고 예전 아이디로 로그인 불가
2. 그 계정이 쓴 게시글이 목록에서 사라졌는지
3. 관리자 화면에서 그 회원이 "탈퇴"로 보이고 버튼이 없는지
```
docker exec mysql_db sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql -u "$MYSQL_USER" jpa -e "SELECT member_no, id, name, email, status, withdraw_date FROM member WHERE status = \"WITHDRAWN\" ORDER BY withdraw_date DESC LIMIT 3;"'
```
→ `id`·`name`이 `withdrawn_<번호>`, `email` NULL

---

## 12. 4-1 배포 후 확인 (활동 지역·온보딩, V7·V8)

> **[기록용]** 2026-12-09 이후 회원 활동 지역은 없음(온보딩 단계·화면·API 삭제, U1, 9379cf8·7384d57). `region` 표는 학교의 지역으로 씀 (SPEC 4장).

```
docker logs backend 2>&1 | grep -E "Migrating schema|Started Univ3"
```
→ `"7 - region"`, `"8 - region incheon seohae"` 적용, `Started ...`
```
docker exec mysql_db sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql -u "$MYSQL_USER" jpa -e "SELECT sido, COUNT(*) FROM region GROUP BY sido;"'
```
→ 서울특별시 25, 인천광역시 11, 경기도 31 (인천에 `서해구`가 있고 `서구`는 없음)
```
curl -s localhost:8087/regions | head -c 200
```
→ `[{"regionId":1,"sido":"서울특별시","sigungu":"종로구","name":"서울 종로구"}, ...`
사이트:
1. 새로 가입 → 자동 로그인 → `/onboarding`에서 성별(확인창) → 활동 지역 → 홈
2. 기존 계정 로그인 → 빠진 단계만(성별이 있으면 지역만) → 홈. 온보딩 중 다른 메뉴로 이동되지 않는지
3. MyPage에서 활동 지역 변경
- 배포 전에 이미 로그인해 있던 브라우저는 다시 로그인해야 온보딩이 시작됨 (로그인 응답으로 단계를 받음)

---

## 13. 백엔드 메모리 (JVM 최대 힙)

- `docker-compose.yml`의 backend `JAVA_TOOL_OPTIONS`에 `-Xmx512m -XX:+ExitOnOutOfMemoryError` (4-4)
  - 서버 메모리 1.9GB(+ 스왑 2GB, 2026-12-07 추가)에서 MySQL·Nginx와 같이 실행하므로 최대 힙을 명시
  - 메모리가 부족하면(OutOfMemoryError) 이상한 상태로 계속 돌지 않고 바로 종료 → `restart: unless-stopped`로 재시작
- 사진 처리는 동시 2장, 긴 변 2160px 이하로 줄여 읽어서 1장 약 20~40MB 안쪽 (`ImageProcessor`)

OOM으로 재시작이 반복되는지 확인:
```
docker ps --filter name=backend --format "{{.Names}} {{.Status}}"
```
→ `Up X hours`면 정상. `Up 30 seconds`처럼 짧거나 `Restarting`이면 재시작 반복 의심
```
docker logs backend 2>&1 | grep -i OutOfMemory | tail -5
```
→ 아무것도 안 나와야 정상
```
docker inspect backend --format '{{.RestartCount}}'
```
→ 재시작 횟수 (배포 직후 0)
적용 확인: `docker exec backend sh -c 'echo $JAVA_TOOL_OPTIONS'` → `-Xmx512m` 포함


---

## 14. 4-4 배포 후 사진 정리 (재처리 → 백업 정리 → 안 쓰는 객체 삭제)

4-4부터 새 사진은 올릴 때 리사이즈·EXIF/GPS 제거를 거치지만, 그 전에 올라간 사진(`legacy/`, `profile/`, `place/`)에는 위치 정보 등 메타데이터가 남아 있을 수 있다.
아래 순서대로 한 번 정리한다. EC2에서 root로, **한 줄씩**.

### 14-0. 4-4 전체 순서
| 순서 | 할 일 | 어디서 |
|---|---|---|
| 1 | 수명 주기 규칙 `prod/tmp/`·`dev/tmp/` 1일 (14-1) | S3 콘솔 |
| 2 | 배포 전 DB 덤프 (아래) | EC2 |
| 3 | main 머지 → GitHub Actions 배포 | 사용자 요청 시 |
| 4 | 배포 확인: V9, 사진 행 수, 메모리 설정 (아래) | EC2 |
| 5 | 사이트 확인: 내 사진 올리기·순서·삭제, 장소 사진 등록 (아래) | 브라우저 |
| 6 | 재처리 전 원본 백업 (14-2) → 재처리 (14-3) → 결과 확인 (14-4) | EC2 |
| 7 | 백업 정리 (14-5) | EC2 + S3 콘솔 |
| 8 | 안 쓰는 객체 대조 삭제 (14-6) | EC2 + CloudShell |

2) 배포 전 DB 덤프 (V9가 `member_photo`를 만들고 `profile_img`를 옮김. 문제 시 되돌리기용):
```
PRE=~/backup/$(date +%Y%m%d-%H%M)-pre44 && mkdir -p $PRE && echo $PRE
```
```
docker exec mysql_db sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysqldump -u "$MYSQL_USER" --single-transaction --no-tablespaces --default-character-set=utf8mb4 jpa' | gzip > $PRE/jpa-pre-4-4.sql.gz && ls -lh $PRE
```
- 파일 이름이 `jpa-full.sql.gz`가 아니라서 14-5의 정리 대상이 아님. 4-4 운영 확인이 끝나면 직접 삭제(`rm -r $PRE`).

4) 배포 확인:
```
docker logs backend 2>&1 | grep -E "Migrating schema|Started Univ3"
```
→ `"9 - member photo"` 적용, `Started ...`
```
docker exec mysql_db sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql -u "$MYSQL_USER" jpa -e "SELECT (SELECT COUNT(*) FROM member WHERE profile_img IS NOT NULL AND profile_img <> \"\") AS profile_img, (SELECT COUNT(*) FROM member_photo) AS photos;"'
```
→ 두 숫자가 같아야 함 (기존 프로필 사진이 대표 사진으로 옮겨짐)
```
docker exec backend sh -c 'echo $JAVA_TOOL_OPTIONS'
```
→ `-Xmx512m -XX:+ExitOnOutOfMemoryError` 포함 (13장)

5) 사이트 확인:
1. MyPage → 내 프로필: 예전 프로필 사진이 대표로 보임
2. 사진 2장 이상 한 번에 올리기 → 순서 바꾸기·대표로·삭제(확인창)
3. 게시글 상세에서 작성자 이름 → 프로필 창: 로그인하면 사진 목록, 로그아웃하면 "로그인하면 사진을 볼 수 있어요"
4. 관리자: 장소 등록·수정에서 사진 올리기
5. 배포 전에 열어 둔 화면은 새로고침 (예전 화면은 `PUT /members/my`로 사진을 보내서 저장되지 않음)

### 14-1. S3 수명 주기 규칙 (배포 전, 한 번만)
`docs/AWS_S3_SETUP.md` ⑦ — `prod/tmp/`, `dev/tmp/` 1일 뒤 자동 삭제.

### 14-2. 재처리 전 백업 (DB가 참조하는 사진만 `prod/backup/originals/`로 복사)
운영 역할에는 목록 조회 권한이 없어서 DB에서 키 목록을 뽑아 하나씩 복사한다.
```
BK=~/backup/$(date +%Y%m%d-%H%M)-photos && mkdir -p $BK && echo $BK
```
```
printf "SELECT image_key FROM member_photo UNION SELECT place_img FROM place WHERE place_img IS NOT NULL AND place_img <> '';\n" > $BK/photo-keys.sql
```
```
docker exec -i mysql_db sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql -N --default-character-set=utf8mb4 -u "$MYSQL_USER" jpa' < $BK/photo-keys.sql > $BK/photo-keys.txt && wc -l < $BK/photo-keys.txt
```
```
docker run --rm -v $BK:/w:ro --entrypoint sh amazon/aws-cli:2.40.4 -c 'n=0; f=0; while IFS= read -r k; do aws s3 cp "s3://lov3-uploads-47/prod/$k" "s3://lov3-uploads-47/prod/backup/originals/$k" --only-show-errors && n=$((n+1)) || { echo "FAIL: $k"; f=$((f+1)); }; done < /w/photo-keys.txt; echo "backup=$n failed=$f"'
```
→ `failed=0` 확인 (키 수와 `backup` 수가 같아야 함)

### 14-3. 재처리 (관리자 API, EC2 안에서 직접 호출)
Nginx를 거치면 처리 시간이 길 때 끊길 수 있어서 `localhost:8087`로 직접 호출한다. (로컬 dev 17장 기준 약 15초)
관리자 비밀번호는 기록에 남지 않게 입력받기:
```
read -s -p "관리자 비밀번호: " PW; echo
```
```
TOKEN=$(curl -s -D - -o /dev/null -X POST localhost:8087/login --data-urlencode "username=admin" --data-urlencode "password=$PW" | grep -i '^authorization:' | awk '{print $3}' | tr -d '\r') && unset PW && echo ${TOKEN:0:12}...
```
(`admin` 자리는 실제 관리자 아이디) 먼저 대상 확인 (`dryRun=true`, 아무것도 바꾸지 않음):
```
curl -s -X POST -H "Authorization: Bearer $TOKEN" "localhost:8087/admin/images/reprocess?dryRun=true" | head -c 800; echo
```
→ `"total"`, `"processed"`(처리할 키), `"skipped"`, `"failed"` 확인. 실행:
```
curl -s -X POST -H "Authorization: Bearer $TOKEN" "localhost:8087/admin/images/reprocess?dryRun=false" > $BK/reprocess.json && grep -o '"failed":\[[^]]*\]' $BK/reprocess.json
```
→ `"failed":[]`면 성공. 실패 키가 있으면 `reason` 확인(없는 키는 `S3Exception ... 403`).

### 14-4. 결과 확인
다시 `dryRun=true` → 모두 `skipped`, `processed`는 빈 목록이어야 함:
```
curl -s -X POST -H "Authorization: Bearer $TOKEN" "localhost:8087/admin/images/reprocess?dryRun=true" | grep -o '"processed":\[[^]]*\]'
```
사진 한 장의 메타데이터 확인 (`KEY`는 photo-keys.txt의 한 줄):
```
KEY=$(head -1 $BK/photo-keys.txt) && echo $KEY
```
```
docker run --rm -e KEY="$KEY" --entrypoint sh amazon/aws-cli:2.40.4 -c 'aws s3 cp "s3://lov3-uploads-47/prod/$KEY" /tmp/a.jpg --only-show-errors && grep -c Exif /tmp/a.jpg; aws s3api head-object --bucket lov3-uploads-47 --key "prod/$KEY" --query Metadata'
```
→ `0`과 `{"lov3-processed": "1"}`. 사이트에서 회원·장소 사진이 정상으로 보이는지(회전 방향 포함).

### 14-5. 백업 정리 (원본·예전 백업에도 GPS가 남아 있으므로 확인 후 삭제)
1) 재처리 전 원본 백업 (`prod/backup/originals/`):
```
docker run --rm -v $BK:/w:ro --entrypoint sh amazon/aws-cli:2.40.4 -c 'n=0; while IFS= read -r k; do aws s3 rm "s3://lov3-uploads-47/prod/backup/originals/$k" --only-show-errors && n=$((n+1)); done < /w/photo-keys.txt; echo "deleted=$n"'
```
2) 2-6 때 EC2에 만든 업로드 볼륨 tar:
```
ls -lh ~/backup/*/upload-images.tgz
```
```
rm ~/backup/*/upload-images.tgz && ls ~/backup/*/
```
3) 2-6 때 S3에 올린 백업 `prod/backup/<날짜>/` (6-1의 선택 단계를 했다면): 목록 조회 권한이 없으므로 **S3 콘솔**에서 `prod/backup/` 열기 → `<날짜-시각>` 폴더 선택 → Delete. (`originals/`가 남아 있으면 같이 삭제)
- 같은 폴더의 DB 덤프(`jpa-full.sql.gz`)도 개인정보가 들어 있다. 2-6 롤백 기간이 끝났으므로 필요 없으면 같이 삭제(EC2 `~/backup/*/jpa-full.sql.gz` 포함).

### 14-6. DB가 안 쓰는 `profile/`·`place/`·`legacy/` 객체 찾아서 삭제
4-4 이전에 사진을 바꾸면서 남은 객체는 재처리 대상(DB가 참조하는 키)이 아니라 메타데이터가 그대로 남아 있다.
목록 조회가 필요하므로 **AWS 콘솔의 CloudShell**(콘솔 오른쪽 위 `>_` 아이콘, 네 콘솔 권한으로 실행)에서 진행.

1) EC2에서 DB 키 목록을 새로 뽑고 시각 기록 (이 시각 이후에 올라온 객체는 지우지 않음):
```
docker exec -i mysql_db sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql -N --default-character-set=utf8mb4 -u "$MYSQL_USER" jpa' < $BK/photo-keys.sql > $BK/db-keys.txt && date -u +%Y-%m-%dT%H:%M:%SZ && cat $BK/db-keys.txt
```
2) CloudShell에 `db-keys.txt` 만들기: Actions → Upload file로 올리거나, `cat > db-keys.txt`로 붙여넣고 Ctrl+D.
3) CloudShell에서 S3 목록과 비교 (`CUTOFF`는 1)에서 출력된 시각):
```
CUTOFF=2026-12-08T00:00:00Z
```
```
aws s3api list-objects-v2 --bucket lov3-uploads-47 --prefix prod/ --query 'Contents[].[Key,LastModified]' --output json > all.json
```
```
python3 -c "
import json, os
cutoff = os.environ.get('CUTOFF') or '$CUTOFF'
db = set(l.rstrip('\n') for l in open('db-keys.txt', encoding='utf-8') if l.strip())
for key, modified in json.load(open('all.json')):
    k = key[len('prod/'):]
    if k.startswith(('profile/', 'place/', 'legacy/')) and k not in db and modified < cutoff:
        print(k)
" | sort > orphans.txt && wc -l < orphans.txt && cat orphans.txt
```
4) 목록을 눈으로 확인한 뒤 삭제:
```
while IFS= read -r k; do aws s3 rm "s3://lov3-uploads-47/prod/$k"; done < orphans.txt
```
- `tmp/`는 수명 주기 규칙이 지우므로 제외. `backup/`은 14-5에서 정리.
- 비교는 바이트 단위라 한글 파일명(NFC/NFD)도 DB 값과 정확히 같은 키만 "사용 중"으로 본다. 2-6 보정 때 DB 값 그대로 올렸으므로 사용 중인 사진은 목록에 나오지 않아야 함 → 사용 중인 사진이 보이면 삭제하지 말고 확인.

---

## 15. 4-2 배포 후 확인 (프로필 항목·취향 태그, V10)

> **[기록용]** 2026-12-09 이후 "원하는 데이트"(`wanted_date`)는 없음(U1, 9379cf8·7384d57), 게시글은 로그인해야 보임(08139f9). 한 줄 메시지·자기소개·취향 태그는 지금도 씀 (SPEC 3장).

```
docker logs backend 2>&1 | grep -E "Migrating schema|Started Univ3"
```
→ `"10 - profile fields taste tag"` 적용, `Started ...`
```
docker exec mysql_db sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql -N --default-character-set=utf8mb4 -u "$MYSQL_USER" jpa -e "SELECT COUNT(*) FROM taste_tag; SELECT COLUMN_NAME, CHARACTER_MAXIMUM_LENGTH FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=\"jpa\" AND TABLE_NAME=\"member\" AND COLUMN_NAME IN (\"introduce\",\"headline\",\"wanted_date\");"'
```
→ 태그 18, introduce 500, headline 40, wanted_date 200
```
curl -s localhost:8087/tags | head -c 200; echo
```
→ `[{"tagId":1,"name":"카페","sortOrder":1,"active":true}, ...`
사이트:
1. MyPage가 "내 프로필" 탭으로 열림 → 소개(한 줄 메시지·자기소개), 취향 태그, 원하는 데이트 카드 저장
2. 연락처 형태(예: `카톡 abc123`, `010-1234-5678`)는 거부, `인스타 감성 카페`는 저장됨
3. 프로필 미리보기·게시글 작성자 창: 로그아웃 상태에서도 한 줄 메시지는 보이고 태그·자기소개는 안 보임
4. 관리자 페이지 아래 "취향 태그": 추가·이름 변경·숨김·순서 변경 → 숨긴 태그는 프로필에서 빠짐
5. 새로 가입 → 필수 단계 뒤 선택 단계(한 줄 메시지 → 태그 → 사진), "나중에 하기"로 넘어가기

---

## 16. 4-3 배포 (연락처 암호화, V11)

> **[기록용]** 2026-12-10 이후 연락처 기능은 없음 (U5-5, 0f72920). 코드에 `contact.encryption-key`·`CONTACT_ENCRYPTION_KEY` 참조가 없으므로 이 장의 절차는 더 이상 하지 않는다. 운영 적용·Secret 정리는 28장.

### 16-0. 순서: **Secret 먼저 → 머지**
운영은 `CONTACT_ENCRYPTION_KEY`가 없으면 백엔드가 시작하지 않는다(`contact.encryption-key` 오류 → 재시작 반복 → 사이트 중단).
GitHub Actions가 Secret 값을 EC2 `.env`에 쓰므로, **Secret을 넣은 뒤에** main에 머지한다.

1. 키 만들기 (로컬 터미널, 한 번만):
```
openssl rand -base64 32
```
2. 출력된 값을 **비밀번호 관리자에 먼저 저장** (GitHub Secret은 나중에 값을 다시 볼 수 없음. 키를 잃으면 저장된 연락처를 풀 수 없음)
3. GitHub 저장소 → Settings → Secrets and variables → Actions → **New repository secret**: 이름 `CONTACT_ENCRYPTION_KEY`, 값은 1)의 출력
4. 그다음 main 머지 → 배포

- 채팅·문서·커밋에 키를 붙여넣지 말 것.
- 로컬(dev)과 테스트는 `application-dev.properties`의 고정 테스트 키를 쓰므로 환경변수가 필요 없음. 이 키는 공개 저장소에 있으므로 실제 연락처에 쓰면 안 됨(운영은 prod 프로필이라 쓰이지 않음).

### 16-1. 배포 후 확인
```
docker logs backend 2>&1 | grep -E "Migrating schema|Started Univ3|encryption-key"
```
→ `"11 - member contact"` 적용, `Started ...`, `encryption-key` 오류 없음
```
docker exec backend sh -c 'test -n "$CONTACT_ENCRYPTION_KEY" && echo "key set" || echo "key MISSING"'
```
→ `key set` (값은 출력하지 않음)

사이트: MyPage → 내 프로필 → 연락처 카드에서 카카오톡 ID 저장 → 새로고침 후 그대로 보이는지. 그다음 DB에 암호문으로 저장됐는지:
```
docker exec mysql_db sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql -N -u "$MYSQL_USER" jpa -e "SELECT member_no, LEFT(kakao_id, 3), LEFT(instagram_id, 3), reveal_type FROM member_contact;"'
```
→ `v1:`로 시작 (평문이 보이면 안 됨)

### 16-2. 백엔드가 시작하지 않을 때
`docker logs backend`에 `contact.encryption-key`가 보이면 Secret이 없거나 값이 32바이트(base64 44자)가 아님 → Secret을 고치고 GitHub Actions에서 마지막 배포를 **Re-run**.

### 16-3. 키 관리
- 운영(prod)에서 키가 dev 고정 키(`application-dev.properties`의 값)와 같으면 시작하지 않는다 (`dev 고정 키를 쓸 수 없어요` 로그). 실수로 dev 키를 Secret에 넣는 것을 막기 위함.
- 키를 바꾸면 기존 암호문을 풀 수 없다. 바꿔야 하면 새 버전(`v2:`)과 재암호화 작업이 필요 → 그때 따로 진행.
- 운영 DB 덤프에도 연락처는 암호문이라 키 없이는 읽을 수 없다. 반대로 키와 덤프를 같은 곳에 두지 말 것.

---

## 17. V12 배포 후 확인 (`member.profile_img` 삭제)

사진은 V9부터 `member_photo`에 있고, 14-0에서 `profile_img` 수 = `member_photo` 수를 확인했다.
```
docker logs backend 2>&1 | grep -E "Migrating schema|Started Univ3"
```
→ `"12 - drop member profile img"` 적용, `Started ...`
```
docker exec mysql_db sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql -N -u "$MYSQL_USER" jpa -e "SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=\"jpa\" AND TABLE_NAME=\"member\" AND COLUMN_NAME=\"profile_img\"; SELECT COUNT(*) FROM member_photo;"'
```
→ `0` (컬럼 없음), 사진 행 수는 그대로
사이트: 대표 사진·게시글 작성자 사진·신청 목록 사진이 그대로 보이는지

- 이 배포 이후 V12 전 이미지로 되돌리면 예전 코드가 `profile_img` 컬럼을 찾다가 오류가 난다. 되돌려야 하면 먼저 `ALTER TABLE member ADD COLUMN profile_img varchar(255) DEFAULT NULL;` (값은 비어 있어도 됨, 사진은 member_photo에서 읽음).

---

## 18. 5단계 배포 (본인확인 배지, V13)

> **[기록용]** 2026-12-09 이후 본인확인·사진 변경 확인은 꺼 둠(`feature.identity-verification=false`, 0a4dc44), 배지는 학교 인증 배지로 바뀜. 다시 켤 때만 이 장을 봄 (SPEC 5-0).

### 18-0. 배포 전
- S3 수명 주기 규칙 `prod/verify/`·`dev/verify/` 8일 (`docs/AWS_S3_SETUP.md` ⑧)

### 18-1. 배포 후 확인
```
docker logs backend 2>&1 | grep -E "Migrating schema|Started Univ3"
```
→ `"13 - identity verification"`, `"14 - photo change review"` 적용, `Started ...` (V14는 5단계 정책 변경 배포 때)
```
docker exec mysql_db sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql -N -u "$MYSQL_USER" jpa -e "SELECT COUNT(*) FROM identity_verification; SELECT COUNT(*) FROM member WHERE verified_date IS NOT NULL;"'
```
→ `0`, `0` (새 기능이라 비어 있음)

사이트 (일반 계정 + 관리자 계정):
1. 내 프로필 → 본인확인 카드 → 신청 → 포즈 표시 → 셀카 올리기 → "검수 중"
2. 관리자 페이지 → 본인확인 검수: 셀카와 프로필 사진이 나란히 보임 → 승인
3. 일반 계정 새로고침 → 이름 옆 "✓ 본인확인", 로그아웃 상태 게시글 작성자 창에도 배지
4. 새 사진을 올려 대표로 → 배지 그대로 + 본인확인 카드에 "관리자가 확인하고 있어요" → 관리자 페이지 "사진 변경 확인"에서 같은 사람(유지) 또는 배지 해제(사유가 본인확인 카드에 표시)
5. S3 콘솔 `prod/verify/<회원번호>/`에 셀카가 남아 있지 않은지 (승인·거절 후 삭제)

### 18-2. 만료 작업
매일 새벽 4시(서울)에 실행. 다음 날 로그 확인:
```
docker logs backend 2>&1 | grep "본인확인 만료 처리" | tail -3
```
→ `본인확인 만료 처리 N건` (0건도 정상)

---

## 19. 6단계 배포 (AI 호출 기반, V15)

### 19-0. 배포 전 (콘솔, `docs/AWS_AI_SETUP.md`)
- ② 실행 역할, ③ `lov3-ai-prod`(코드·환경변수·30초·예약 동시성 5), ④ `lov3-ec2-role`에 `lov3-ai-invoke-prod`, ⑥ Budgets
- `AI_LAMBDA_FUNCTION` 환경변수는 **필요 없음** (기본값 `lov3-ai-prod`). 함수 이름을 바꿀 때만 compose에 추가
- 콘솔 설정이 아직이어도 배포는 가능: AI 기능만 "지금은 사용할 수 없어요"로 대체되고 사이트는 정상

### 19-1. 배포 후 확인
```
docker logs backend 2>&1 | grep -E "Migrating schema|Started Univ3"
```
→ `"15 - ai daily usage"` 적용, `Started ...`

AI 연결 (EC2에서, 14-3과 같은 방법으로 관리자 토큰 받기. 아래 `read`는 EC2 **bash** 기준, 맥 zsh는 `AWS_AI_SETUP.md` ⑤):
```
read -s -p "관리자 비밀번호: " PW; echo
```
```
TOKEN=$(curl -s -D - -o /dev/null -X POST localhost:8087/login --data-urlencode "username=admin" --data-urlencode "password=$PW" | grep -i '^authorization:' | awk '{print $3}' | tr -d '\r') && unset PW && echo ${TOKEN:0:12}...
```
```
curl -s -X POST -H "Authorization: Bearer $TOKEN" localhost:8087/admin/ai/ping; echo
```
→ `"ok":true`, `"functionName":"lov3-ai-prod"`, `models.place_extract`가 지금 쓰는 모델 ID
→ `ok:false`면 `message`와 `docker logs backend 2>&1 | grep "AI 호출" | tail -5` → `AWS_AI_SETUP.md` ⑨

### 19-2. 운영 확인 결과 (2026-12-07)
- main 배포, V15 `ai daily usage` 적용, 앱 정상 기동
- EC2 `/admin/ai/ping` → `ok:true`, `functionName` `lov3-ai-prod`, `place_extract` 모델 `global.anthropic.claude-haiku-4-5-20251001-v1:0`, 1169ms(콜드 스타트 포함)
- Lambda 콘솔 코드: dev·prod 모두 저장소 최신 `lambda_function.py`(awsMessage 로그 포함)로 다시 Deploy, `place` 테스트 200
- Haiku 5.5: AWS 지원 케이스 대기 중 (FTU 제출 후에도 403). 풀리면 `AWS_AI_SETUP.md` ⑦ 순서로 전환

## 20. 7단계 배포 (장소 확정, V16)

### 20-0. 배포 전
1. **Google 콘솔 설정** (`docs/GOOGLE_PLACES_SETUP.md` ①~⑥) → GitHub Secret `GOOGLE_PLACES_API_KEY`에 **운영 키**(Elastic IP 제한)
   - **Secret 먼저 → 머지.** Secret 없이 배포해도 앱은 정상, 장소 추출·검색만 "사용할 수 없어요"
   - `deploy.yml`이 `.env`에 쓰고 compose가 `GOOGLE_PLACES_API_KEY: ${GOOGLE_PLACES_API_KEY:-}`로 넘김
2. DB 백업 (V16이 `place`에 컬럼·FK 추가): 14장과 같은 방법으로 덤프

### 20-1. 배포 후 확인
```
docker logs backend 2>&1 | grep -E "Migrating schema|Started Univ3"
```
→ `"16 - place google"` 적용, `Started ...`
```
docker exec backend printenv GOOGLE_PLACES_API_KEY | wc -c
```
→ 1보다 크면 키가 들어감 (값은 출력하지 않음)

관리자 토큰(19-1과 같은 방법) → Google 상태:
```
curl -s -H "Authorization: Bearer $TOKEN" localhost:8087/admin/places/google-status; echo
```
→ `"configured":true`, `textSearchLimit` 150, `detailsLimit` 300

### 20-2. 운영 확인 결과 (2026-12-08, 7-1~7-3)
- 배포 전 DB 덤프(`~/backup/…-pre7`), main 배포, V16 `place google` 적용, 앱 정상 기동
- 컨테이너 `GOOGLE_PLACES_API_KEY` 들어감(길이만 확인), `google-status` → `configured:true`, 한도 150 / 300
- EC2에서 `google-search` 실제 호출 성공(어니언 성수점) → 운영 키 Elastic IP 제한 정상
- 운영 사이트: 관리자 탭, AI 장소 추출·확정, 장소 관리, 본인확인, 사진 변경, 취향 태그 정상

## 21. 7-4 배포 (장소 탭, V17)

> **[기록용]** 2026-12-09 이후 사용자 장소 탭은 없음(U1, 9379cf8·7384d57). 장소 목록은 관리자 "장소 관리" 탭에서만 봄 (SPEC 부록 A).

### 21-0. 배포 전
- DB 백업 (V17이 `member_daily_usage` 표를 새로 만듦, 기존 표 변경 없음)
- 새 환경변수·Secret 없음 (회원별 Details 상한 기본 50은 `application.properties`)

### 21-1. 배포 후 확인
```
docker logs backend 2>&1 | grep -E "Migrating schema|Started Univ3"
```
→ `"17 - member daily usage"` 적용, `Started ...`
- 장소 탭: 로그인하면 기본이 내 활동 지역, 지역·카테고리 필터, 카드 → `/places/{id}` 상세
- Google 장소 상세: 로그인 → 주소 + "Google Maps" + 지도 링크 / 비로그인 → "로그인하면 주소를 볼 수 있어요" + 지도 링크
- 관리자 장소 관리 탭: 예전 수동 장소에 지역·카테고리 지정 (지역이 없으면 지역 필터에서 안 보임)

### 21-2. 운영 확인 결과 (2026-12-08, 7-4)
- main 배포, V17 `member daily usage` 적용, 앱 정상 기동
- 장소 탭 필터, Google 장소 상세(로그인: 주소·"Google Maps"·지도 링크 / 비로그인: 로그인 안내), 수동 장소 상세, 확정 설명 정상
- 기존 장소는 V16 이전이라 "지역 없음" (정상. 지역 데이터 확대 후 관리자가 지정 예정)

## 22. 7-4 보완 배포 (상세 지도·외부 지도 링크·전국 지역, V18)

> 2026-12-09: 22장은 따로 배포하지 않고 **U1과 함께 배포(23장)**. 사용자 장소 상세 화면은 U1에서 삭제되므로 22-1의 장소 상세 확인은 하지 않음. V18만 23장에서 같이 확인.

### 22-0. 배포 전
1. `GOOGLE_PLACES_SETUP.md` ④-2: 브라우저 키 `lov3-maps-embed` (Maps Embed API만, 웹사이트 제한) → GitHub Secret **`GOOGLE_MAPS_EMBED_KEY`**
   - **Secret 먼저 → 머지** (프론트 이미지 빌드 때 들어가므로, 나중에 넣으면 다시 배포해야 지도가 보임)
2. DB 백업 (V18은 `region`에 14줄 추가만. 기존 id·순서 그대로)

### 22-1. 배포 후 확인
```
docker logs backend 2>&1 | grep -E "Migrating schema|Started Univ3"
```
→ `"18 - region nationwide"` 적용, `Started ...`
- 장소 상세: 위치(로그인 회원은 Google 장소 주소 + "Google Maps"), "Google 지도에서 보기"·"네이버 지도에서 보기"·"카카오맵에서 보기" 큰 버튼 (Embed 지도는 지금 숨김 `SHOW_EMBED_MAP = false`, Secret은 넣어 두면 나중에 켤 때 바로 사용)
- 지역 선택(온보딩·내 프로필·장소 필터·장소 관리): 비수도권 시/도가 "부산 전체"처럼 한 줄씩

## 23. U1 배포 (UNIV3 구조 정리, V18~V22) — 데이터가 지워지는 배포

`docs/UNIV3_U1_CLEANUP.md`의 삭제를 운영에 반영한다. **게시글 전부, 데이트 신청, 회원 활동 지역이 지워지고 컬럼 2개가 삭제**되므로 백업을 먼저 하고, 되돌리기 순서(23-5)를 읽어 둔다.
EC2에서 root로, **한 줄씩**.

### 23-0. 전체 순서
| 순서 | 할 일 | 어디서 |
|---|---|---|
| 1 | 배포 전 백업: 전체 덤프 + 지워질 표 덤프 + 행 수 (23-1) | EC2 |
| 2 | 백업을 로컬 PC로 복사 (23-1) | 로컬 터미널 |
| 3 | main 머지 → GitHub Actions 배포 | 사용자 요청 시 |
| 4 | 배포 확인: V18~V22, 표·컬럼, API (23-2) | EC2 |
| 5 | 사이트 확인 (23-3) | 브라우저 |
| 6 | 정지 회원 조회 → 결과를 보고 해제할지 사용자 결정 (23-4) | EC2 |
- 새 Secret·환경변수 없음. `GOOGLE_MAPS_EMBED_KEY`는 상세 지도가 꺼져 있고(장소 상세도 삭제) 지금은 안 써서 **없어도 됨**

### 23-1. 배포 전 백업
```
BK=~/backup/$(date +%Y%m%d-%H%M)-pre-univ3 && mkdir -p $BK && echo $BK
```
전체 덤프 (되돌리기용, `flyway_schema_history` 포함):
```
docker exec mysql_db sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysqldump -u "$MYSQL_USER" --single-transaction --no-tablespaces --default-character-set=utf8mb4 jpa' | gzip > $BK/jpa-full-pre-univ3.sql.gz
```
지워질 표만 따로 (일부만 되살릴 때):
```
docker exec mysql_db sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysqldump -u "$MYSQL_USER" --single-transaction --no-tablespaces --default-character-set=utf8mb4 jpa date_request member_region board member' | gzip > $BK/jpa-dropped-tables.sql.gz
```
지워질 행 수 기록:
```
docker exec mysql_db sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql -u "$MYSQL_USER" jpa -e "SELECT (SELECT COUNT(*) FROM board) boards, (SELECT COUNT(*) FROM date_request) date_requests, (SELECT COUNT(*) FROM member_region) member_regions, (SELECT COUNT(*) FROM member WHERE wanted_date IS NOT NULL AND wanted_date <> \"\") wanted_dates;"' | tee $BK/counts.txt
```
확인:
```
gunzip -t $BK/jpa-full-pre-univ3.sql.gz && gunzip -t $BK/jpa-dropped-tables.sql.gz && ls -lh $BK
```
→ 오류 없이 파일 3개(`.sql.gz` 2개 + `counts.txt`)
- 파일 이름이 `jpa-full.sql.gz`가 아니라서 14-5 자동 정리 대상이 아님. **U3 배포까지 지우지 않음**

로컬 PC로 한 부 복사 (로컬 터미널에서, `<키>`·`<EC2>`는 평소 접속 값):
```
scp -i <키> -r ubuntu@<EC2>:~/backup/<위에서 나온 폴더 이름> ~/lov3-backup/
```

### 23-2. 배포 후 확인
```
docker logs backend 2>&1 | grep -E "Migrating schema|Started Univ3"
```
→ `"18 - region nationwide"`, `"19 - drop date request"`, `"20 - drop member region"`, `"21 - board reset place optional"`, `"22 - drop member unused columns"` 다섯 줄 + `Started ...`
```
docker exec mysql_db sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql -u "$MYSQL_USER" jpa -e "SHOW TABLES LIKE \"date_request\"; SHOW TABLES LIKE \"member_region\"; SELECT COUNT(*) boards FROM board; SELECT COUNT(*) regions FROM region; SHOW COLUMNS FROM member LIKE \"wanted_date\"; SHOW COLUMNS FROM member LIKE \"age\";"'
```
→ `SHOW TABLES`·`SHOW COLUMNS` 결과는 비어 있음, `boards` 0, `regions` 81

API (관리자 토큰은 19-1과 같은 방법, bash):
```
curl -s -o /dev/null -w "%{http_code}\n" -H "Authorization: Bearer $TOKEN" localhost:8087/places
```
→ `200` (관리자). 토큰 없이 같은 요청 → `401`
```
curl -s -o /dev/null -w "%{http_code}\n" -X PUT -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" -d '{"regionIds":[1]}' localhost:8087/members/my/regions
```
→ `404` (활동 지역 API 삭제)

### 23-3. 사이트 확인 (브라우저, 배포 전에 열어 둔 화면은 새로고침)
1. 탭 제목·로고 UNIV3. 넓은 화면은 위쪽 메뉴(홈·시간표·게시판·과팅·학팅·마이페이지), 휴대폰 폭은 아래 고정 탭. 관리자만 "관리자" 탭
2. 홈: UNIV3 소개 + 게시판 바로가기 + 준비 중 목록. 시간표·과팅·학팅 탭은 "준비 중"
3. 게시판: 비어 있음(기존 테스트 글 삭제). 장소 선택 없이 글 쓰기·수정·삭제. 글 상세에 데이트 신청 버튼 없음
4. 마이페이지(`/mypage`, `/settings`로 들어가도 이동): 내 프로필·내 게시글 탭만, 지역·원하는 데이트 카드 없음, 탈퇴 안내 "작성한 글과 댓글이 모두 삭제돼요"
5. `/places` → 홈으로 이동
6. 새 계정 가입: 생년월일 안내 "만 14세 이상", 온보딩은 생년월일·성별까지만. 인증 메일 제목 `[UNIV3] 회원가입 이메일 인증 코드`
7. 관리자: 회원 관리, AI 장소 추출(확정 → "장소 관리에서 보기"), 장소 관리(지역 드롭다운에 "부산 전체" 등 비수도권), 본인확인, 사진 변경, 취향 태그

### 23-4. 나이 기준 변경 후 정지 회원 확인 (만 19세 → 만 14세)
LOV3 때 만 19세 미만으로 자동 정지(`UNDER_AGE`)된 회원 중 **만 14~18세는 UNIV3 기준으로는 가입 가능한 나이**다. 운영 회원은 테스트 계정뿐이라, **조회 결과를 사용자에게 보여주고 해제할지 물어본 뒤** 진행한다.

조회:
```
docker exec mysql_db sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql -u "$MYSQL_USER" jpa -e "SELECT member_no, id, name, birth_date, TIMESTAMPDIFF(YEAR, birth_date, CURDATE()) AS age, status, status_reason FROM member WHERE status = \"SUSPENDED\" AND status_reason = \"UNDER_AGE\";"'
```
- `age`가 14~18인 줄이 있으면 → 사용자에게 "해제할까요?" 확인
- `age`가 13 이하면 그대로 정지 (UNIV3에서도 가입 불가)
- 결과가 없으면 할 일 없음

해제 방법 1 (권장): 관리자 페이지 → 회원 관리 → 그 회원 "해제" (서버가 만 14세 이상인지 다시 확인)

해제 방법 2 (SQL, 여러 명을 한 번에. `<번호들>`은 위 조회의 `member_no`, 예: `12,15`):
```
docker exec mysql_db sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql -u "$MYSQL_USER" jpa -e "UPDATE member SET status = \"ACTIVE\", status_reason = NULL WHERE member_no IN (<번호들>) AND status = \"SUSPENDED\" AND status_reason = \"UNDER_AGE\" AND TIMESTAMPDIFF(YEAR, birth_date, CURDATE()) BETWEEN 14 AND 18; SELECT ROW_COUNT() AS released;"'
```
→ `released`가 해제한 사람 수. 조건에 나이(14~18)와 정지 사유가 같이 걸려 있어 다른 회원은 바뀌지 않음
- 정지 상태로 이미 **탈퇴**한 회원은 이메일 해시가 가입 차단 목록(`blocked_email`)에 남아 같은 이메일로 다시 가입할 수 없음. 필요하면 별도로 확인 (지금은 테스트 계정뿐이라 해당 없음으로 봄)

### 23-5. 되돌리기 (U1 배포가 잘못됐을 때)
V19~V22가 기존 표를 바꿔서 옛 코드와 맞지 않으므로 **DB를 먼저 덤프로 되돌리고**, 그다음 코드를 되돌린다.
1. 백엔드 멈추기 (복원 중에 쓰기가 없게):
```
docker stop backend
```
2. 전체 덤프 복원 (`$BK`는 23-1의 폴더. 덤프에 표마다 `DROP TABLE IF EXISTS`가 들어 있어 삭제된 표·컬럼·게시글과 `flyway_schema_history`가 배포 전으로 돌아감):
```
gunzip < $BK/jpa-full-pre-univ3.sql.gz | docker exec -i mysql_db sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql --default-character-set=utf8mb4 -u "$MYSQL_USER" jpa'
```
3. 확인: `counts.txt`와 같은 행 수인지 (23-1의 행 수 명령을 다시 실행)
4. 코드: 작업 브랜치에서 U1 커밋들을 `git revert`로 되돌린 커밋을 만들어 main에 올림 (강제 푸시 안 함) → GitHub Actions가 예전 코드로 배포. 태그 `lov3-final-before-univ3`와 같은 내용인지 `git diff lov3-final-before-univ3`로 확인
5. 배포가 끝나면 `docker logs backend`에서 `Started` 확인 (백엔드는 배포 때 다시 뜸)

### 23-6. 운영 확인 결과 (2026-12-09)
- 배포 전 백업: `/root/backup/20261208-1558-pre-univ3` (전체 덤프·지워질 표 덤프·`counts.txt`: boards 4, date_requests 5, member_regions 2, wanted_dates 0, `gunzip -t` 통과)
- 23-2: 마이그레이션 18~22 다섯 줄 + `Started`, `date_request`·`member_region` 표 없음, boards 0, regions 81, `age`·`wanted_date` 컬럼 없음
- 23-3 사이트 항목 전부 정상
- 23-4 `UNDER_AGE` 정지 회원 없음 → 할 일 없음

## 24. U2 배포 (학교 인증, V23~V27) — 새 Secret `EMAIL_HASH_KEY` 필요

> **[기록용]** 2026-12-09 이후 학교 메일로만 가입하므로 온보딩 학교 인증 단계("나중에 하기")는 없음(U3, 6418463, 25장). 학교 인증 전 계정은 학교 인증 화면만 보임 (SPEC 2-3). `EMAIL_HASH_KEY`는 지금도 필요.

학교 인증(학교·도메인, 학교 메일 코드 인증, 이메일 해시 HMAC), 수도권 학교 116곳, 우리 학교 추가 요청, 본인확인 끄기·학교 인증 배지를 운영에 반영한다.
**`EMAIL_HASH_KEY` Secret이 없으면 운영 앱이 시작되지 않으므로 Secret을 먼저 넣고 머지한다.** EC2에서 root로, **한 줄씩**.

### 24-0. 전체 순서
| 순서 | 할 일 | 어디서 |
|---|---|---|
| 1 | `EMAIL_HASH_KEY` 만들기 → 비밀번호 관리자 저장 → GitHub Secret 등록 (24-1) | 로컬 터미널, GitHub |
| 2 | 배포 전 백업 + 행 수 (24-2) | EC2 |
| 3 | main 머지 → GitHub Actions 배포 | 사용자 요청 시 |
| 4 | 배포 확인: 키 전달, V23~V27, 표·행 수, API (24-3) | EC2 |
| 5 | 사이트 확인 (24-4) | 브라우저 |
- 바뀌는 것: 표 3개 추가(`school`, `school_domain`, `school_domain_request`), `member`(학교·인증 시각·학교 메일 해시·학과)·`email_verification`(용도·회원 번호)·`blocked_email`(V25에서 비우고 HMAC 전용) 변경, 학교 116곳·도메인 44개
- **배포 후 학교 인증 전 회원은 게시판 글쓰기·수정이 막힘**(관리자 예외, U2 결정 6). 읽기는 그대로
- 본인확인(셀카)·사진 변경 확인은 꺼짐(`feature.identity-verification=false`). 데이터·S3 규칙은 그대로, 다시 켜는 법은 SPEC 5-0

### 24-1. 배포 전: Secret 먼저 → 머지
1. 키 만들기 (로컬 터미널, 화면에만 출력 — 파일·저장소·채팅에 남기지 않음):
```
openssl rand -base64 32
```
2. 나온 값을 **비밀번호 관리자에 먼저 저장** (키를 잃거나 바꾸면 저장된 학교 메일·차단 이메일 해시와 더 이상 맞지 않음 → 같은 학교 메일 중복 인증 방지·재가입 차단이 풀림)
3. GitHub 저장소 → Settings → Secrets and variables → Actions → **New repository secret** → 이름 `EMAIL_HASH_KEY`, 값: 위 키
4. 그다음 머지 (`deploy.yml`이 `.env`에 쓰고 `docker-compose.yml`이 컨테이너로 넘김)

### 24-2. 배포 전 백업
```
BK=~/backup/$(date +%Y%m%d-%H%M)-pre-u2 && mkdir -p $BK && echo $BK
```
```
docker exec mysql_db sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysqldump -u "$MYSQL_USER" --single-transaction --no-tablespaces --default-character-set=utf8mb4 jpa' | gzip > $BK/jpa-full-pre-u2.sql.gz
```
행 수 기록 (`blocked_email`은 V25에서 비워짐, 0줄이어야 함):
```
docker exec mysql_db sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql -u "$MYSQL_USER" jpa -e "SELECT (SELECT COUNT(*) FROM member) members, (SELECT COUNT(*) FROM blocked_email) blocked, (SELECT COUNT(*) FROM email_verification) email_codes, (SELECT COUNT(*) FROM board) boards;"' | tee $BK/counts.txt
```
→ `blocked`가 0이 아니면 **머지하지 말고 멈춤** (옛 SHA-256 차단 기록이 지워짐 → 사용자와 상의)
```
gunzip -t $BK/jpa-full-pre-u2.sql.gz && ls -lh $BK
```
- 파일 이름이 `jpa-full.sql.gz`가 아니라서 14-5 자동 정리 대상이 아님. U3 배포까지 지우지 않음

### 24-3. 배포 후 확인
키가 컨테이너에 들어갔는지 (값은 출력하지 않고 길이만):
```
docker exec backend sh -c 'printf "%s" "$EMAIL_HASH_KEY" | wc -c'
```
→ `44` (base64 32바이트). `0`이면 Secret 이름을 확인하고 다시 배포
```
docker logs backend 2>&1 | grep -E "Migrating schema|Started Univ3|email.hash-key"
```
→ `"23 - school"`, `"24 - school seed"`, `"25 - blocked email hmac"`, `"26 - school domain request"`, `"27 - school capital area"` 다섯 줄 + `Started ...`. `email.hash-key` 오류가 보이면 키가 없거나 dev 고정 키 → 24-1 다시
```
docker exec mysql_db sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql -u "$MYSQL_USER" jpa -e "SELECT active, COUNT(*) FROM school GROUP BY active; SELECT COUNT(*) domains FROM school_domain; SHOW COLUMNS FROM blocked_email LIKE \"hash_type\"; SHOW COLUMNS FROM member LIKE \"school%\"; SELECT COUNT(*) requests FROM school_domain_request;"'
```
→ `active 1` 39 / `active 0` 77, `domains` 44, `hash_type` 결과 비어 있음, `school_id`·`school_verified_date`·`school_email_hash` 세 줄, `requests` 0

API (관리자 토큰은 19-1과 같은 방법, bash):
```
curl -s localhost:8087/features
```
→ `{"identityVerification":false}`
```
curl -s -o /dev/null -w "%{http_code}\n" -H "Authorization: Bearer $TOKEN" localhost:8087/admin/verifications
```
→ `404` (본인확인 꺼짐)
```
curl -s -H "Authorization: Bearer $TOKEN" localhost:8087/admin/schools | grep -o '"schoolName"' | wc -l
```
→ `116`
```
curl -s -H "Authorization: Bearer $TOKEN" localhost:8087/members/my/school
```
→ `{"schoolId":null,...}` (관리자는 학교 인증 없음)

### 24-4. 사이트 확인 (브라우저, 배포 전에 열어 둔 화면은 새로고침)
1. 일반 테스트 계정으로 로그인 → 홈에 노란 "학교 인증하기" 띠, 게시판에 "+ 글 쓰기" 대신 인증 안내
2. 마이페이지 → 내 프로필 첫 카드 "학교 인증". **본인확인 카드는 없음**. 이름 옆 체크 배지 없음(인증 전)
3. 학교 메일로 코드 받기 → **실제 메일함에 `[UNIV3] 학교 인증 코드`**(운영은 SMTP 발송) → 코드 입력 → "○○대학교 ✓". 홈 띠 사라짐, 게시판 글쓰기 가능, 이름 옆 배지에 마우스를 올리면 "○○대학교 인증"
4. 지원 안 하는 학교 메일(예: 확인 안 된 학교) → "아직 지원하지 않는 학교예요" + "추가 요청하기" → "추가 요청을 받았어요"
5. 관리자 → "학교 관리" 탭: 위쪽 "추가 요청"에 4번 도메인(요청 1명) → 무시 또는 연결/새 학교로 처리하면 목록에서 빠짐. 학교 목록 116곳(사용 안 함은 흐리게)
6. 관리자 탭에 "본인확인 검수"·"사진 변경 확인"이 없음
7. 학과: 학교 카드 톱니 → 저장·비우기
8. 개인정보처리방침: 셀카 문구 없음, "우리 학교 추가 요청: @ 뒷부분만", "가입 이메일·학교 메일의 해시"
9. 새 계정 가입 → 온보딩 선택 1단계 "학교 메일로 인증해 주세요"("나중에 하기" 가능)

### 24-5. 되돌리기 (U2 배포가 잘못됐을 때)
V23~V27이 기존 표를 바꿔서 옛 코드와 맞지 않으므로 23-5와 같이 **DB를 먼저 덤프로 되돌리고** 코드를 되돌린다.
```
docker stop backend
```
```
gunzip < $BK/jpa-full-pre-u2.sql.gz | docker exec -i mysql_db sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql --default-character-set=utf8mb4 -u "$MYSQL_USER" jpa'
```
→ 24-2의 행 수 명령으로 `counts.txt`와 같은지 확인. 덤프에는 새 표(`school` 등)가 없으므로 남아 있으면 지움:
```
docker exec mysql_db sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql -u "$MYSQL_USER" jpa -e "DROP TABLE IF EXISTS school_domain_request, school_domain; DROP TABLE IF EXISTS school;"'
```
- 코드: 작업 브랜치에서 U2 커밋들을 `git revert`로 되돌린 커밋을 main에 올림 (강제 푸시 안 함). `EMAIL_HASH_KEY` Secret은 남겨 둬도 됨 (옛 코드는 안 씀)
- 덤프 복원으로 `member`의 새 컬럼도 배포 전 모양으로 돌아감 (덤프가 `DROP TABLE` 후 다시 만듦)

### 24-6. 운영 확인 결과 (2026-12-09)
- 24-1: Secret `EMAIL_HASH_KEY` 등록 후 머지 (`8a1ea08`), GitHub Actions 배포 성공
- 24-2: 배포 전 백업 완료, `blocked` 0
- 24-3: 컨테이너 키 길이 44, 마이그레이션 23~27 + `Started`, 학교 39/77·도메인 44, `/features` → `identityVerification:false`
- 24-4: 실제 신구대 메일로 코드 받기·인증·글쓰기·학교 인증 배지 정상, 관리자 학교 관리 탭·추가 요청 정상

### 24-7. U2 보완 배포 (학교 메일 가입 = 학교 인증, 가입 화면 학교 안내) — 마이그레이션·Secret 없음
- 확인: 새 계정을 **학교 메일**로 가입 → 온보딩에 학교 단계 없이 끝나고 마이페이지 학교 카드가 바로 "○○대학교 ✓", 이름 옆 배지
- 가입 화면 이메일 칸: 학교 메일이면 "○○대학교 메일이에요. 가입하면 학교 인증도 같이 돼요", 일반 메일이면 "학교 메일로 가입하면 학교 인증까지 한 번에 끝나요"
- `curl -s "localhost:8087/schools/lookup?domain=g.shingu.ac.kr"` → `{"schoolName":"신구대학교"}`, 같은 IP로 1분에 31번째부터 `429`
- 운영 확인 (2026-12-09): 학교 메일로 가입하면 온보딩 학교 단계 없이 바로 학교 인증, 가입 화면 학교 메일/일반 메일 안내 정상, lookup 정상

## 25. U3 배포 (게시판 개편 + 학교 메일로만 가입 + 가입 3단계, V28~V34) — Secret 추가 없음

게시판 종류·학교(우리 학교 / 전체), 익명 글, 삭제 30일 보관, 댓글·답글·익명 번호, 공감·인기글·조회수 하루 1번, 신고·자동 숨김·관리자 게시판 신고 탭, **학교 메일로만 가입**(학교 인증 전 계정은 학교 인증 화면만)을 운영에 반영한다. EC2에서 root로, **한 줄씩**.

### 25-0. 전체 순서
| 순서 | 할 일 | 어디서 |
|---|---|---|
| 1 | 배포 전 백업 + 행 수 (25-1) | EC2 |
| 2 | main 머지 → GitHub Actions 배포 | 사용자 요청 시 |
| 3 | 배포 확인: V28~V34, 표·컬럼, 기존 글, API (25-2) | EC2 |
| 4 | 사이트 확인 (25-3) | 브라우저 |
| 5 | 다음 날 04:30 정리 작업 로그 (25-4) | EC2 |
- 바뀌는 것: `board`에 컬럼 추가(`board_type`·`school_id`·`anonymous`·`status`·`delete_date`·`comment_count`·`like_count`), **`board.place_id` 삭제**(U1에서 연결을 끊은 값, 되돌리려면 25-5 덤프). 새 표 7개: `board_comment`, `board_anonymous`, `board_like`, `board_comment_like`, `board_view`, `report`, `anonymous_reveal_log`
- **기존 글은 모두 "전체 게시판 자유"로**(실명, `ACTIVE`). 지운 글은 30일 보관 뒤 04:30에 완전 삭제
- `school_domain_request.member_no`를 NULL 허용으로(V33, 가입 화면의 "우리 학교 추가 요청"은 회원이 없음)
- `member.name`을 NULL 허용으로(V34): 가입 화면은 약관(+ 만 14세 이상 체크) → 아이디·비밀번호 → 학교 메일 3단계, **닉네임은 온보딩 첫 단계**(닉네임 → 성별), **생년월일은 받지 않음**(과팅 첫 참여 때, U5). 기존 회원은 닉네임이 있으므로 영향 없음, 성별이 없는 기존 회원만 성별 단계
- 새 아이디 형식: 영문 소문자·숫자·밑줄 4~20자 (기존 아이디는 그대로 로그인). 설정 `member.check-id.per-minute`(기본 30, 코드 기본값)
- **가입은 등록된 학교 메일로만**, 가입 = 학교 인증. **학교 인증 전 일반 회원은 로그인하면 학교 인증 화면만** 보이고 서버도 다른 API를 403으로 막음 (관리자는 예외). 25-1에서 그런 계정 수(`unverified_users`)를 미리 확인
- 설정값(`application.properties`): 인기글 `board.popular.*`(공감×3·댓글×2·조회×0.1, 7일, 3개), 자동 숨김 `board.report.hide-threshold=3`, 가입 전 추가 요청 `school.request.ip-daily-limit`(기본 5, 코드 기본값)

### 25-1. 배포 전 백업
```
BK=~/backup/$(date +%Y%m%d-%H%M)-pre-u3 && mkdir -p $BK && echo $BK
```
```
docker exec mysql_db sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysqldump -u "$MYSQL_USER" --single-transaction --no-tablespaces --default-character-set=utf8mb4 jpa' | gzip > $BK/jpa-full-pre-u3.sql.gz
```
```
docker exec mysql_db sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql -u "$MYSQL_USER" jpa -e "SELECT (SELECT COUNT(*) FROM member) members, (SELECT COUNT(*) FROM board) boards, (SELECT COUNT(*) FROM board WHERE place_id IS NOT NULL) boards_with_place, (SELECT COUNT(*) FROM member WHERE role = \"ROLE_USER\" AND status = \"ACTIVE\" AND school_id IS NULL) unverified_users, (SELECT COUNT(*) FROM school_domain_request) school_requests, (SELECT MAX(CAST(version AS UNSIGNED)) FROM flyway_schema_history WHERE success = 1) version;"' | tee $BK/counts.txt
```
→ `version`이 `27`이어야 함 (아니면 멈추고 확인). `version` 컬럼은 문자열이라 `CAST` 없이 `MAX`를 쓰면 `"9"`가 `"27"`보다 크게 나옴
→ `unverified_users`: 배포 뒤 로그인하면 학교 인증 화면만 보게 될 계정 수 (그 사람들은 학교 메일로 인증하면 그대로 씀)
```
gunzip -t $BK/jpa-full-pre-u3.sql.gz && ls -lh $BK
```
- 24-2의 `pre-u2` 백업은 U3 확인이 끝나면 지워도 됨. `pre-u3`는 U4 배포까지 보관

### 25-2. 배포 후 확인
```
docker logs backend 2>&1 | grep -E "Migrating schema|Started Univ3"
```
→ `"28 - board type school"`, `"29 - board comment"`, `"30 - board comment parent cascade"`, `"31 - board like view"`, `"32 - report"`, `"33 - school request without member"`, `"34 - member name nullable"` 일곱 줄 + `Started ...`
```
docker exec mysql_db sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql -u "$MYSQL_USER" jpa -e "SELECT version, success FROM flyway_schema_history ORDER BY installed_rank DESC LIMIT 1; SHOW COLUMNS FROM board LIKE \"place_id\"; SELECT board_type, school_id IS NULL global_board, anonymous, status, COUNT(*) FROM board GROUP BY 1,2,3,4; SELECT COUNT(*) new_tables FROM information_schema.tables WHERE table_schema = DATABASE() AND table_name IN (\"board_comment\",\"board_anonymous\",\"board_like\",\"board_comment_like\",\"board_view\",\"report\",\"anonymous_reveal_log\"); SELECT table_name, column_name, is_nullable FROM information_schema.columns WHERE table_schema = DATABASE() AND ((table_name = \"school_domain_request\" AND column_name = \"member_no\") OR (table_name = \"member\" AND column_name = \"name\"));"'
```
→ `34 1`, `place_id` 결과 비어 있음, 기존 글은 `FREE 1 0 ACTIVE <boards 수>` 한 줄(25-1 `boards`와 같은 수), `new_tables` 7, `school_domain_request member_no YES`·`member name YES` 두 줄

API (관리자 토큰은 19-1과 같은 방법, bash):
```
curl -s -o /dev/null -w "%{http_code}\n" -H "Authorization: Bearer $TOKEN" "localhost:8087/boards?scope=ALL"
```
→ `200`
```
curl -s -H "Authorization: Bearer $TOKEN" "localhost:8087/boards/popular?scope=ALL"
```
→ `[...]` (최근 7일 글이 없으면 `[]`)
```
curl -s -H "Authorization: Bearer $TOKEN" localhost:8087/admin/reports
```
→ `[]`
```
curl -s -o /dev/null -w "%{http_code}\n" "localhost:8087/boards"
```
→ `401` (비로그인은 게시판을 볼 수 없음)

학교 메일로만 가입 (코드는 보내지 않고 거절만 확인, 발송 횟수에 안 셈):
```
curl -s -X POST -H "Content-Type: application/json" -d '{"email":"u3-deploy-check@gmail.com"}' localhost:8087/members/email-verifications
```
→ 응답에 `"error":"UNPROCESSABLE_ENTITY"`, `"message":"등록된 학교 메일로만 가입할 수 있어요."`
```
curl -s "localhost:8087/schools/lookup?domain=g.shignu.ac.kr"
```
→ `{"schoolName":null}` (오타 도메인)

### 25-3. 사이트 확인 (브라우저, 배포 전에 열어 둔 화면은 새로고침, 휴대폰 화면 기준)
0. 로그아웃 → 가입 화면 (실제 가입까지 해 보려면 본인 학교 메일 하나가 필요, 안 되면 0-3 거절 확인까지만)
   1. 1/3 약관: 필수 4개((필수) 만 14세 이상입니다 포함)를 다 체크해야 "다음"이 켜짐, "전체 동의"로 한 번에
   2. 2/3: 아이디 `ab` → 형식 안내(빨강), 쓸 수 있는 아이디 → 잠시 뒤 "✓ 사용할 수 있는 아이디예요", 이미 있는 아이디 → 빨강. 비밀번호 규칙·확인이 맞아야 "다음". "이전" → 1/3 체크가 그대로, 다시 "다음" → 입력한 아이디 그대로
   3. 3/3: 안내 문구, `학번@g.shingu.ac.kr` → 초록 "신구대학교 메일이에요", `g.shignu.ac.kr` → 빨강 안내. gmail로 코드 받기 → "등록된 학교 메일로만 가입할 수 있어요." + "우리 학교 추가 요청". 이미 가입한 학교 메일로 코드 받기 → "이미 가입된 이메일이에요. 로그인해 주세요."
   4. (학교 메일이 있으면) 코드 인증 → "가입하기" → 온보딩 "닉네임을 정해 주세요"(필수 1/2) → 성별(필수 2/2) → 선택 단계. 생년월일은 묻지 않음. 닉네임 단계에서 다른 화면 주소로 가도 온보딩으로 돌아옴
1. 학교 인증 계정 A로 게시판 → "우리 학교" 탭이 기본, 종류 칩(자유·비밀·정보·과팅 후기). "전체" 탭에 기존 글이 그대로. 2쪽에서 글을 열고 "목록으로"(위·글 아래) → 같은 탭·종류·2쪽으로
2. 우리 학교 비밀 게시판에 글쓰기 → 익명 체크가 켜진 채 잠김 → 목록·상세에 "익명", 작성자 사진·이름 없음, 수정·삭제 버튼은 보임
3. 전체 게시판에 실명 글 → 목록에 "닉네임 · ○○대학교"
4. 같은 학교 계정 B로 2번 글에 익명 댓글 → "익명1", A가 익명으로 답글 → "글쓴이"(빨간 글씨), B 댓글에 답글 달기·지우기 → "삭제된 댓글이에요" 자리
5. B로 A 글 공감 → ♥ 1, 다시 누르면 취소. A 본인 글은 공감 버튼이 잠김
6. 다른 학교 계정 C로 2번 글 주소를 직접 열기 → "같은 학교 회원만 볼 수 있어요."
7. 연락처 검사: 글·댓글에 오픈채팅 링크 → 거절 문구, 뉴스 기사 링크 → 등록
8. B로 A 글 신고(사유 고르기) → "신고했어요", 다시 신고 → "이미 신고했어요"
9. 관리자 → "게시판 신고" 탭(빨간 숫자 1) → 카드에 신고 1(인증 1)·사유 → "문제 없음"으로 처리하면 "처리 완료"로 이동
10. 익명 글 신고가 있으면 "작성자 확인" → 사유 입력 → 작성자 표시 → "작성자 확인 기록"에 남음
11. 학교 인증 전 계정(있으면, 25-1 `unverified_users`): 로그인 → 학교 인증 화면만, 주소창으로 `/boards` 가도 같은 화면, 로그아웃 가능, 아래 작게 "탈퇴하기"(비밀번호 확인 창까지만 열어 보고 실제 탈퇴는 하지 않아도 됨)
12. 관리자: 우리 학교 탭에서 학교 골라 글쓰기, 신고로 숨긴 글이 목록에 "신고로 숨김"으로 보이는지

### 25-4. 다음 날 04:30 정리 작업
```
docker logs backend --since 24h 2>&1 | grep "삭제 게시글 완전 삭제"
```
→ `삭제 게시글 완전 삭제 0건, 삭제 댓글 정리 0건, 지난 조회 기록 삭제 N건, 지워진 글·댓글의 신고 정리 0건` 한 줄 (첫 30일 동안 완전 삭제는 0건)

### 25-5. 되돌리기 (U3 배포가 잘못됐을 때)
V28~V34가 기존 표를 바꿔서 옛 코드와 맞지 않으므로 **DB를 먼저 덤프로 되돌리고** 코드를 되돌린다. 배포 뒤에 쓴 글·댓글·공감·신고, **배포 뒤 가입한 회원**, 가입 화면의 추가 요청은 사라짐. (`school_domain_request`·`member`는 덤프에 있으므로 복원하면 `member_no`·`name` NOT NULL로 돌아옴. 배포 뒤 가입해서 닉네임이 없는 회원은 덤프에 없으니 복원에 걸리지 않음)
```
docker stop backend
```
덤프에 없는 새 표를 먼저 지움 (`board`를 다시 만들 때 FK가 걸리지 않게):
```
docker exec mysql_db sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql -u "$MYSQL_USER" jpa -e "SET FOREIGN_KEY_CHECKS=0; DROP TABLE IF EXISTS board_comment_like, board_like, board_view, board_anonymous, board_comment, report, anonymous_reveal_log; SET FOREIGN_KEY_CHECKS=1;"'
```
```
gunzip < $BK/jpa-full-pre-u3.sql.gz | docker exec -i mysql_db sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql --default-character-set=utf8mb4 -u "$MYSQL_USER" jpa'
```
→ 25-1의 행 수 명령으로 `counts.txt`와 같은지(`version` 27, `place_id` 컬럼 돌아옴) 확인
- 코드: 작업 브랜치에서 U3 커밋들을 `git revert`로 되돌린 커밋을 main에 올림 (강제 푸시 안 함)

### 25-6. 운영 확인 기록
- 2026-12-09 25-1 백업: `/root/backup/20261209-0803-pre-u3` (members 7, boards 1, boards_with_place 0, unverified_users 4, school_requests 0, version 27, 덤프 11K `gunzip -t` 통과)
- 2026-12-09 배포(`f45cef1`, GitHub Actions 성공) 후 25-2: 마이그레이션 28~34 일곱 줄 + `Started`, `34 1`, `place_id` 없음, 기존 글 `FREE`·전체·실명·`ACTIVE` 1개(백업 `boards` 1과 같음), 새 테이블 7개, gmail 가입 코드 요청 422 "등록된 학교 메일로만…", 비로그인 `/boards` 401
- 25-4(04:30 정리 로그): 2026-12-10 확인 예정

## 26. 도메인 이전 (lov3.n-e.kr → univ3.n-e.kr)

화면에 보이는 주소를 `univ3.n-e.kr`로 바꾸고 옛 주소는 301로 새 주소에 보낸다. EC2에서 root로, **한 줄씩**.
- **코드·설정 변경 없음**: 저장소를 확인해 보니 도메인은 문서에만 있음. 프론트는 같은 주소의 `/api`로 부르고(상대 경로), CORS는 모든 출처 허용(`SecurityConfig`), 메일 본문에 링크 없음, `deploy.yml`은 `EC2_HOST` Secret(IP)으로 접속 → **머지·배포 없이도 이전 가능**. 문서 수정만 이번 커밋
- 바꾸는 곳: EC2 호스트 Nginx(`/etc/nginx/sites-enabled/default` → `sites-available/default` 심볼릭 링크), Let's Encrypt 인증서, Google 브라우저 키 리퍼러
- 그대로: AWS 리소스(`lov3-*`), S3 버킷, Lambda, Docker 이미지, 저장소 이름
- 인증서 방식: **새 인증서 하나(이름 `univ3.n-e.kr`)에 두 도메인을 함께** 넣음(SAN). 옛 주소로 들어온 https 요청도 인증서 경고 없이 받아서 301로 보낼 수 있음. 옛 인증서(`lov3.n-e.kr`)는 되돌리기용으로 그대로 두고 자동 갱신도 유지

### 26-0. 전체 순서
| 순서 | 할 일 | 확인 |
|---|---|---|
| 1 | DNS 반영 확인 (26-1) | `univ3.n-e.kr`이 EC2 탄력적 IP |
| 2 | Nginx·인증서 백업 (26-2) | 백업 파일 3개 |
| 3 | `server_name`에 `univ3.n-e.kr` 추가 (26-3) | `http://univ3.n-e.kr` 응답 |
| 4 | certbot 새 인증서 (26-4) | `https://univ3.n-e.kr` 200, 두 도메인 인증서 |
| 5 | 문서 커밋 머지 (선택, 코드 변경 없음) | — |
| 6 | 옛 도메인 301 (26-5) | `https://lov3.n-e.kr/x` → `https://univ3.n-e.kr/x` |
| 7 | Google 브라우저 키 리퍼러 추가 (26-6) | 새 주소에서 지도 표시 |
| 8 | 사이트 확인 (26-7) | 로그인·게시판·사진 |
| 9 | 며칠 뒤 옛 도메인 정리 (26-8) | — |

### 26-1. DNS 확인
내 맥:
```
nslookup univ3.n-e.kr
```
EC2 (`dig`가 없으면 `nslookup`):
```
dig +short univ3.n-e.kr; curl -s https://checkip.amazonaws.com
```
→ 두 줄이 같은 IP여야 함 (탄력적 IP. 저장소·문서에는 적지 않음). 다르면 내도메인.한국 A 레코드 확인 후 반영될 때까지 기다림

### 26-2. 백업 (Nginx 설정·전체 설정 출력·인증서)
```
BKD=~/backup/$(date +%Y%m%d-%H%M)-pre-domain && mkdir -p $BKD && echo $BKD
```
```
sudo cp "$(readlink -f /etc/nginx/sites-enabled/default)" $BKD/nginx-default.bak && sudo nginx -T > $BKD/nginx-T.txt 2>&1 && sudo tar czf $BKD/letsencrypt.tgz /etc/letsencrypt
```
```
ls -lh $BKD && sudo certbot certificates
```
→ 파일 3개, 인증서 목록에 `lov3.n-e.kr`(Expiry Date) 확인

### 26-3. server_name에 새 도메인 추가
지금 설정에서 `server_name` 줄 확인:
```
sudo nginx -T 2>/dev/null | grep -nE "^# configuration file|server_name|listen|return 301|ssl_certificate "
```
→ `sites-enabled/default` 안에 `server_name lov3.n-e.kr;`가 보통 두 번(80 블록·443 블록). 다른 모양이면(예: `www` 포함) 멈추고 결과를 보여주기

두 줄 모두 새 도메인 추가 (`--follow-symlinks`: 링크를 일반 파일로 바꾸지 않음):
```
sudo sed --follow-symlinks -i 's/server_name lov3\.n-e\.kr;/server_name lov3.n-e.kr univ3.n-e.kr;/' /etc/nginx/sites-enabled/default
```
```
ls -l /etc/nginx/sites-enabled/default && sudo grep -n "server_name" /etc/nginx/sites-enabled/default
```
→ 여전히 `-> /etc/nginx/sites-available/default` 링크, `server_name lov3.n-e.kr univ3.n-e.kr;` 줄들
```
sudo nginx -t && sudo systemctl reload nginx
```
```
curl -sI http://univ3.n-e.kr | head -3
```
→ 응답이 오면 됨: `301`(https로 이동)·`200`, 또는 `404`(certbot이 만든 80 블록은 `if ($host = lov3.n-e.kr)`만 https로 보내고 나머지는 `return 404` → 26-4 `--redirect`가 univ3 이동을 추가함). 연결 자체가 안 되면 DNS·보안 그룹 80 확인
- 아직 https://univ3.n-e.kr 은 옛 인증서라 브라우저 경고가 남 (다음 단계에서 해결)

### 26-4. 새 인증서 (univ3.n-e.kr + lov3.n-e.kr)
```
sudo certbot --nginx --cert-name univ3.n-e.kr -d univ3.n-e.kr -d lov3.n-e.kr --redirect
```
- 이메일·약관을 물으면 답함(처음 발급 때 등록했으면 묻지 않음). certbot이 `server_name`이 맞는 443 블록의 `ssl_certificate`·`ssl_certificate_key`를 새 인증서 경로로 바꾸고, 80 블록에 `univ3.n-e.kr` https 이동을 추가
```
sudo certbot certificates && sudo nginx -T 2>/dev/null | grep -nE "server_name|ssl_certificate "
```
→ `Certificate Name: univ3.n-e.kr`, `Domains: univ3.n-e.kr lov3.n-e.kr`, 443 블록이 `/etc/letsencrypt/live/univ3.n-e.kr/...` 사용. `lov3.n-e.kr` 인증서도 목록에 남아 있음(되돌리기용)
```
curl -sI https://univ3.n-e.kr | head -1 && curl -sI https://lov3.n-e.kr | head -1
```
→ 둘 다 `HTTP/1.1 200` (아직 옛 주소도 그대로 열림)
```
sudo certbot renew --dry-run
```
→ `univ3.n-e.kr`, `lov3.n-e.kr` 둘 다 `Congratulations, all simulated renewals succeeded` (자동 갱신 타이머: `systemctl list-timers | grep certbot`)

### 26-5. 옛 도메인 301 → 새 도메인
443 블록의 `server_name lov3.n-e.kr univ3.n-e.kr;` **바로 아래**에 `if ($host = lov3.n-e.kr) { return 301 https://univ3.n-e.kr$request_uri; }`를 넣는다.
파일에서 **첫 번째** `server_name` 줄이 443 블록인지 먼저 확인 (certbot이 만든 80 이동 블록은 보통 파일 끝에 있음):
```
sudo grep -nE "listen|server_name|ssl_certificate " /etc/nginx/sites-enabled/default
```
→ 첫 `server_name` 줄 근처에 `listen 443 ssl`·`ssl_certificate`가 있으면 아래 명령 그대로. 첫 줄이 80 블록이면 멈추고 결과를 보여주기

첫 번째 `server_name` 줄 바로 아래에만 넣기 (`0,/패턴/`: 처음 맞는 줄까지만, `--follow-symlinks`: 링크 유지):
```
sudo sed --follow-symlinks -i '0,/server_name lov3\.n-e\.kr univ3\.n-e\.kr;/s//&\n    if ($host = lov3.n-e.kr) { return 301 https:\/\/univ3.n-e.kr$request_uri; }/' /etc/nginx/sites-enabled/default
```
```
ls -l /etc/nginx/sites-enabled/default && sudo grep -n -A1 "server_name lov3.n-e.kr univ3.n-e.kr;" /etc/nginx/sites-enabled/default
```
→ 링크 그대로, 첫 번째 `server_name` 줄 다음 줄에만 `if ($host = lov3.n-e.kr) { return 301 https://univ3.n-e.kr$request_uri; }`
```
sudo nginx -t && sudo systemctl reload nginx
```
```
curl -sI https://lov3.n-e.kr/boards?scope=ALL | grep -iE "^HTTP|^location" && curl -sI http://lov3.n-e.kr/x | grep -iE "^HTTP|^location" && curl -sI https://univ3.n-e.kr | head -1
```
→ `301` + `location: https://univ3.n-e.kr/boards?scope=ALL`, http 옛 주소는 `301`(https 옛 주소 → 다시 새 주소, 두 번 이동), 새 주소 `200`
- 옛 주소에 저장된 로그인(브라우저 저장소)은 도메인이 달라서 새 주소에서 한 번 다시 로그인해야 함
- 인증서 갱신(HTTP-01)은 certbot nginx 플러그인이 80 블록에 확인용 경로를 임시로 넣어서 처리 → 26-4의 `renew --dry-run`을 이 단계 뒤에 한 번 더 실행해서 통과 확인

### 26-6. Google 브라우저 키 리퍼러
Google Cloud 콘솔 → API 및 서비스 → 사용자 인증 정보 → `lov3-maps-embed` → 웹사이트 제한사항에 **`https://univ3.n-e.kr/*` 추가** (옛 `https://lov3.n-e.kr/*`는 26-8까지 유지) → 저장 (반영에 몇 분 걸릴 수 있음)
- 확인: 새 주소에서 관리자 장소 관리의 지도 미리보기가 보이는지 (`RefererNotAllowedMapError`면 리퍼러 다시 확인)
- 서버용 Places 키(`GOOGLE_PLACES_API_KEY`)는 IP 제한이라 바꿀 것 없음

### 26-7. 사이트 확인 (https://univ3.n-e.kr, 휴대폰)
1. 시작 페이지 → 로그인 → 홈·게시판·글 상세 (주소창 자물쇠, 인증서 경고 없음)
2. 마이페이지 사진 1장 올리기·보기 (S3 서명 URL은 도메인과 무관)
3. 가입 화면 학교 메일 칸 학교 이름 표시(`/api/schools/lookup`)
4. `https://lov3.n-e.kr/boards` 열기 → 새 주소 `/boards`로 이동

### 26-8. 며칠 뒤 옛 도메인 정리
옛 주소 301은 **옛 도메인을 갖고 있는 동안 유지**하는 게 좋음 (북마크·검색 결과). 정리할 때(옛 도메인을 더 연장하지 않을 때):
1. 443 블록의 `if ($host = lov3.n-e.kr) {...}` 세 줄과 `server_name`의 `lov3.n-e.kr` 삭제 (80 블록의 `lov3.n-e.kr` 관련 줄도) → `sudo nginx -t && sudo systemctl reload nginx`
2. 새 인증서에서 옛 도메인 빼기: `sudo certbot --nginx --cert-name univ3.n-e.kr -d univ3.n-e.kr`
3. 옛 인증서 삭제: `sudo certbot delete --cert-name lov3.n-e.kr` → `sudo certbot renew --dry-run` 통과 확인
4. Google 키 리퍼러에서 `https://lov3.n-e.kr/*` 삭제
- 옛 도메인을 내도메인.한국에서 반납하기 전에 1~3을 먼저 (DNS가 사라진 뒤에는 옛 도메인 갱신이 실패해서 certbot이 오류 메일을 보냄)

### 26-9. 되돌리기
- 26-3·26-5 설정이 문제면: `sudo cp $BKD/nginx-default.bak "$(readlink -f /etc/nginx/sites-enabled/default)" && sudo nginx -t && sudo systemctl reload nginx` → 26-2 이전 상태(옛 인증서만 사용)
- 26-4 인증서가 문제면: 위로 설정을 먼저 되돌린 뒤 `sudo certbot delete --cert-name univ3.n-e.kr` (옛 인증서는 그대로라 영향 없음)
- 인증서 폴더가 망가졌을 때만: `sudo tar xzf $BKD/letsencrypt.tgz -C /` → `sudo nginx -t && sudo systemctl reload nginx`
- Google 키 리퍼러는 추가만 했으므로 되돌릴 필요 없음

### 26-10. 결과 기록
- 2026-12-09 도메인 이전 완료: 26-3 `server_name` 두 줄에 `univ3.n-e.kr` 추가 → 26-4 certbot 새 인증서 `univ3.n-e.kr`(SAN `univ3.n-e.kr`·`lov3.n-e.kr`, 만료 2027-03-09), 443 블록이 새 인증서 사용 → 26-5 위 `sed '0,/…/'` 방식으로 301 추가: `https://lov3.n-e.kr/...` → `301 https://univ3.n-e.kr/...`, 새 주소 200, `certbot renew --dry-run` 통과. 브라우저에서 옛 주소 → 새 주소 이동, 재로그인 후 정상
- 26-6 Google 브라우저 키 리퍼러: 지도 기능이 꺼져 있어서 **나중에 추가** (지도를 다시 켤 때 `https://univ3.n-e.kr/*`)
- 옛 인증서 `lov3.n-e.kr`은 되돌리기용으로 남아 있음, 26-8 정리 때 삭제

## 27. U4 배포 (시간표·학점 계산기·AI 시간표 정리, V35~V36) — Secret 추가 없음

시간표(직접 추가·수정), 학점 계산기, 시간표 글 붙여넣기 → AI 정리, 시간표 사진 → AI 인식(**베타**), 화면 개편(모바일 앱 바·아이콘 하단 탭·PWA)을 운영에 반영한다. EC2 명령은 root로, **한 줄씩**.

### 27-0. 전체 순서
| 순서 | 할 일 | 어디서 |
|---|---|---|
| 1 | 배포 전 확인: 전체 테스트, 프런트 빌드, `npm test` (27-1) | 로컬 |
| 2 | prod Lambda 코드 배포 + `MODEL_TIMETABLE_PARSE` + 테스트 (27-2) | AWS 콘솔 |
| 3 | 운영 DB 백업 + 행 수 (27-3) | EC2 |
| 4 | main 머지 → GitHub Actions 배포 | 사용자 요청 시 |
| 5 | 배포 확인: V35·V36, 표·컬럼, 설정, API (27-4) | EC2 |
| 6 | 사이트 확인 (27-5) | 브라우저 |
- **새 GitHub Secret 없음** (2026-12-10 확인): `f45cef1`(U3 배포) 이후 `application-prod.properties`에 늘어난 것은 고정값 `timetable.ai.log-raw-output=false` 하나뿐이고 `${...}` 환경변수는 그대로. `docker-compose.yml`·`.github/workflows`·`Dockerfile`도 바뀌지 않음. 새 설정은 모두 `application.properties`의 기본값(아래)
- 바뀌는 것(DB): 새 표 4개 `timetable_semester`, `timetable_course`(V36에서 `grade`·`exclude_from_gpa` 칸 추가), `timetable_course_time`, `grade_setting`. **기존 표는 바꾸지 않음** (새 표가 `member`를 FK로 참조, 회원 삭제 시 CASCADE). 동의 기록은 기존 `member_agreement`에 `TIMETABLE_PHOTO_AI` 줄로, AI 하루 횟수는 기존 `ai_daily_usage`·`member_daily_usage`에 `TIMETABLE_TEXT`·`TIMETABLE_IMAGE` 줄로 쌓임
- 새 설정값(`application.properties` 기본값, 운영에서 바꿀 것 없음): AI 하루 한도 글 `ai.limit.timetable-text=300`·회원 `ai.limit.timetable-text-per-member=10`, 사진 `ai.limit.timetable-image=100`·회원 `ai.limit.timetable-image-per-member=3`, 동의 버전 `agreement.version.timetable-photo-ai=v1`, 빈 시간 `timetable.free.*`·학기 기간 `timetable.term.*`·미팅 경고 `timetable.meeting-check-minutes=120`, 합치기 `timetable.ai.merge-gap-minutes=15`, 원문 로그 `timetable.ai.log-raw-output=false`
- 화면: 하단 탭 홈/시간표/게시판/미팅/프로필(관리자는 관리자 탭), 모바일 앱 바, PWA(`sw.js`·`manifest.json`·`index.html`은 프런트 Nginx에서 `no-cache`). 미팅 탭은 "준비 중"
- 사진 인식은 **베타**: Haiku 4.5 한계(격자 요일 일부 밀림·작은 글씨 오독·목록형 교시 해석 오류)로 버튼에 "베타", 미리보기에 항상 확인 띠 (SPEC 7-2)

### 27-1. 배포 전 확인 (로컬, `feature/ai-course`)
```
MYSQL_PASSWORD=... ./mvnw test
```
→ 마지막 `Tests run: …, Failures: 0, Errors: 0` + `BUILD SUCCESS` (S3 테스트 2개는 건너뜀)
```
cd frontend && npm run build && npm test
```
→ `✓ built`, `# fail 0`

### 27-2. prod Lambda (머지 전에, AWS 콘솔 서울 리전)
새 Lambda 코드는 기존 `place_extract`를 그대로 처리하므로 **머지 전에 먼저 올려도 운영에 영향 없음**. 새 함수·IAM·동시성 변경 없음 (AWS_AI_SETUP ⑩⑪).
1. Lambda → 함수 → **`lov3-ai-prod`** → **코드** 탭: 저장소 `lambda/lov3_ai/lambda_function.py` **전체**를 붙여넣기 → **Deploy**
2. **구성 → 환경 변수 → 편집**
   - ⚠️ **화면 위쪽 함수 이름이 `lov3-ai-prod`인지 꼭 확인** (dev와 헷갈려서 dev에 넣은 적 있음)
   - 기존 `MODEL_PLACE_EXTRACT`는 그대로 두고 **환경 변수 추가**: `MODEL_TIMETABLE_PARSE` = `global.anthropic.claude-haiku-4-5-20251001-v1:0` → 저장
   - `MODEL_TIMETABLE_IMAGE`는 넣지 않음 (없으면 사진도 `MODEL_TIMETABLE_PARSE`를 씀)
   - **CLI로 넣는다면 주의**: `aws lambda update-function-configuration --environment "Variables={...}"`는 환경변수 전체를 **바꿔치기**함 → 기존 `MODEL_PLACE_EXTRACT`를 같이 넣지 않으면 지워져서 관리자 장소 추출이 멈춤. 먼저 `aws lambda get-function-configuration --function-name lov3-ai-prod --query Environment`로 지금 값을 보고 전부 함께 넣을 것. 콘솔 사용을 권장
3. **테스트** 탭 (새 이벤트):
   - `{"task":"ping"}` → `statusCode` 200, body `models`에 `"place_extract"`·`"timetable_parse"`·`"timetable_parse:image"`가 모두 `global.anthropic.claude-haiku-4-5-20251001-v1:0`
   - `{"task":"timetable_parse","mode":"text","text":"자료구조 김교수 월 09:00-10:15 공학관101 3학점"}` → `statusCode` 200, body `text`에 `"name":"자료구조"`와 `"schedule":"월 09:00-10:15 공학관101"` 비슷한 값
   - `{"task":"timetable_parse","mode":"image","format":"jpeg","image":"!!!"}` → `statusCode` 400, `IMAGE_INVALID` (Bedrock 호출 없음)
4. 실행 결과 로그: `{"task": "timetable_parse", "model": ..., "inputTokens": ..., "outputTokens": ..., "ms": ...}`만 있고 붙여넣은 글·모델 출력이 없는지

### 27-3. 운영 DB 백업
```
BK=~/backup/$(date +%Y%m%d-%H%M)-pre-u4 && mkdir -p $BK && echo $BK
```
```
docker exec mysql_db sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysqldump -u "$MYSQL_USER" --single-transaction --no-tablespaces --default-character-set=utf8mb4 jpa' | gzip > $BK/jpa-full-pre-u4.sql.gz
```
```
docker exec mysql_db sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql -u "$MYSQL_USER" jpa -e "SELECT (SELECT COUNT(*) FROM member) members, (SELECT COUNT(*) FROM board) boards, (SELECT COUNT(*) FROM board_comment) comments, (SELECT COUNT(*) FROM member_agreement) agreements, (SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE() AND table_name LIKE \"timetable%\") timetable_tables, (SELECT MAX(CAST(version AS UNSIGNED)) FROM flyway_schema_history WHERE success = 1) version;"' | tee $BK/counts.txt
```
→ `version`이 `34`, `timetable_tables`가 `0`이어야 함 (아니면 멈추고 확인). `version`은 문자열 컬럼이라 반드시 `CAST`
```
gunzip -t $BK/jpa-full-pre-u4.sql.gz && ls -lh $BK
```
- 25-1의 `pre-u3` 백업은 U4 확인이 끝나면 지워도 됨. `pre-u4`는 U5 배포까지 보관

### 27-4. 배포 후 확인 (EC2)
```
docker logs backend 2>&1 | grep -E "Migrating schema|Started Univ3"
```
→ `"35 - timetable"`, `"36 - grade"` 두 줄 + `Started ...`
```
docker exec mysql_db sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql -u "$MYSQL_USER" jpa -e "SELECT MAX(CAST(version AS UNSIGNED)) version FROM flyway_schema_history WHERE success = 1; SELECT version, success FROM flyway_schema_history WHERE version IN (\"35\",\"36\"); SELECT COUNT(*) new_tables FROM information_schema.tables WHERE table_schema = DATABASE() AND table_name IN (\"timetable_semester\",\"timetable_course\",\"timetable_course_time\",\"grade_setting\"); SHOW COLUMNS FROM timetable_course WHERE Field IN (\"grade\",\"exclude_from_gpa\");"'
```
→ `36`, `35 1`·`36 1`, `new_tables` 4, `grade`·`exclude_from_gpa` 두 줄

**원문 로그가 운영에서 꺼져 있는지** (`timetable.ai.log-raw-output`, DEPLOY_ENV 4장):
```
docker exec backend printenv SPRING_PROFILES_ACTIVE
```
→ `prod`
```
docker exec backend sh -c 'cd /tmp && jar xf /app/app.jar BOOT-INF/classes/application-prod.properties && grep log-raw-output BOOT-INF/classes/application-prod.properties && rm -rf /tmp/BOOT-INF'
```
→ `timetable.ai.log-raw-output=false`
```
docker exec backend sh -c 'printenv | grep -i -c raw'
```
→ `0` (환경변수로 덮어쓰지 않음)
```
docker logs backend 2>&1 | grep -c "AI 출력 원문"
```
→ `0` (27-5의 글·사진 확인 뒤에 한 번 더 → 그때도 `0`. prod 프로필이면 설정이 true여도 코드가 끔)

API (관리자 토큰은 19-1과 같은 방법, bash):
```
curl -s -H "Authorization: Bearer $TOKEN" localhost:8087/timetables; echo
```
→ `{"currentYear":2026,"currentTerm":"FALL","semesters":[…]}` 모양 (기본 학기 + 학기 목록, 관리자는 보통 `[]`)
```
curl -s -o /dev/null -w "%{http_code}\n" -H "Authorization: Bearer $TOKEN" localhost:8087/grades
```
→ `200`
```
curl -s -H "Authorization: Bearer $TOKEN" localhost:8087/timetables/parse-text/usage; echo
```
→ `"dailyLimit":10`
```
curl -s -H "Authorization: Bearer $TOKEN" localhost:8087/timetables/parse-image/usage; echo
```
→ `"dailyLimit":3`
```
curl -s -X POST -H "Authorization: Bearer $TOKEN" localhost:8087/admin/ai/ping; echo
```
→ `"ok":true`, `"functionName":"lov3-ai-prod"`, `models.timetable_parse`가 Haiku 4.5
```
curl -s -o /dev/null -w "%{http_code}\n" localhost:8087/timetables
```
→ `401` (비로그인)

### 27-5. 사이트 확인 (브라우저, 휴대폰 화면 기준. 배포 전에 열어 둔 화면은 새로고침, PWA로 설치했으면 한 번 닫았다 열기)
0. 하단 탭 홈/시간표/게시판/미팅/프로필, 위쪽 앱 바 제목·뒤로 가기, 아이폰 아래쪽이 탭에 가리지 않는지
1. **시간표 직접 추가·수정·삭제** (학교 인증 계정 A): 빈 학기 화면 → 직접 추가 → 과목 이름·요일·시간 → 주간 표에 보임. 다른 과목을 같은 시간에 넣으면 "다른 과목과 시간이 겹쳐요" 경고(저장은 됨). 과목을 눌러 수정 → 반영, 삭제 → 사라짐. 학기 바꾸기(▾)
2. **학점 계산기**: 시간표 위 "시간표 | 학점" → 학점. 과목마다 성적 고르기 → 전체·전공 평점, 취득 학점. ⚙ 설정에서 4.3으로 바꾸고 A- 고르기 → 다시 4.5로 바꾸려 하면 막고 고칠 과목 안내. 졸업 목표 학점(예: 130) → 진행 막대, 비우면 숨김. "계산에서 빼기"
3. **글 붙여넣기 1번**: "붙여넣기" → 남은 횟수 띠 "하루 10번 · 오늘 N번 남았어요" → 예: `자료구조 김교수 월 09:00-10:15 공학관101 3학점` → "AI로 정리" → 미리보기(월 09:00~10:15) → 넣기 → 저장 → 표에 보임. 남은 횟수가 하나 줄었는지
4. **사진 1번**: "사진" 버튼에 **베타** 표시 → 처음이면 동의 창("동의하고 계속") → "이렇게 찍으면 잘 돼요" 예시·안내 → 시간표 캡처 고르기 → "AI로 읽기" → 미리보기 맨 위 **주황 띠 "사진 인식은 아직 정확하지 않아요…"** (요일이 이상하면 "AI가 요일을 잘못 읽었을 수 있어요…") → 저장하지 않고 닫아도 됨
5. **다른 계정에서 안 보이는지**: 같은 학교 계정 B로 로그인 → 시간표·학점 탭에 A의 과목·성적이 없음. B로 A의 프로필(게시판 작성자 창)을 열어도 시간표·성적이 없음. 주소창에서 A의 과목 번호로 `PUT·DELETE /timetables/courses/{id}`를 보낼 화면은 없지만 서버는 남의 과목을 404로 막음(테스트로 확인됨)
6. **`/privacy`**: "시간표·학점: 본인만 볼 수 있어요", "시간표 사진(선택, 처음 한 번 동의) … 사진은 저장하지 않아요 … 해외 리전에서 처리될 수 있어요", "시간표 글 붙여넣기(선택) … 메일·전화번호·학번 같은 긴 숫자는 가려요" 세 줄, AI 처리 항목의 국외 처리 문구
7. 27-4의 `grep -c "AI 출력 원문"` 다시 → `0`
8. 게시판 글 상세 위쪽 "<"(넓은 화면)·모바일 앱 바 뒤로 가기가 보던 목록으로

### 27-6. 되돌리기 (U4 배포가 잘못됐을 때)
**0. 백업 폴더 다시 잡기** (되돌리기는 보통 새 터미널에서 하므로 27-3의 `$BK`가 비어 있을 수 있음. B·C에서 씀)
```
ls -d ~/backup/*-pre-u4
```
→ 27-3에서 만든 폴더 하나 (여러 개면 배포 직전 시각의 것)
```
BK=~/backup/<위에서 나온 폴더 이름> && echo $BK && ls -lh $BK
```
→ `jpa-full-pre-u4.sql.gz`(와 `counts.txt`)가 보여야 함. **폴더가 없거나 비어 있으면 멈추고 확인** (B·C를 진행하지 않음)

V35·V36은 **새 표만 만들고 기존 표는 바꾸지 않으므로** 보통은 앱만 되돌리면 됨. 동의(`member_agreement`)·하루 횟수(`ai_daily_usage`·`member_daily_usage`) 줄은 문자열 값이라 옛 코드가 읽어도 문제 없음.

**A. 앱만 되돌리기 (먼저 시도)**
1. 작업 브랜치에서 U4 커밋들을 `git revert`한 커밋을 main에 올림 (강제 푸시 안 함) → GitHub Actions 배포
2. `docker logs backend 2>&1 | grep -E "Flyway|Started Univ3|ERROR" | tail -20`
   - `Started ...`면 끝. 새 표 4개와 `flyway_schema_history`의 35·36 줄은 남아 있지만 옛 코드는 쓰지 않음 (Flyway 기본값이 로컬에 없는 "앞선(future)" 마이그레이션을 무시하기 때문 — 실제 운영에서 시험한 적은 없으므로 로그로 확인)
   - Flyway 검증 오류(`Validate failed`, `applied migration not resolved locally` 등)로 안 뜨면 B
   - 회원 탈퇴는 새 표가 `ON DELETE CASCADE`라 옛 코드에서도 됨

**B. DB에서 V35·V36만 걷어내기 (A가 실패했거나, 다시 배포하기 전에 깨끗이 지울 때)** — 새 표의 시간표·성적 데이터만 사라지고 게시판·회원 등 다른 데이터는 그대로
```
docker stop backend
```
```
docker exec mysql_db sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysqldump -u "$MYSQL_USER" --single-transaction --no-tablespaces --default-character-set=utf8mb4 jpa timetable_semester timetable_course timetable_course_time grade_setting' | gzip > $BK/u4-tables-before-drop.sql.gz && gunzip -t $BK/u4-tables-before-drop.sql.gz
```
(지우기 전 새 표만 따로 보관 — 시간표를 넣은 회원이 있었다면 나중에 되살릴 수 있게)
```
docker exec mysql_db sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql -u "$MYSQL_USER" jpa -e "DROP TABLE IF EXISTS timetable_course_time, timetable_course, timetable_semester, grade_setting; DELETE FROM flyway_schema_history WHERE version IN (\"35\",\"36\"); DELETE FROM member_agreement WHERE agreement_type = \"TIMETABLE_PHOTO_AI\"; SELECT MAX(CAST(version AS UNSIGNED)) version FROM flyway_schema_history WHERE success = 1;"'
```
→ `34` (표는 자식부터 지움: `timetable_course_time` → `timetable_course` → `timetable_semester`, `grade_setting`. `timetable_course`의 `grade`·`exclude_from_gpa` 칸은 표와 함께 사라짐. `ai_daily_usage`·`member_daily_usage`의 시간표 줄은 남아도 됨)
- 그다음 A의 되돌린 코드로 배포 (또는 고친 U4 코드를 다시 배포하면 V35·V36이 처음부터 다시 적용됨)

**C. 전체 복원 (B로도 안 될 때만)** — 27-3 이후 쓴 글·댓글·가입 회원이 모두 사라짐
```
docker stop backend
```
```
docker exec mysql_db sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql -u "$MYSQL_USER" jpa -e "SET FOREIGN_KEY_CHECKS=0; DROP TABLE IF EXISTS timetable_course_time, timetable_course, timetable_semester, grade_setting; SET FOREIGN_KEY_CHECKS=1;"'
```
(덤프에 없는 새 표를 먼저 지움 — `member`를 다시 만들 때 FK가 걸리지 않게)
```
gunzip < $BK/jpa-full-pre-u4.sql.gz | docker exec -i mysql_db sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql --default-character-set=utf8mb4 -u "$MYSQL_USER" jpa'
```
→ 27-3의 행 수 명령으로 `counts.txt`와 같은지(`version` 34, `timetable_tables` 0) 확인 → A의 되돌린 코드로 배포
- prod Lambda는 되돌리지 않아도 됨 (새 코드가 `place_extract`를 그대로 처리, `MODEL_TIMETABLE_PARSE`는 남아도 무해)

### 27-7. 운영 확인 기록
- 2026-12-10 27-1 로컬 테스트(456개 중 454 통과, S3 2개 건너뜀)·프런트 빌드·`npm test` 통과, 27-2 prod Lambda(`lov3-ai-prod`) 코드 Deploy·`MODEL_TIMETABLE_PARSE` 추가·테스트, 27-3 백업(`version` 34, timetable 표 0개)
- 2026-12-10 main 머지(`1cd05ad`, fast-forward). **첫 GitHub Actions 실행(48346743415)은 "Maven 빌드" 단계에서 `mvnw`가 Maven 배포 파일(`apache-maven-3.9.16-bin.zip`)을 내려받지 못해 실패**(일시 오류, 빌드 전이라 EC2는 그대로) → 실패한 작업 재실행으로 성공. 01:18 운영 적용
- 27-4: 마이그레이션 `35 - timetable`·`36 - grade` + `Started`, `version` 36, 새 표 4개, `SPRING_PROFILES_ACTIVE` prod, 원문 로그(`AI 출력 원문`) 0줄, `/admin/ai/ping` ok·`lov3-ai-prod`·`timetable_parse`·`timetable_parse:image` 모두 Haiku 4.5
- 27-5 사진(베타): 신구대 두 번째 캡처에서 오후 줄(6~9교시)은 맞고 오전 줄(2~4교시) 두 과목이 하루씩 밀림 → 모델 한계로 확인(SPEC 7-2, `TimetableRealOutputTest`)
- 2026-12-10 U4 후속 배포: main `ed30118`(fast-forward, 마이그레이션 없음 → 백업 생략), GitHub Actions(48353586062) 한 번에 성공, 01:49 완료. 시간표 버튼 줄(붙여넣기·사진 베타·+ 과목·휴지통 한 줄, 이 학기 지우기는 휴지통 아이콘), 강의실 여러 줄 공백 이어 붙이기(30자 넘으면 첫 줄), 테스트·Lambda 예시의 교수 이름 가짜로 교체. dev·prod Lambda는 사용자가 최신 코드로 다시 배포

## 28. U5 배포 (2026-12-10) — 연락처 데이터 삭제가 들어간 배포

> **[기록용]** 2026-12-10 20:34(한국 시각) 운영 배포 끝남: main `c305817`, V37~V42 (GitHub Actions 성공 기록. 직전 배포 `ed30118`에는 V42가 없음). 이후 개인 연락처 기능은 없음 (U5-5, 0f72920, SPEC 6장).
>
> **`CONTACT_ENCRYPTION_KEY`(GitHub Secret)와 `member-contact-pre-u5.sql.gz` 삭제 예정일: 2027-01-09** (2026-12-10 + 30일). 삭제는 사용자가 직접. 삭제한 날: (아직)

U5 구현 완료(2026-12-10, U5-1~U5-5). **연락처(`member_contact`) 삭제 마이그레이션(U5-5, **V42**)을 운영에 적용하기 전에 반드시 아래 백업부터** (2026-12-09 결정, SPEC 9-5). 마이그레이션 번호: V37·V38(U5-1·2), V39·V40(U5-3), **V41(U5-4 노쇼 신고·매칭 열람 기록)**, **V42(U5-5 `member_contact` 삭제)**:
1. 전체 덤프 (25-1과 같은 방식, 폴더 이름 `pre-u5`)
2. `member_contact`만 따로 덤프: `mysqldump ... jpa member_contact` → `member-contact-pre-u5.sql.gz` (값은 암호화된 상태로 들어 있음, `CONTACT_ENCRYPTION_KEY`가 없으면 읽을 수 없음)
3. 행 수 기록: `SELECT COUNT(*) FROM member_contact;` → `counts.txt`
4. `gunzip -t`로 두 덤프 확인 → 그다음 머지·배포
5. **Google Cloud 콘솔 할당량** (GOOGLE_PLACES_SETUP ⑪-2, 프로젝트 단위라 로컬 확인 때 이미 열었으면 확인만): `SearchNearbyRequest per day` **40**, `GetPhotoMediaRequest per day` **40**. 안 열면 카페 추천이 비고(검색만), 사진은 기본 그림. 운영 키 `lov3-places-prod`의 API 제한(`Places API (New)`만)·IP 제한 확인 (⑪-3)
   - **V40**(`meeting.hidden_date`, 관리자 목록 숨기기)도 같이 적용됨. 칸 추가만
   - **V41**(U5-4: `meeting_noshow_report`, `meeting_match_access_log`)도 같이 적용됨. 표 추가만
   - **V42**(U5-5: `member_contact` 삭제)는 위 1~4 백업을 끝낸 뒤에만 들어가는 배포에 포함
   - **V39**(U5-3: `school.google_place_id`, `meeting_cafe`, `meeting_match` 링크·카페·취소 칸, `meeting_match_member.leader_ack_date`, `meeting_warning`)가 같이 적용됨. 표·칸 추가만이라 기존 데이터는 그대로
   - 배포 뒤: 관리자 → 학교 관리 → 미팅 켠 학교마다 **학교 위치 → 정하기**(학교 이름으로 Google 검색 → 고르기). 위치가 없는 학교의 모임은 추천 카페 없이 대표 검색만
6. **V42 적용 확인** (배포 직후, 값은 출력하지 않음):
```
docker logs backend 2>&1 | grep -E "Migrating schema|now at version|Started Univ3"
```
→ `"42 - drop member contact"` 적용, `now at version v42`, `Started ...`
```
docker exec mysql_db sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql -N -u "$MYSQL_USER" jpa -e "SHOW TABLES LIKE '"'"'member_contact'"'"'; SELECT version, success FROM flyway_schema_history WHERE version = '"'"'42'"'"';"'
```
→ 첫 줄 없음(표 삭제됨), `42  1`. 사이트: 마이페이지에 연락처 카드가 없는지, 미팅 탭·매칭 결과 화면이 그대로 열리는지
7. 배포 후 30일이 지나면 GitHub Secret `CONTACT_ENCRYPTION_KEY` 삭제 + `member-contact-pre-u5.sql.gz` 삭제 (**2027-01-09**, 아래 **30일로 확정**). 지운 날짜를 이 장 머리에 남김
- 요약 순서: **운영 배포 전 `member_contact` 덤프 백업(1~4) → V42 적용 확인(6) → 30일 뒤 `CONTACT_ENCRYPTION_KEY` 시크릿·백업 파일 삭제(7)**
- 코드에서는 이미 키 참조를 지웠으므로(U5-5) 배포 후 앱은 키 없이 시작함. Secret이 남아 있어도 `.env`에 쓰이지 않음
- 되돌리기: 삭제 전 덤프로 표 복원 (키는 GitHub Secret에 그대로 있어야 함 — 키를 지우는 건 복원 기간이 지난 뒤)
- **`CONTACT_ENCRYPTION_KEY` 정리 (2026-12-10 결정)**: U5 코드에서는 키 설정(properties·`docker-compose.yml`·`deploy.yml`)을 지우지만, **GitHub Secret의 키 값은 바로 지우지 않음**. 연락처 백업(`member-contact-pre-u5.sql.gz`)을 복원할 일이 없다고 판단되는 기간(**U5 운영 적용 후 30일로 확정**, 2026-12-10)이 지나면 그때 GitHub → Settings → Secrets에서 `CONTACT_ENCRYPTION_KEY` 삭제 + 백업 파일도 함께 삭제. 키 값은 화면·파일·로그에 꺼내지 않음

## 29. 이미지 이름 변경 배포 (jwt-app → univ3-backend, lov3-frontend → univ3-frontend) — Secret 추가 없음

- 바뀌는 것: `deploy.yml`이 새 이름으로 빌드·푸시·pull, `docker-compose.yml`이 새 이름을 씀. 코드·DB·Secret은 그대로.
- Docker Hub: 처음 push할 때 `univ3-backend`·`univ3-frontend` 저장소가 자동으로 생긴다. 공개·비공개는 계정 기본 설정을 따르므로 머지 전에 확인(무료 계정은 비공개 저장소 수 제한).
- **옛 저장소(`jwt-app`, `lov3-frontend`)는 과제 채점 끝날 때까지 유지** (과제 보고서에 `jwt-app:assignment`, `lov3-frontend:assignment`가 들어 있음). 지우지 않는다.

① 머지 전, EC2에서 지금 돌고 있는 예전 이미지에 새 이름의 롤백 태그 (6-7 롤백 명령을 그대로 쓰려고):
```
docker tag $U/jwt-app:latest $U/univ3-backend:rollback && docker tag $U/lov3-frontend:latest $U/univ3-frontend:rollback && docker images | grep rollback
```
② 머지 → Actions 배포. 확인:
```
docker ps --format '{{.Names}} {{.Image}}'
docker logs backend 2>&1 | grep -E "Migrating schema|Started Univ3"
```
→ backend `…/univ3-backend:latest`, frontend `…/univ3-frontend:latest`, `Started Univ3Application`. 사이트·`/api/features` 200
③ 문제 없으면 EC2에 남은 예전 이름 이미지 정리 (Docker Hub 저장소는 그대로):
```
docker image rm $U/jwt-app:latest $U/lov3-frontend:latest; docker image prune -f && df -h /
```
- 롤백이 필요하면 6-7 ②만 실행(이번 배포는 DB 변경이 없어서 ①은 필요 없음, ①에서 붙인 `univ3-*:rollback`이 예전 버전).

## 30. 관리자 지표 배포 (V43) — Secret 추가 없음

- 바뀌는 것: V43 `stat_daily` 표 추가 + 인덱스 5개(`member` 2, `board`, `board_comment`, `report`). 표·인덱스 추가만이라 기존 데이터는 그대로.
① 머지 전 EC2에서 전체 백업 (25-1과 같은 방식, 폴더 이름 `pre-v43`), 롤백 태그(29장 ①처럼 지금 도는 `univ3-*:latest`에 `:rollback`)
② 머지 → Actions 배포. 확인:
```
docker logs backend 2>&1 | grep -E "Migrating schema|now at version|Started Univ3|지표 집계"
```
→ `"43 - stat daily"`, `now at version v43`, `Started Univ3Application`, `지표 집계(시작할 때): N칸` (처음 켜질 때 남아 있는 과거를 채움)
③ 관리자 → 지표 탭이 열리는지, 다음 날 로그에 `지표 집계(매일)`이 있는지
- 롤백: 이전 이미지로만 되돌리면 됨(6-7 ②). 이전 코드는 `stat_daily`를 쓰지 않으므로 표는 그대로 둬도 됨.

## 31. 우리 과 시간표·과목 목록 배포 (V44·V45·V46 한 번에) — Secret 추가 없음

- 바뀌는 것: 세 마이그레이션이 한 번에 차례로 실행됨. 기존 시간표·과목·성적은 그대로(칸 추가만, 지우는 것은 V44·V45가 만든 표·칸뿐)
  - V44: `timetable_semester`에 `share_*` 칸·관리자 등록분 CHECK·유니크, 공유 설정·신고 표 생성
  - V45: 숨김 표·`share_hidden_id`, 신고 표 다시 만들기
  - V46: 공유 시절 표·칸 걷어냄, `share_key_version`, `timetable_course.name_key`·`course_key` + 인덱스, `timetable_catalog_setting`·`timetable_catalog_hidden` 생성
- 설정(`application.properties`, Secret 아님): `timetable.catalog.min-courses=3`, `timetable.catalog.search-per-minute=60`, `timetable.catalog.recalculate-on-start=true`, `ai.limit.timetable-text-per-admin=50`
- 방침이 바뀌는 배포라 **시행일을 먼저 정하고** 머지함 (방침 화면과 공지가 같은 날짜)

### 31-1. 머지 전
① 시행일 정하기 → `frontend/src/pages/Policy.jsx`의 `EFFECTIVE_DATE`와 `docs/notices/2026-12_course_catalog_notice.md`의 `[시행일]` 자리(본문 두 군데, 맨 위 안내 줄은 지움)를 같은 날짜로 바꿔 `feature/ai-course`에 커밋. 시행일은 배포하는 날이나 그 뒤
② EC2 백업 (폴더 `pre-v46`):
```
BK=~/backup/$(date +%Y%m%d-%H%M)-pre-v46 && mkdir -p $BK && echo $BK
```
```
docker exec mysql_db sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysqldump -u "$MYSQL_USER" --single-transaction --no-tablespaces --default-character-set=utf8mb4 jpa' | gzip > $BK/jpa-full-pre-v46.sql.gz && gunzip -t $BK/jpa-full-pre-v46.sql.gz && ls -lh $BK
```
```
docker exec mysql_db sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql -u "$MYSQL_USER" jpa -e "SELECT (SELECT COUNT(*) FROM timetable_semester) semesters, (SELECT COUNT(*) FROM timetable_course) courses, (SELECT COUNT(*) FROM timetable_course WHERE grade IS NOT NULL) grades, (SELECT COUNT(*) FROM timetable_course_time) times, (SELECT MAX(CAST(version AS UNSIGNED)) FROM flyway_schema_history WHERE success = 1) version;"' | tee $BK/counts.txt
```
→ `version`이 `43`이어야 함 (아니면 멈추고 확인)
③ 롤백 태그 (지금 도는 이미지):
```
docker tag $U/univ3-backend:latest $U/univ3-backend:rollback && docker tag $U/univ3-frontend:latest $U/univ3-frontend:rollback && docker images | grep rollback
```

### 31-2. 머지 → Actions 배포 → 확인
```
docker logs backend 2>&1 | grep -E "Migrating schema|now at version|Started Univ3|비교값 다시 계산"
```
→ `"44 - timetable share"`, `"45 - timetable share report"`, `"46 - timetable catalog"`, `Successfully applied 3 migrations ... now at version v46`, `Started Univ3Application`
→ `시간표 비교값 다시 계산: N건, 실패 0건`은 **처음 배포에는 안 나오는 게 정상** (아직 목록에 쓰인 시간표가 없어서 0건이면 찍지 않음). `시간표 비교값 다시 계산 실패`(WARN)가 보이면 멈추고 확인
```
docker exec mysql_db sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql -u "$MYSQL_USER" jpa -e "SELECT (SELECT COUNT(*) FROM timetable_semester) semesters, (SELECT COUNT(*) FROM timetable_course) courses, (SELECT COUNT(*) FROM timetable_course WHERE grade IS NOT NULL) grades, (SELECT COUNT(*) FROM timetable_course_time) times, (SELECT MAX(CAST(version AS UNSIGNED)) FROM flyway_schema_history WHERE success = 1) version, (SELECT COUNT(*) FROM timetable_catalog_setting) settings, (SELECT COUNT(*) FROM timetable_catalog_hidden) hidden;"'
```
→ 앞의 네 숫자가 `counts.txt`와 같고 `version` `46`, `settings`·`hidden` `0`
- 화면: 회원 시간표에 안내 띠([확인] 뒤 다시 안 나옴), 프로필 학교 인증 칸의 "쓰지 않기" 스위치, `/privacy` 시행일, 관리자 → 시간표 탭·지표 탭 아래 "우리 과 시간표·과목 목록"
- 다음 날 04:30 로그에 보관 기간 정리 오류가 없는지

### 31-3. 배포 뒤
① 공지 올리기: `docs/notices/2026-12_course_catalog_notice.md`(시행일을 넣은 것)를 관리자 계정으로 게시판에 올림 (전체 게시판 자유. 학교별로도 올릴지는 운영자가 정함)
② EC2에서 자동완성 속도 한 번 재기: 학교 인증한 회원 계정으로 PC 브라우저에서 시간표 → 과목 추가 → 과목 이름에 두 글자 입력 → 개발자 도구 Network에서 `catalog/courses/search` 요청의 Waiting(TTFB)을 5번 보고 가운데 값을 기록 (로컬 MySQL 측정은 5,000명 학교 기준 쿼리 약 15ms, 2026-12-18). 데이터가 적을 때라 참고 값이고, 결과는 로드맵 진행 로그에 적음
- 토큰을 복사해서 curl로 재지 않음 (토큰이 터미널 기록에 남음)

### 31-4. 롤백
- **이미지만 되돌리면 됨** (6-7 ②, ③에서 붙인 `univ3-*:rollback`). DB는 v46 그대로 둠
- 확인한 것 (2026-12-18):
  - 옛 코드(V43까지)가 v46 DB에서 켜짐: Flyway가 미래 버전(V44~V46)을 무시하고 검사를 통과, 실행하는 마이그레이션 없음 (`jpa_test`에서 옛 마이그레이션 파일로 확인)
  - 새 칸은 모두 NULL 허용이라 옛 코드가 과목을 넣고 고칠 수 있음. `source`에 `CATALOG`가 있어도 옛 코드는 글자로만 읽음
  - 옛 코드의 시간표 쿼리는 모두 회원 번호로 찾아서 관리자 등록분(`member_no` NULL)이 섞이지 않음. 새 표(`timetable_catalog_*`)는 옛 코드가 안 씀
- 되돌린 동안 회원이 과목을 고치면 비교값이 안 바뀜 → **새 코드로 다시 배포할 때** 켜기 전에 아래를 한 번 실행하면, 켜질 때 표시가 있는 회원 시간표를 모두 다시 계산함(로그 `시간표 비교값 다시 계산: N건`)
```
docker exec mysql_db sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql -u "$MYSQL_USER" jpa -e "UPDATE timetable_semester SET share_key_version = NULL WHERE share_school_id IS NOT NULL;"'
```
- DB까지 되돌려야 하면(새 표를 지우고 싶을 때만): 백업 `jpa-full-pre-v46.sql.gz`로 복원. 배포 뒤 들어온 다른 데이터(글·가입 등)도 같이 사라지므로 마지막 수단
