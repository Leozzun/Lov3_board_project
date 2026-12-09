package web.mvc.service;

import web.mvc.dto.member.MemberAdminUpdateReqDto;
import web.mvc.dto.member.MemberReqDto;
import web.mvc.dto.member.MemberResDto;
import web.mvc.dto.member.MemberSignUpReqDto;

import java.time.LocalDate;
import java.util.List;

public interface MemberService {

    MemberResDto signUp(MemberSignUpReqDto dto);

    boolean checkDuplicateId(String id);

    // 가입 인증 코드 발송: 이미 가입된 이메일(409)·사용 중인 학교 메일이 아님(422)·다른 계정이 인증한 학교 메일(409)이면 보내지 않음
    void sendSignupCode(String email, String requestIp);

    MemberResDto getMyInfo(Long memberNo);

    MemberResDto updateMyInfo(Long memberNo, MemberReqDto dto);

    // 기존 회원 생년월일 입력 (한 번만). 만 14세 미만이면 이용 정지
    MemberResDto enterBirthDate(Long memberNo, LocalDate birthDate);

    // 온보딩: 성별 (한 번만, MALE/FEMALE)
    MemberResDto enterGender(Long memberNo, String gender);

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
