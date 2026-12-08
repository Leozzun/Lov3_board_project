# 학교 메일 도메인 출처 (UNIV3 U2)

수도권(서울·경기·인천) 학교 초기 데이터(V27)의 근거. **학생 메일 도메인은 학교 공식 페이지(정보화본부·메일 안내 등)에서 확인한 것만 넣었다.** 확인 못 한 학교는 이름·지역만 넣고 사용 안 함(active=0, 도메인 없음) — 관리자 "학교 관리" 탭에서 도메인을 넣고 "다시 사용"을 누르면 된다. 회원의 "추가 요청"도 이 탭에 모인다.

- 조사일: 2026-12-09. 각 학교 페이지 내용은 바뀔 수 있음
- 기준: 본교가 수도권인 4년제·교육대학·전문대 + 한국예술종합학교. 사이버대·방송통신대·폴리텍·사관학교·대학원대학교, 본교가 수도권 밖인 학교의 수도권 캠퍼스(예: 호서대 서울, 경동대 메트로폴, 한국교통대 의왕)는 제외
- 캠퍼스: 한 학교로 묶고 지역은 본교 기준 (예: 한양대 ERICA → 한양대학교, 연세대 국제캠 → 연세대학교). 도메인이 같아서 나눌 수 없음
- 교직원·졸업생 전용 도메인은 넣지 않음 (예: 이화 ewha.ac.kr, 숭실 ssu.ac.kr, 인하 inha.ac.kr). 학생·졸업생이 같은 도메인을 쓰는 학교(이화 ewhain.net, 아주, 단국 등)는 그대로 — 졸업생도 인증될 수 있음 (SPEC 2장 한계: 메일 인증은 재학 확인이 아님)
- Office 365 등 학교가 학생에게 주는 두 번째 도메인도 학생용이면 넣음 (홍익 mail.hongik.ac.kr, 성신 student.sungshin.ac.kr 등)

## 확인됨 (active=1)

| 학교 | 학생 메일 도메인 | 근거 | 출처 |
|---|---|---|---|
| 가톨릭대학교 | `catholic.ac.kr` | 재학생(휴학 포함)·교직원 학번/사번@catholic.ac.kr, 학생은 Gmail | [링크](https://www.catholic.ac.kr/ko/campuslife/itservice.do) |
| 건국대학교 | `konkuk.ac.kr` | SID@konkuk.ac.kr (학생·교직원·동문 공용) | [링크](https://www.konkuk.ac.kr/kuinc/15904/subview.do) |
| 광운대학교 | `kw.ac.kr` | 학생·교직원 웹메일 @kw.ac.kr (Office365 office.kw.ac.kr 미포함) | [링크](https://www.kw.ac.kr/ko/life/facility07.jsp) |
| 국민대학교 | `kookmin.ac.kr` | 학생 웹메일(Google) @kookmin.ac.kr (M365 @kookmin.kr는 별도, 미포함) | [링크](https://kist.kookmin.ac.kr/kist_new/onkm/student.do) |
| 동국대학교 | `dgu.ac.kr`, `dongguk.edu` | 학부·대학원생 구글 @dgu.ac.kr(재학 중만), 웹메일 @dongguk.edu(재학생·교직원) | [링크](https://mailinfo.dongguk.edu/) |
| 명지대학교 | `mju.ac.kr` | 학번 발급 후 Google Workspace 계정 (HongGilDong@mju.ac.kr), 모든 구성원 | [링크](https://info.mju.ac.kr/info/9598/subview.do) |
| 삼육대학교 | `syuin.ac.kr` | 재학생 웹메일 [아이디]@syuin.ac.kr (syu.ac.kr는 교직원·부서) | [링크](https://www.syu.ac.kr/wp-content/uploads/2025/02/2025년_신편입생_정보서비스이용안내.pdf) |
| 상명대학교 | `sangmyung.kr`, `sangmyung.ac.kr` | 학생 학번@sangmyung.kr 자동 생성(Office365), 학번@sangmyung.ac.kr 별칭 (교직원 Gmail은 별도) | [링크](https://www.smu.ac.kr/kor/life/cloudmail.do) |
| 서강대학교 | `sogang.ac.kr` | SAINT에서 신청하는 웹메일 @sogang.ac.kr (재학·휴학·졸업생) | [링크](https://scc.sogang.ac.kr/it/smart02_02.html) |
| 서경대학교 | `skuniv.ac.kr` | 서경포탈에서 신청하는 학생 웹메일(Google Workspace) @skuniv.ac.kr | [링크](https://www.skuniv.ac.kr/faq/10092) |
| 서울과학기술대학교 | `seoultech.ac.kr` | 교직원·재학생 아이디@seoultech.ac.kr (졸업생 신규 불가) | [링크](https://itc.seoultech.ac.kr/service/mail/) |
| 서울시립대학교 | `uos.ac.kr` | 포털 계정@uos.ac.kr (학생 포털 마이페이지에서 신청) | [링크](https://cis.uos.ac.kr/ithelpdesk/html/itservice/webmail.do) |
| 성공회대학교 | `office.skhu.ac.kr` | 학생용 이메일 ID@office.skhu.ac.kr (재학 기간만) | [링크](https://www.skhu.ac.kr/skhu/1024/subview.do) |
| 성균관대학교 | `g.skku.edu` | 킹고포털 학생 Google Workspace (id@g.skku.edu). @skku.edu는 학생 전용 여부 미확인 | [링크](https://www.skku.edu/eng/CampusLife/ITServices/KingoPortal1_4.do) |
| 성신여자대학교 | `sungshin.ac.kr`, `student.sungshin.ac.kr` | 재·휴학생 성신G메일 @sungshin.ac.kr, 학생용 M365 ID@student.sungshin.ac.kr | [링크](https://www.sungshin.ac.kr/main_kor/14937/subview.do) |
| 세종대학교 | `sju.ac.kr` | 재학생 신청ID@sju.ac.kr (Office 365) | [링크](https://www.sejong.ac.kr/kor/unilife/email-service.do) |
| 숙명여자대학교 | `sookmyung.ac.kr`, `sm.ac.kr` | 재학·재직 학교 계정 @sookmyung.ac.kr, 추가 주소 @sm.ac.kr | [링크](https://www.sookmyung.ac.kr/kr/university-life/smart-campus03.do) |
| 숭실대학교 | `soongsil.ac.kr` | 학생 id@soongsil.ac.kr (교직원은 ssu.ac.kr) | [링크](https://ssu.ac.kr/대학생활/교내생활지원/it지원-서비스/이메일안내/) |
| 연세대학교 | `yonsei.ac.kr` | 재학·재직 구성원, 학번 발급 다음 날부터 신청 | [링크](https://yis.yonsei.ac.kr/ics/service/yonseiMail.do) |
| 이화여자대학교 | `ewhain.net` | 재학생 Email_ID@ewhain.net (동문도 같은 도메인, 교직원은 ewha.ac.kr) | [링크](https://ewha.ac.kr/ewhaen/life/mail01.do) |
| 한국외국어대학교 | `hufs.ac.kr` | 학부·대학원생 메일아이디@hufs.ac.kr (Office365 o365.hufs.ac.kr 미포함) | [링크](https://ois.hufs.ac.kr/ois/12359/subview.do) |
| 한성대학교 | `hansung.ac.kr` | 재학생·교직원 학번@hansung.ac.kr (졸업생 Gmail 유지) | [링크](https://www.hansung.ac.kr/hansung/6299/subview.do) |
| 홍익대학교 | `g.hongik.ac.kr`, `mail.hongik.ac.kr` | 재학생 G-Suite 이메일ID@g.hongik.ac.kr, 학생용 Office365 ID@mail.hongik.ac.kr | [링크](https://it.hongik.ac.kr/dept/it/0204.html) |
| 한국체육대학교 | `m365.knsu.ac.kr` | 재학생(학부·대학원)·교직원 Office365 [포털 id]@m365.knsu.ac.kr | [링크](https://www.knsu.ac.kr/knsu/unilife/ms-office-365.do) |
| 서울교육대학교 | `st.snue.ac.kr` | 학생 전용 Gmail 학번@st.snue.ac.kr | [링크](https://www.snue.ac.kr/snue/na/ntt/selectNttInfo.do?mi=1309&bbsId=1082&nttSn=49815) |
| 한국예술종합학교 | `karts.ac.kr` | 신입생 싱글아이디 신청 시 웹메일 싱글아이디@karts.ac.kr (구 knua.ac.kr 종료 예정, 미포함) | [링크](https://karts.ac.kr/nri/bbs/NuriBbsDetail.do?bbsId=BBSNURI_001&menuType=&nttNo=9877374&pageIndex=1&searchType=%ED%95%99%EC%82%AC) |
| 동양미래대학교 | `dongyang.ac.kr` | 재학생·교직원 Google Workspace 포털id@dongyang.ac.kr (학교 Google Sites 안내) | [링크](https://www.sites.google.com/dongyang.ac.kr/guidepage) |
| 가천대학교 | `gachon.ac.kr` | [포털 ID]@gachon.ac.kr (일부 안내의 gc.gachon.ac.kr는 미확인이라 미포함) | [링크](https://www.gachon.ac.kr/bbs/kp/510/78611/artclView.do) |
| 단국대학교 | `dankook.ac.kr` | 학생·교직원·졸업생 Google Workspace @dankook.ac.kr | [링크](https://cms.dankook.ac.kr/web/gmail) |
| 아주대학교 | `ajou.ac.kr` | 포털ID@ajou.ac.kr (아주Mail, 졸업 후에도 유지) | [링크](https://www.ajou.ac.kr/pc119/service/ajou-gmail.do) |
| 용인대학교 | `yiu.ac.kr` | 학생 Office365 학번@yiu.ac.kr (재학 중만) | [링크](https://www.yongin.ac.kr/cmn/sym/mnu/mpm/105060500/htmlMenuView.do) |
| 한국공학대학교 | `tukorea.ac.kr` | 재학생·교직원 학교 계정 ID@tukorea.ac.kr (Office 365) | [링크](https://www.tukorea.ac.kr/tukorea/3274/subview.do) |
| 한신대학교 | `hs.ac.kr` | 홈페이지 가입 시 자동 생성 지메일 ID@hs.ac.kr | [링크](https://www.hs.ac.kr/bbs/kor/274/41704/download.do) |
| 인천대학교 | `inu.ac.kr` | 학생 Google Workspace ID@inu.ac.kr | [링크](https://itcenter.inu.ac.kr/itcenter/6954/subview.do) |
| 인하대학교 | `inha.edu` | 학부·대학원생 id@inha.edu (교직원은 inha.ac.kr) | [링크](https://cic.inha.ac.kr/cic/11102/subview.do) |
| 인하공업전문대학 | `itc.ac.kr` | 신입생·재학생 G Mail 학번@itc.ac.kr | [링크](https://www.inhatc.ac.kr/kr/460/subview.do?enc=Zm5jdDF8QEB8JTJGY29tYkJicyUyRmtyJTJGMiUyRjMzJTJGNzg3OTUlMkZ2aWV3LmRvJTNG) |

기존(V24): 신구대학교 `g.shingu.ac.kr`(사용자 확인), 서울대학교 `snu.ac.kr`, 고려대학교 `korea.ac.kr`.

## 미확인 (active=0, 도메인 없음)

| 학교 | 지역 | 구분 | 메모 |
|---|---|---|---|
| 감리교신학대학교 | 서울 서대문구 | 4년제 | 이번 조사에서 공식 안내를 찾지 못함 |
| 경희대학교 | 서울 동대문구 | 4년제 | 공식 안내에서 학생 메일 도메인 문구를 찾지 못함 |
| 강서대학교 | 서울 강서구 | 4년제 | 이번 조사에서 공식 안내를 찾지 못함 |
| 덕성여자대학교 | 서울 도봉구 | 4년제 | 웹메일 안내(mail.duksung.ac.kr)는 있으나 주소 형식 문구 없음 |
| 동덕여자대학교 | 서울 성북구 | 4년제 | 웹메일 안내(mail.dongduk.ac.kr)는 있으나 주소 형식 문구 없음 |
| 서울한영대학교 | 서울 구로구 | 4년제 | 이번 조사에서 공식 안내를 찾지 못함 |
| 서울여자대학교 | 서울 노원구 | 4년제 | 웹메일 신청(mail.swu.ac.kr)은 있으나 주소 형식 문구 없음 |
| 서울기독대학교 | 서울 은평구 | 4년제 | 이번 조사에서 공식 안내를 찾지 못함 |
| 장로회신학대학교 | 서울 광진구 | 4년제 | 이번 조사에서 공식 안내를 찾지 못함 |
| 중앙대학교 | 서울 동작구 | 4년제 | 공식 안내에서 학생 메일 도메인 문구를 찾지 못함 |
| 총신대학교 | 서울 동작구 | 4년제 | 이번 조사에서 공식 안내를 찾지 못함 |
| 추계예술대학교 | 서울 서대문구 | 4년제 | 이번 조사에서 공식 안내를 찾지 못함 |
| 한국성서대학교 | 서울 노원구 | 4년제 | 이번 조사에서 공식 안내를 찾지 못함 |
| 한양대학교 | 서울 성동구 | 4년제 | 공식 안내에서 학생 메일 도메인 문구를 찾지 못함 |
| 명지전문대학 | 서울 서대문구 | 전문대 | 명지대학교와 통합 여부 확인 필요 |
| 배화여자대학교 | 서울 종로구 | 전문대 | 이번 조사에서 공식 안내를 찾지 못함 |
| 삼육보건대학교 | 서울 동대문구 | 전문대 | 이번 조사에서 공식 안내를 찾지 못함 |
| 서울여자간호대학교 | 서울 서대문구 | 전문대 | 이번 조사에서 공식 안내를 찾지 못함 |
| 서일대학교 | 서울 중랑구 | 전문대 | 이번 조사에서 공식 안내를 찾지 못함 |
| 숭의여자대학교 | 서울 중구 | 전문대 | 이번 조사에서 공식 안내를 찾지 못함 |
| 인덕대학교 | 서울 노원구 | 전문대 | Workspace·웹메일 사이트는 있으나 주소 형식 문구 없음 |
| 한양여자대학교 | 서울 성동구 | 전문대 | 이번 조사에서 공식 안내를 찾지 못함 |
| 강남대학교 | 경기도 용인시 | 4년제 | 메일스튜디오 안내는 있으나 주소 형식 문구 없음 |
| 경기대학교 | 경기도 수원시 | 4년제 | "메일(구글) 이용 안내" 페이지 본문 확인 못 함 |
| 서울신학대학교 | 경기도 부천시 | 4년제 | 이번 조사에서 공식 안내를 찾지 못함 |
| 서울장신대학교 | 경기도 광주시 | 4년제 | 이번 조사에서 공식 안내를 찾지 못함 |
| 성결대학교 | 경기도 안양시 | 4년제 | 이번 조사에서 공식 안내를 찾지 못함 |
| 안양대학교 | 경기도 안양시 | 4년제 | 이번 조사에서 공식 안내를 찾지 못함 |
| 을지대학교 | 경기도 성남시 | 4년제 | 이번 조사에서 공식 안내를 찾지 못함 |
| 중앙승가대학교 | 경기도 김포시 | 4년제 | 이번 조사에서 공식 안내를 찾지 못함 |
| 차의과학대학교 | 경기도 포천시 | 4년제 | 이번 조사에서 공식 안내를 찾지 못함 |
| 칼빈대학교 | 경기도 용인시 | 4년제 | 이번 조사에서 공식 안내를 찾지 못함 |
| 평택대학교 | 경기도 평택시 | 4년제 | 이번 조사에서 공식 안내를 찾지 못함 |
| 한경국립대학교 | 경기도 안성시 | 4년제 | 이번 조사에서 공식 안내를 찾지 못함 |
| 한국항공대학교 | 경기도 고양시 | 4년제 | 학생 Office 365 안내는 있으나 주소 형식 문구 없음 |
| 한세대학교 | 경기도 군포시 | 4년제 | 이번 조사에서 공식 안내를 찾지 못함 |
| 협성대학교 | 경기도 화성시 | 4년제 | 이번 조사에서 공식 안내를 찾지 못함 |
| 화성의과학대학교 | 경기도 화성시 | 4년제 | 이번 조사에서 공식 안내를 찾지 못함 |
| 수원대학교 | 경기도 화성시 | 4년제 | 웹메일(mail.suwon.ac.kr) 안내는 있으나 주소 형식 문구가 불분명 |
| 신한대학교 | 경기도 의정부시 | 4년제 | 이번 조사에서 공식 안내를 찾지 못함 |
| 대진대학교 | 경기도 포천시 | 4년제 | 이번 조사에서 공식 안내를 찾지 못함 |
| 루터대학교 | 경기도 용인시 | 4년제 | 이번 조사에서 공식 안내를 찾지 못함 |
| 수원가톨릭대학교 | 경기도 화성시 | 4년제 | 이번 조사에서 공식 안내를 찾지 못함 |
| 아신대학교 | 경기도 양평군 | 4년제 | 이번 조사에서 공식 안내를 찾지 못함 |
| 경기과학기술대학교 | 경기도 시흥시 | 전문대 | 이번 조사에서 공식 안내를 찾지 못함 |
| 경민대학교 | 경기도 의정부시 | 전문대 | 이번 조사에서 공식 안내를 찾지 못함 |
| 경복대학교 | 경기도 남양주시 | 전문대 | 이번 조사에서 공식 안내를 찾지 못함 |
| 계원예술대학교 | 경기도 의왕시 | 전문대 | 이번 조사에서 공식 안내를 찾지 못함 |
| 국제대학교 | 경기도 평택시 | 전문대 | 이번 조사에서 공식 안내를 찾지 못함 |
| 김포대학교 | 경기도 김포시 | 전문대 | 이번 조사에서 공식 안내를 찾지 못함 |
| 농협대학교 | 경기도 고양시 | 전문대 | 이번 조사에서 공식 안내를 찾지 못함 |
| 대림대학교 | 경기도 안양시 | 전문대 | 이번 조사에서 공식 안내를 찾지 못함 |
| 동남보건대학교 | 경기도 수원시 | 전문대 | 이번 조사에서 공식 안내를 찾지 못함 |
| 동서울대학교 | 경기도 성남시 | 전문대 | 이번 조사에서 공식 안내를 찾지 못함 |
| 동아방송예술대학교 | 경기도 안성시 | 전문대 | 이번 조사에서 공식 안내를 찾지 못함 |
| 동원대학교 | 경기도 광주시 | 전문대 | 이번 조사에서 공식 안내를 찾지 못함 |
| 두원공과대학교 | 경기도 안성시 | 전문대 | 이번 조사에서 공식 안내를 찾지 못함 |
| 부천대학교 | 경기도 부천시 | 전문대 | 이번 조사에서 공식 안내를 찾지 못함 |
| 서울예술대학교 | 경기도 안산시 | 전문대 | 이번 조사에서 공식 안내를 찾지 못함 |
| 서정대학교 | 경기도 양주시 | 전문대 | 이번 조사에서 공식 안내를 찾지 못함 |
| 수원과학대학교 | 경기도 화성시 | 전문대 | 이번 조사에서 공식 안내를 찾지 못함 |
| 수원여자대학교 | 경기도 수원시 | 전문대 | 이번 조사에서 공식 안내를 찾지 못함 |
| 신안산대학교 | 경기도 안산시 | 전문대 | 이번 조사에서 공식 안내를 찾지 못함 |
| 안산대학교 | 경기도 안산시 | 전문대 | 이번 조사에서 공식 안내를 찾지 못함 |
| 연성대학교 | 경기도 안양시 | 전문대 | 이번 조사에서 공식 안내를 찾지 못함 |
| 여주대학교 | 경기도 여주시 | 전문대 | 이번 조사에서 공식 안내를 찾지 못함 |
| 오산대학교 | 경기도 오산시 | 전문대 | 이번 조사에서 공식 안내를 찾지 못함 |
| 용인예술과학대학교 | 경기도 용인시 | 전문대 | 이번 조사에서 공식 안내를 찾지 못함 |
| 웅지세무대학교 | 경기도 파주시 | 전문대 | 이번 조사에서 공식 안내를 찾지 못함 |
| 유한대학교 | 경기도 부천시 | 전문대 | 이번 조사에서 공식 안내를 찾지 못함 |
| 장안대학교 | 경기도 화성시 | 전문대 | 이번 조사에서 공식 안내를 찾지 못함 |
| 청강문화산업대학교 | 경기도 이천시 | 전문대 | 이번 조사에서 공식 안내를 찾지 못함 |
| 한국관광대학교 | 경기도 이천시 | 전문대 | 이번 조사에서 공식 안내를 찾지 못함 |
| 경인교육대학교 | 인천 계양구 | 교육대학 | 수업용 Gmail 안내는 있으나 주소 형식 문구 없음(Office365 office.ginue.ac.kr은 대상 불명확) |
| 인천가톨릭대학교 | 인천 연수구 | 4년제 | 이번 조사에서 공식 안내를 찾지 못함 |
| 경인여자대학교 | 인천 계양구 | 전문대 | 이번 조사에서 공식 안내를 찾지 못함 |
| 재능대학교 | 인천 제물포구 | 전문대 | 이번 조사에서 공식 안내를 찾지 못함 |

## 학교를 켜는 방법
1. 학교 공식 페이지에서 **학생** 메일 도메인 확인 (교직원 전용이 아닌지)
2. 관리자 → 학교 관리 → 그 학교에 도메인 추가 → "다시 사용"
3. 이 문서 표를 옮기고 출처 링크 추가
