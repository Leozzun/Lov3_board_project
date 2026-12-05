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
| `backend` | `SPRING_JWT_SECRET`, `MYSQL_URL`, `MYSQL_USER`, `MYSQL_PASSWORD`, `SPRING_PROFILES_ACTIVE=prod` | `application.properties`, `application-prod.properties` |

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
- S3 실제 업로드 확인(선택): `S3_IT=true MYSQL_PASSWORD=... ./mvnw test -Dtest=S3FileServiceIntegrationTest` — `dev/test/`에 올렸다가 지움
- 로컬 값도 커밋하지 않는다. `.env` 파일을 쓰면 `.gitignore`에 들어 있는지 먼저 확인.

---

## 5. 삭제된 비밀값

- LiveKit api-key / api-secret: 기능 삭제(1단계)와 함께 설정에서 제거. git 히스토리에 남아 있으므로 LiveKit 콘솔에서 키 폐기(사용자 담당).
- `application.properties`의 JWT 기본 secret, `application-dev.properties`의 DB 비밀번호, `docker-compose.yml`의 root 비밀번호: 환경변수로 변경(1단계).
