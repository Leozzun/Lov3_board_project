package web.mvc.service;

import web.mvc.dto.home.HomeProfileResDto;
import web.mvc.dto.member.MemberAdminUpdateReqDto;
import web.mvc.dto.member.MemberReqDto;
import web.mvc.dto.member.MemberResDto;
import web.mvc.dto.member.MemberSignUpReqDto;

import java.util.List;

public interface MemberService {

    MemberResDto signUp(MemberSignUpReqDto dto);

    boolean checkDuplicateId(String id);

    // 가입 인증 코드 발송: 이미 가입된 이메일(409)·사용 중인 학교 메일이 아님(422)·다른 계정이 인증한 학교 메일(409)이면 보내지 않음
    void sendSignupCode(String email, String requestIp);

    MemberResDto getMyInfo(Long memberNo);

    // 홈 프로필 줄 (U6): 닉네임·학과·학교·학교 인증·대표 사진 URL만 (본인용)
    HomeProfileResDto getHomeProfile(Long memberNo);

    MemberResDto updateMyInfo(Long memberNo, MemberReqDto dto);

    // 온보딩: 닉네임 (한 번만, 가입 직후)
    MemberResDto enterName(Long memberNo, String name);

    // 온보딩: 성별 (한 번만, MALE/FEMALE)
    MemberResDto enterGender(Long memberNo, String gender);

    // 미팅 첫 신청 때 생년월일 (한 번만, U5-2). 만 14세 미만이면 정지까지 저장하고 결과의 status가 SUSPENDED
    MemberResDto enterBirthDate(Long memberNo, java.time.LocalDate birthDate);

    // 내 사진 저장 (최대 6장, 순서 = 표시 순서)
    MemberResDto updateMyPhotos(Long memberNo, List<String> keys);

    // 내 취향 태그 저장 (최대 5개, 보낸 목록으로 교체. 숨긴 태그는 그대로 둠)
    MemberResDto updateMyTags(Long memberNo, List<Long> tagIds);

    // 본인 탈퇴 (비밀번호 재확인) → 익명화
    void withdrawMyAccount(Long memberNo, String pwd);

    List<MemberResDto> getAllMembers();

    // 관리자 강제 탈퇴 → 익명화 (정지 상태였으면 이메일 해시를 가입 차단 목록에 보관)
    void withdrawMemberByAdmin(Long adminNo, Long memberNo);

    // 관리자 회원 수정 (상태·이유, 생년월일, 성별)
    MemberResDto updateMemberByAdmin(Long adminNo, Long memberNo, MemberAdminUpdateReqDto dto);
}
