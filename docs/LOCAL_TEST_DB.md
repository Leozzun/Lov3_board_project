# 로컬 테스트 DB (`jpa_test`)

2026-12-09부터 테스트(`./mvnw test`)는 개발 DB `jpa`가 아니라 **테스트 전용 DB `jpa_test`**에 붙는다.
- 설정: `src/test/resources/config/application-dev.properties` (테스트 실행 때만 `spring.datasource.url`을 `jpa_test`로 바꿈. 사용자·비밀번호는 개발과 같은 `hong` / `MYSQL_PASSWORD`)
- 이유: 테스트가 개발 DB의 데이터를 지우고(U1의 V21처럼), 아직 확인 안 한 마이그레이션을 개발 DB에 먼저 적용하던 문제
- `jpa_test`는 비어 있어도 됨: 테스트가 처음 뜰 때 Flyway가 V1부터 전부 실행해서 표를 만듦

## 처음 한 번: DB 만들기 (root 계정)
로컬 MySQL은 소켓 대신 TCP로 접속 (`/tmp/mysql.sock` 없음):
```
mysql -h127.0.0.1 -P3306 -uroot -p -e "CREATE DATABASE IF NOT EXISTS jpa_test DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci; GRANT ALL PRIVILEGES ON jpa_test.* TO 'hong'@'%'; FLUSH PRIVILEGES;"
```
확인:
```
mysql -h127.0.0.1 -uhong -p -e "SHOW GRANTS"
```
→ `GRANT ALL PRIVILEGES ON \`jpa_test\`.* TO \`hong\`@\`%\`` 줄이 있으면 됨

## 테스트 실행
```
MYSQL_PASSWORD=<로컬 hong 비밀번호> ./mvnw -q -B test
```

## 다시 깨끗하게 (마이그레이션을 고쳐서 처음부터 돌려야 할 때)
```
mysql -h127.0.0.1 -uroot -p -e "DROP DATABASE jpa_test; CREATE DATABASE jpa_test DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci; GRANT ALL PRIVILEGES ON jpa_test.* TO 'hong'@'%';"
```

## 참고
- 테스트 커넥션 풀은 3개 (`src/test/resources/config/application.properties`): 테스트는 설정이 다른 Spring 컨텍스트가 여러 개 동시에 떠 있어서 기본 10개면 로컬 MySQL 최대 연결 수(151)를 넘음 ("Too many connections")
- 개발 DB `jpa`는 앱을 직접 띄울 때만 쓰임 (마이그레이션도 앱을 띄울 때 적용)
- 2026-12-09 이전 테스트 실행으로 `jpa`에는 이미 V19~V22가 적용돼 있음 (U1 로컬 확인용으로 그대로 둬도 됨)
- 운영 DB와는 상관없음
