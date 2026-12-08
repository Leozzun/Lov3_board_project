package web.mvc.service;

import web.mvc.domain.Member;
import web.mvc.dto.school.MySchoolResDto;

public interface SchoolVerificationService {

    MySchoolResDto getMySchool(Long memberNo);

    // 학교 메일로 코드 발송 → 학교 이름 반환 (지원 안 하는 학교·차단·중복·30일 제한은 여기서 거절)
    String sendCode(Long memberNo, String schoolEmail, String requestIp);

    MySchoolResDto verify(Long memberNo, String schoolEmail, String code);

    // 우리 학교 추가 요청 (지원 안 하는 학교 메일 도메인만 기록) → 안내 메시지
    String requestSchool(Long memberNo, String schoolEmail);

    // 가입 이메일이 학교 메일이면 코드 없이 인증 (가입 때 이미 코드로 인증한 메일)
    MySchoolResDto verifyWithSignupEmail(Long memberNo);

    // 가입 완료 때: 가입 코드로 인증한 메일이 사용 중인 학교 메일이면 바로 학교 인증 (학교 인증과 같은 규칙, 안 되면 조용히 건너뜀)
    boolean verifyOnSignup(Member member);

    // 가입 화면 안내용: 메일 도메인 → 사용 중인 학교 이름 (없으면 null). 목록은 내보내지 않음
    String lookupSchoolName(String domain);

    // 학교 인증이 필요한 기능에서 호출 (관리자는 예외). 인증 전이면 403
    void requireSchoolVerified(Member member);
}
