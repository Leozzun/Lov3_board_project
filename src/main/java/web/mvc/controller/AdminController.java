package web.mvc.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import web.mvc.dto.member.MemberAdminUpdateReqDto;
import web.mvc.dto.member.MemberResDto;
import web.mvc.security.CustomMemberDetails;
import web.mvc.service.MemberService;

import java.util.List;

@RestController
@RequestMapping("/admin")
@RequiredArgsConstructor
public class AdminController {

    private final MemberService memberService;

    @GetMapping("/members")
    public ResponseEntity<List<MemberResDto>> getAllMembers() {

        return ResponseEntity.ok(memberService.getAllMembers());
    }

    // 회원 상태(정지·해제), 생년월일, 성별 수정 (보낸 항목만)
    @PatchMapping("/members/{memberNo}")
    public ResponseEntity<MemberResDto> updateMember(@AuthenticationPrincipal CustomMemberDetails memberDetails,
                                                     @PathVariable Long memberNo,
                                                     @RequestBody MemberAdminUpdateReqDto dto) {

        return ResponseEntity.ok(memberService.updateMemberByAdmin(memberDetails.getMember().getMemberNo(), memberNo, dto));
    }

    // 강제 탈퇴 (익명화, 본인 계정 불가)
    @DeleteMapping("/members/{memberNo}")
    public ResponseEntity<Void> deleteMember(@AuthenticationPrincipal CustomMemberDetails memberDetails, @PathVariable Long memberNo) {

        memberService.withdrawMemberByAdmin(memberDetails.getMember().getMemberNo(), memberNo);

        return ResponseEntity.noContent().build();
    }
}
