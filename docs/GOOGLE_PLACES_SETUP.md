# Google Places API 설정 (콘솔 순서, 7단계)

결정 사항 (2026-12-07, 7단계): 개인 Google Cloud 프로젝트 하나, **키 2개**(운영·로컬), Places API (New)만 사용.
키는 환경변수 `GOOGLE_PLACES_API_KEY`로만 받음 (운영은 GitHub Secret, 로컬은 셸·IntelliJ). 저장소·문서·채팅에 키와 IP를 쓰지 않음.

순서: ① 프로젝트 → ② 결제 연결 → ③ API 사용 설정 → ④ 키 2개 (+ ④-2 지도 Embed용 브라우저 키) → ⑤ 할당량 → ⑥ 예산 알림 → ⑦ 로컬 확인
(가격 ⑧, 지켜야 할 규칙 ⑨, 문제 해결 ⑩)

- 아래 `<ElasticIP>`는 EC2 콘솔 → 탄력적 IP에서 확인해 직접 넣음. 문서·커밋에 실제 값을 쓰지 말 것.
- 콘솔 언어는 오른쪽 위 설정(톱니바퀴) → 환경설정 → 언어 → 한국어.

---

## ① 프로젝트 만들기

Google Cloud 콘솔(console.cloud.google.com) → 위쪽 프로젝트 선택 메뉴 → **새 프로젝트**
- 프로젝트 이름 `lov3`, 조직 없음 → **만들기**
- 만든 뒤 위쪽 프로젝트 선택 메뉴에서 `lov3`가 선택돼 있는지 확인하고 아래를 진행

---

## ② 결제 계정 연결

왼쪽 메뉴 → **결제** → "이 프로젝트에는 결제 계정이 없습니다" → **결제 계정 연결** (없으면 **결제 계정 만들기**, 카드 등록)
- Places API는 결제 계정이 연결돼 있어야 호출된다 (무료 사용량 안이어도 필요).
- 신규 무료 체험 크레딧이 나오면 받아 둬도 됨. 체험이 끝나도 자동으로 유료 전환되지 않는 경우가 많지만, 화면 문구를 확인.

---

## ③ API 사용 설정

왼쪽 메뉴 → **API 및 서비스** → **라이브러리** → `Places API (New)` 검색 → **사용**
- **옛 "Places API"가 아니라 "Places API (New)"** 를 켤 것. 이름이 비슷하니 "(New)" 확인.
- 지도 표시(Maps JavaScript API)·사진은 8단계에서 필요할 때 따로 켬.

---

## ④ API 키 2개

**API 및 서비스** → **사용자 인증 정보** → **사용자 인증 정보 만들기** → **API 키** → 만들어진 키 → **키 수정**(연필)

**운영 키** `lov3-places-prod`
1. 이름: `lov3-places-prod`
2. **애플리케이션 제한사항**: **IP 주소** → 항목 추가 → `<ElasticIP>` → 완료
   - EC2의 Docker 컨테이너에서 나가는 요청도 EC2의 Elastic IP로 나가므로 이것 하나면 됨
3. **API 제한사항**: **키 제한** → `Places API (New)`만 체크
4. **저장** → 키 값 복사 → GitHub 저장소 → Settings → Secrets and variables → Actions → **New repository secret**
   - 이름 `GOOGLE_PLACES_API_KEY`, 값: 운영 키 (비밀번호 관리자에도 보관)

**로컬 키** `lov3-places-dev`
1. 이름: `lov3-places-dev`
2. **애플리케이션 제한사항**: **없음** (집·카페 IP가 바뀌어서)
3. **API 제한사항**: **키 제한** → `Places API (New)`만 체크
4. **저장** → 키 값은 비밀번호 관리자에 보관, 로컬 실행 때 환경변수로 (⑦)

- 제한을 저장한 뒤 반영까지 최대 몇 분 걸릴 수 있다.
- 키가 노출되면: 같은 화면에서 **키 다시 생성** → Secret·로컬 값 교체 → 예전 키 삭제.

### ④-2 지도 Embed용 브라우저 키 `lov3-maps-embed` (7-4 보완)

장소 상세의 지도(iframe)는 **브라우저가 직접** Google을 부르므로 키가 페이지에 그대로 보인다. 그래서 서버 키(①~④)와 따로 만들고 **사이트 주소와 Embed API로만** 제한한다.

> 2026-12-08: 지도가 화면을 크게 차지해서 **지금은 숨김** (`PlaceDetail.jsx`의 `SHOW_EMBED_MAP = false`). 키·Secret·빌드 연결은 그대로 두고, 8단계(사진) 뒤 다시 켤지 결정. 켜면 아래 설정 그대로 바로 보임.

1. **API 및 서비스** → **라이브러리** → `Maps Embed API` 검색 → **사용**
2. **사용자 인증 정보** → **사용자 인증 정보 만들기** → **API 키** → **키 수정**
   - 이름: `lov3-maps-embed`
   - **애플리케이션 제한사항**: **웹사이트** → 항목 추가 (하나씩)
     - `https://univ3.n-e.kr/*` (2026-12-09 도메인 이전, DEPLOY_ENV 26장)
     - `https://lov3.n-e.kr/*` (옛 도메인, 26-8 정리 때 삭제)
     - `http://localhost:3000/*` (로컬 Vite 개발 서버)
     - (www 주소를 쓰면 `https://www.univ3.n-e.kr/*`도)
   - **API 제한사항**: **키 제한** → `Maps Embed API`만 체크 → **저장**
3. **운영**: GitHub → Settings → Secrets and variables → Actions → **New repository secret** → 이름 `GOOGLE_MAPS_EMBED_KEY`, 값: 이 키
   - `deploy.yml`이 프론트 이미지 빌드 때 `--build-arg VITE_GOOGLE_MAPS_EMBED_KEY`로 넣음 (빌드 결과 JS에 들어가는 공개 값)
   - **Secret 먼저 → 머지.** Secret이 없으면 지도 칸 없이 빌드됨 (나머지는 정상)
4. **로컬**: `frontend/.env.example`을 `frontend/.env.local`로 복사 → `VITE_GOOGLE_MAPS_EMBED_KEY=키` → `npm run dev` 다시 시작
   - `.env.local`은 `.gitignore`에 있어 커밋되지 않음 (`git status`로 한 번 확인)
- 서버 키(Places API)와 섞지 말 것: 서버 키는 IP 제한이라 브라우저에서 쓰면 거부되고, 브라우저 키에 Places API를 열면 누구나 Places를 호출할 수 있게 됨
- 확인: 장소 상세에서 지도가 보이면 끝. 회색 칸에 "This API project is not authorized…"·"RefererNotAllowedMapError"면 ⑩

---

## ⑤ 할당량 (Google 쪽 상한)

콘솔 → **Google Maps Platform** → **할당량** → API 선택: `Places API (New)`
- API 메서드별로 **하루(per day)·분당(per minute)** 한도가 있다 (2026-12-08 콘솔 확인).
- 바꿀 항목 체크 → **수정** → 값 입력 → **요청 제출** (낮추는 것은 바로 반영)

| 항목 (콘솔 이름) | 값 | 용도 |
|---|---|---|
| `SearchTextRequest per day` | **200** | Text Search (앱 한도 150보다 조금 크게) |
| `SearchTextRequest per minute` | **30** | |
| `GetPlaceRequest per day` | **400** | Place Details (앱 한도 300보다 조금 크게) |
| `GetPlaceRequest per minute` | **60** | |
| `AutocompletePlacesRequest per day` | **0** (0이 안 되면 1) | 쓰지 않음 |
| `SearchNearbyRequest per day` | **0** (0이 안 되면 1) → **U5 배포 전에 40** | U5 미팅 카페 추천 후보 (SPEC 9-7). 모임 승인 때 학교마다 주 1회, 앱 하루 한도 30보다 조금 크게. FieldMask에 평점·리뷰 수 → Nearby Search **Enterprise** (⑪-5) |
| `GetPhotoMediaRequest per day` | **0** (0이 안 되면 1) → 사진 기능(U1-a) 배포 전에 **앱 사진 전체 한도보다 조금 크게** (예: 앱 100 → 120, 앱 30 → 40) | 장소 대표 사진 (SPEC 19). 사진 1장 = 1회, Place Details Photos SKU 월 1,000건 무료 |

- **실제 하루 방어선은 앱의 하루 호출 제한** (`ai_daily_usage`의 `GOOGLE_TEXT_SEARCH` 150, `GOOGLE_DETAILS` 300, 7-2). 콘솔 한도는 앱 버그나 키 유출 때의 보조.
- Details는 **회원 1명당 하루 50**도 따로 셈 (`member_daily_usage`, `google.places.limit.details-per-member`, 7-4). 개인 상한에 걸리면 전체 한도는 깎지 않음.
- 장소 상세의 Google 정보는 **로그인 회원만** 조회 (비로그인은 저장된 이름 + place_id 지도 링크). 같은 장소는 브라우저 탭 메모리에서만 10분 재사용(저장 없음).
- 콘솔 한도를 넘으면 Google이 `429`를 돌려주고, 앱은 "Google Places API 할당량을 넘었어요"로 안내한다.
- 하루 한도는 태평양 시간 자정에 초기화된다(Google 기준). 앱 한도는 서울 자정.

---

## ⑥ 예산 알림

왼쪽 메뉴 → **결제** → **예산 및 알림** → **예산 만들기**
1. 이름 `lov3-places-monthly`, 범위: 프로젝트 `lov3`, 서비스: 전체 (또는 `Places API (New)`)
2. 금액: **지정 금액** → 월 **$5** (결제 통화가 원화면 **₩7,000** 정도)
3. 알림 기준: 실제 비용 **50% / 90% / 100%** → 결제 관리자에게 이메일 → **완료**
- 예산 알림은 **결제를 막지 않는다** (알림만). 집계도 몇 시간~하루 늦다.
- 무료 사용량(⑧) 안이면 비용 0 → 알림이 오면 무료 사용량을 넘었다는 뜻이니 원인(관리자 사용량, 키 유출)을 확인.

---

## ⑦ 로컬 확인

키를 셸 기록에 남기지 않게 입력받기 (zsh):
```
read -s "GOOGLE_PLACES_API_KEY?로컬 Google 키: "; echo; export GOOGLE_PLACES_API_KEY
```
**무료로 확인** (필드 마스크를 `places.id`만 → "Text Search Essentials (IDs Only)", 무료 무제한):
```
curl -s -X POST https://places.googleapis.com/v1/places:searchText -H "Content-Type: application/json" -H "X-Goog-Api-Key: $GOOGLE_PLACES_API_KEY" -H "X-Goog-FieldMask: places.id" -d '{"textQuery":"성수동 어니언","languageCode":"ko","regionCode":"KR","pageSize":1}'; echo
```
→ `{"places":[{"id":"ChIJ..."}]}` 이면 키·API 설정 정상
→ `PERMISSION_DENIED` / `API_KEY_INVALID` 등은 ⑩

로컬 백엔드: 같은 터미널에서 실행하거나, IntelliJ 실행 구성 → Environment variables에 `GOOGLE_PLACES_API_KEY` 추가.
(키가 없으면 앱은 정상으로 뜨고 장소 검색만 "사용할 수 없어요" — 7-2부터 관리자 API로 확인)

운영: GitHub Secret `GOOGLE_PLACES_API_KEY` → `deploy.yml`이 `.env`에 씀 → compose 환경변수 `GOOGLE_PLACES_API_KEY` (`DEPLOY_ENV.md` 20장). **Secret 먼저 → 머지.**
Secret이 없으면 빈 값으로 들어가고 앱은 정상 기동, 관리자 장소 추출·검색만 "Google 장소 검색이 설정되지 않아 지금은 사용할 수 없어요".

---

## ⑧ 가격 (공식 가격표 기준, 2026-12-07 확인)

developers.google.com/maps/billing-and-pricing/pricing → Places API, 첫 구간 1,000건당 가격 / 매달 무료 사용량 (SKU별)

| SKU | 무료(월) | 1,000건당 | UNIV3에서 |
|---|---|---|---|
| Text Search Essentials (IDs Only) | 무제한 | 무료 | ⑦ 확인용 |
| Nearby Search Pro | 5,000 | $32 | 지금은 쓰지 않음 (`id`·`displayName`·`photos`만이면 이 등급). Nearby Search에는 IDs Only 무료 등급 없음 |
| Nearby Search Enterprise | 1,000 | $35 | **U5 미팅 카페 추천 후보** (`rating`·`userRatingCount` 때문, 2026-12-10 변경). 앱 하루 30 × 31 = 930으로 무료 안 |
| **Text Search Pro** | **5,000** | **$32** | 관리자 장소 추출 검색 (이름·주소·좌표·유형) |
| Text Search Enterprise | 1,000 | $35 | 쓰지 않음 (평점·전화·영업시간) |
| **Place Details Essentials** | **10,000** | **$5** | 장소 탭 상세 (주소·좌표, 7-4) |
| Place Details Pro | 5,000 | $17 | 쓰지 않음 (이름 등. 이름은 관리자가 확인한 값을 저장) |
| Place Details Photos | 1,000 | $7 | 장소 대표 사진 (U1-a 관리자 미리보기, U5 사용자 화면). 사진 이름은 Details `photos`(IDs Only, 무료) 또는 Text Search `places.photos`(이미 Pro)로 받고 저장·캐시 금지 |
| **Maps Embed** | 무제한 | **무료** | 장소 상세 지도 (iframe, 7-4 보완). 공식 문서: "available at no charge", 하루·초당 한도 없음 |

- **요청한 필드 중 가장 높은 등급으로 청구**된다. 그래서 필드 마스크를 꼭 필요한 것만 (`GooglePlaceSearchClient.FIELD_MASK`, `GooglePlaceDetailsClient.FIELD_MASK`).

**UNIV3가 요청하는 필드와 등급** (공식 문서 Text Search / Place Details의 필드별 SKU, 2026-12-07 확인)

| 호출 | 필드 | 필드 등급 | 청구 SKU |
|---|---|---|---|
| Text Search (관리자 장소 추출·직접 검색) | `places.id` | IDs Only | **Text Search Pro** (가장 높은 등급) |
| | `places.displayName`, `places.formattedAddress`, `places.location`, `places.types`, `places.primaryType` | Pro | |
| Place Details (장소 탭 상세, 7-4) | `id` | IDs Only | **Place Details Essentials** |
| | `formattedAddress`, `location`, `types` | Essentials | |

- Details에서 **요청하지 않는 필드**: `displayName`·`googleMapsUri`·`primaryType`(Pro), `rating`·전화·영업시간(Enterprise), 사진(`photos`는 필드 자체는 IDs Only지만 사진을 받으려면 Photos SKU 별도, 8단계)
  - 이름은 관리자가 확정할 때 저장한 `place_name`을 씀 (Google 이름 저장 안 함)
  - **Google 지도 링크는 Details 없이** 공식 Maps URLs 형식으로 만듦 (요금 없음, `GoogleMapsLinks`):
    `https://www.google.com/maps/search/?api=1&query=<이름>&query_place_id=<place_id>`
    (`query`는 필수, `query_place_id`가 있으면 그 장소로 열리고 못 찾을 때만 `query`로 검색. developers.google.com/maps/documentation/urls/get-started)
- 앱 하루 한도 기준 최악의 경우: Text Search 150 × 30일 = 4,500건 → 무료 범위 안. Details 300 × 30일 = 9,000건 → 무료 범위 안.
- 글 하나 추출 = 장소 최대 8곳 × 검색어 2개 = Text Search 최대 16번 → 하루 150이면 글 약 10개.

---

## ⑨ 지켜야 할 규칙 (CLAUDE.md "외부 서비스 규칙")

- DB에는 `google_place_id`만 영구 저장. Google이 준 이름·주소·좌표·사진은 저장·캐시하지 않음 (같은 요청 안에서만 사용)
- Google 데이터를 보여주는 곳에는 Google 출처 표시. 사진을 쓰면 사진 작성자(authorAttributions)도 표시 (8단계)
- 지도에 표시하면 Google 지도 위에
- 로그·예외 메시지에 키를 남기지 않음

---

## ⑩ 문제 해결

| 증상 | 확인 |
|---|---|
| `403 PERMISSION_DENIED` "... has not been used in project ... or it is disabled" | ③ `Places API (New)` 사용 설정 (옛 Places API만 켠 경우) |
| `403` "API_KEY_SERVICE_BLOCKED" / "requests to this API ... are blocked" | ④ API 제한사항에 `Places API (New)`가 체크됐는지 |
| 운영에서만 `403` "IP address ... not authorized" | ④ 운영 키 IP 제한에 `<ElasticIP>`가 맞는지 (EC2를 다시 만들었거나 탄력적 IP를 바꾼 경우) |
| `400 API_KEY_INVALID` | 키 값 복사 오류(앞뒤 공백), Secret 값 확인 |
| `403` "billing ... not enabled" | ② 결제 계정 연결 |
| `429 RESOURCE_EXHAUSTED` | ⑤ 콘솔 한도(하루·분당). 분당이면 잠시 뒤 다시, 하루면 다음 날(태평양 시간 자정). 8단계 사진은 `GetPhotoMediaRequest per day`를 올렸는지 |
| 상세 지도 칸에 `RefererNotAllowedMapError` | ④-2 웹사이트 제한에 지금 주소(로컬은 `http://localhost:3000/*`)가 있는지 |
| 상세 지도 칸에 "API project is not authorized to use this API" | ④-2 `Maps Embed API` 사용 설정·API 제한 |
| 상세에 지도 칸 자체가 없음 | 빌드 때 `VITE_GOOGLE_MAPS_EMBED_KEY`가 비었음 (운영: Secret `GOOGLE_MAPS_EMBED_KEY`, 로컬: `frontend/.env.local` 후 dev 서버 재시작) |
| 앱에서 "Google Places API 키가 설정되지 않았어요" | 환경변수 `GOOGLE_PLACES_API_KEY`가 백엔드 프로세스에 전달됐는지 (로컬: 같은 터미널/IntelliJ 실행 구성, 운영: `.env`·compose) |

## ⑪ U5 미팅 카페 (2026-12-10, U5-3 구현)

### ⑪-1 먼저 알아 둘 것: 할당량은 키가 아니라 **프로젝트** 단위
- 콘솔의 할당량(`... per day`, `... per minute`)은 **프로젝트 `lov3` 전체**에 걸린다. 로컬 키(`lov3-places-dev`)와 운영 키(`lov3-places-prod`)가 같은 프로젝트에 있으므로(①) **한 번 열면 두 키 모두에 적용**된다. 키마다 따로 열 수 있는 할당량은 없음
- 그래서 "dev 먼저 열기" = 지금 프로젝트 할당량을 연다 → 로컬 확인 → 운영 배포 때는 키 쪽 확인만 하면 됨. 로컬 확인 중 쓴 횟수도 같은 하루 한도에서 빠짐(로컬 확인은 몇 번이라 문제없음)
- 키마다 하는 것은 **API 제한사항** 확인뿐: 두 키 모두 `Places API (New)`만 체크돼 있으면 Nearby Search·Place Photos도 그 안에 들어 있어서 **바꿀 것 없음**

### ⑪-2 할당량 열기 (로컬 확인 전에, 1번만)
콘솔 → 위쪽 프로젝트가 `lov3`인지 확인 → **Google Maps Platform** → **할당량** → API 선택: `Places API (New)` → 항목 체크 → **수정** → 값 → **요청 제출**

| 순서 | 항목 (콘솔 이름) | 지금 | 바꿀 값 | 쓰는 곳 · 앱 한도 |
|---|---|---|---|---|
| 1 | `SearchNearbyRequest per day` | 0 (또는 1) | **40** | 추천 카페 후보 20곳 → 3곳 (모임 승인 때, 학교·주마다 1회). 앱 하루 `google.places.limit.nearby` **30** (Enterprise 무료 월 1,000건 보장) |
| 2 | `SearchNearbyRequest per minute` | 기본값 | **10** | 승인을 몰아서 눌러도 충분 |
| 3 | `GetPhotoMediaRequest per day` | 0 (또는 1) | **40** | 카페 대표 사진 (1장 = 1회). 앱 하루 `google.places.limit.photo` **30**, 회원당 **10** |
| 4 | `GetPhotoMediaRequest per minute` | 기본값 | **30** | 매칭 화면 하나에 사진 최대 4장 |
| 5 | `SearchTextRequest per day` | 200 | 그대로 **200** | 대표 카페 검색(회원당 하루 10) + 관리자 학교 위치 검색 + 관리자 장소 추출, 앱 전체 `GOOGLE_TEXT_SEARCH` **150** |
| 6 | `GetPlaceRequest per day` | 400 | 그대로 **400** | 카페 카드(이름·주소)·학교 위치·사진 이름. 앱 전체 `GOOGLE_DETAILS` **300**, 회원당 50 (사진 이름 요청은 무료 등급이지만 앱은 셈하지 않음 — 사진 한도로 묶임) |

- 값을 올리는 요청은 보통 바로, 늦으면 몇 분 안에 반영. 반영 전에는 앱이 "추천 없음"·"사진 없음(기본 그림)"으로 대체 표시함 (사이트는 멈추지 않음)
- 확인: 할당량 화면에서 1·3번 값이 바뀌었는지

### ⑪-3 키 확인 (dev 먼저, prod는 배포 전에)
1. **사용자 인증 정보** → `lov3-places-dev` → **API 제한사항**이 `Places API (New)` 하나인지 확인 (다른 API는 체크 안 함). 바꿀 것 없음
2. 로컬 확인: ⑦처럼 `GOOGLE_PLACES_API_KEY`를 넣고 로컬 백엔드 실행 → 아래 ⑪-4
3. 배포 전: `lov3-places-prod`도 같은 화면에서 `Places API (New)`만 + **IP 주소 제한 = Elastic IP** 그대로인지 확인. GitHub Secret은 이미 있음(7단계) → 바꿀 것 없음

### ⑪-4 로컬에서 Google 연결 확인 (무료·유료 구분)
- 관리자 → 학교 관리 → 학교의 **학교 위치 → 정하기 → Google에서 찾기** (Text Search Pro 1회) → 후보에서 **이곳으로** (place_id만 저장)
- 모임 관리 탭 → 그 학교 모임 **승인** 또는 **추천 카페 → 다시 찾기** (Details Essentials 1회 + Nearby Search Enterprise 1회) → "추천 카페 3곳" 지도 링크
- 매칭 결과 화면 카페 카드: 카드마다 Details Pro 1회 + 사진 이름(Details IDs Only, 무료) + 사진 1회
- 모두 한 달 무료 범위 안 (⑧). 한도를 넘거나 실패하면: 추천 없음 → 대표는 검색만, 카드 → 이름 없이 지도 링크, 사진 → 카페 기본 그림

### ⑪-5 무엇을 부르고 무엇을 저장하나
- 카페 추천: Nearby Search (New), `includedTypes: ["cafe"]`, 학교 반경 1km(`meeting.cafe.radius-m`), `rankPreference: POPULARITY`, 후보 **20곳**(`meeting.cafe.candidates`) → `CafePicker`로 **3곳**(`meeting.cafe.count`)
  - FieldMask `places.id,places.rating,places.userRatingCount,places.photos`
  - **요금 등급이 바뀜 (2026-12-10)**: 전에는 `places.id,places.displayName` → **Pro**(월 5,000건 무료, 이후 1,000건당 $32). 지금은 `rating`·`userRatingCount`가 **Enterprise** 필드라 요청 전체가 **Enterprise**(월 **1,000건** 무료, 이후 1,000건당 **$35**). `photos`는 Pro 필드라 등급을 더 올리지 않음. `displayName`은 빼서 받지 않음(카드는 볼 때 Details로)
  - 20곳을 받아도 **요청 1건**으로 셈 (가격표의 과금 단위가 "성공한 요청")
  - **무료 범위 계산**: 과팅은 학교마다 주 1회(같은 주 2:2·3:3·4:4가 같은 3곳을 씀), 학팅은 모임마다 1회, 관리자 "다시 찾기"는 누를 때마다 1회. 학교 20곳 → 주 20회 ≈ **월 86회** + 학팅·다시 찾기 → 1,000건의 10%쯤. 학교 100곳이어도 월 약 430회. **최악의 경우**(버그·연타로 매일 앱 한도까지)도 앱 하루 한도 **30** × 31일 = **930** < 1,000 → 무료. 그래서 앱 한도를 80 → 30으로 낮춤. 콘솔 하루 **40**은 앱 버그 대비 보조(40 × 31 = 1,240 → 최악 240건 × $0.035 ≈ $8.4)
  - 고르기: 사진 없는 곳 제외 → 평점 4.0·리뷰 30 이상을 `평점 × ln(리뷰 + 1)` 순 → 모자라면 리뷰 10 → 평점 3.5로 낮춤 → 그래도 없으면 사진 있는 곳 인기순 (SPEC 9-7, 설정값 `meeting.cafe.min-rating`·`min-reviews`·`fallback-min-reviews`·`fallback-min-rating`)
  - **평점·리뷰 수·사진 여부는 고를 때만 메모리에서 쓰고 버림** (DB·로그 저장 없음). 화면 카드에도 평점은 보여 주지 않음
- 호출 수: 과팅은 학교마다 주 1회(같은 주 세 형태가 같은 3곳을 씀), 학팅은 모임마다 1회(기준 학교 = 번호가 가장 작은 학교). 학교 20곳이면 월 약 86회 → 무료 5,000건 안
- 추천 밖 카페 검색: Text Search, `includedType: cafe` + `strictTypeFiltering`, 학교 근처 2km 위치 편향(`meeting.cafe.search-radius-m`), 회원당 하루 10회, 전체는 `GOOGLE_TEXT_SEARCH` 150
- 카페 이름·주소는 볼 때 Place Details(`id,displayName,formattedAddress,googleMapsUri` → Pro). `GOOGLE_DETAILS` 하루 300·회원당 50을 같이 셈
- 사진: Details `photos`(IDs Only, 무료)로 사진 이름 → `…/media?maxWidthPx=640&skipHttpRedirect=true`로 `photoUri`만 받아 화면에 넘김. 키는 브라우저로 안 나감. **사진 이름·주소 모두 저장 안 함**, 화면에 "Google Maps" + 사진 작성자(`authorAttributions`) 표시
- 저장하는 것: `school.google_place_id`, `meeting_cafe.google_place_id`(추천 3곳), `meeting_match.cafe_place_id`(고른 카페) — place_id만
