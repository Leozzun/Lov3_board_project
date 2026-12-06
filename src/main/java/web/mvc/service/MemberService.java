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

    MemberResDto getMyInfo(Long memberNo);

    MemberResDto updateMyInfo(Long memberNo, MemberReqDto dto);

    // 기존 회원 생년월일 입력 (한 번만). 만 19세 미만이면 이용 정지
    MemberResDto enterBirthDate(Long memberNo, LocalDate birthDate);

    void deleteMyAccount(Long memberNo);

    List<MemberResDto> getAllMembers();

    void deleteMemberByAdmin(Long memberNo);

    // 관리자 회원 수정 (상태·이유, 생년월일, 성별)
    MemberResDto updateMemberByAdmin(Long adminNo, Long memberNo, MemberAdminUpdateReqDto dto);
}
