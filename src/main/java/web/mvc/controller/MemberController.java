package web.mvc.controller;


import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import web.mvc.dto.member.NameReqDto;
import web.mvc.dto.member.GenderReqDto;
import web.mvc.dto.member.PhotosReqDto;
import web.mvc.dto.member.TagsReqDto;
import web.mvc.dto.contact.ContactReqDto;
import web.mvc.dto.contact.ContactResDto;
import web.mvc.service.MemberContactService;
import web.mvc.dto.verification.MyVerificationResDto;
import web.mvc.service.IdentityVerificationService;
import web.mvc.config.FeatureFlags;
import org.springframework.web.multipart.MultipartFile;
import web.mvc.dto.member.WithdrawReqDto;
import web.mvc.dto.member.MemberReqDto;
import web.mvc.dto.member.MemberResDto;
import web.mvc.exception.MemberException;
import web.mvc.domain.Member;
import web.mvc.dto.member.BirthDateReqDto;
import web.mvc.dto.member.MemberSignUpReqDto;
import web.mvc.security.CustomMemberDetails;
import web.mvc.service.MemberService;

@RestController
@RequiredArgsConstructor
@RequestMapping("/members")
public class MemberController {

    private final MemberService memberService;
    private final MemberContactService memberContactService;
    private final IdentityVerificationService identityVerificationService;
    private final FeatureFlags featureFlags;

    @PostMapping
    public ResponseEntity<MemberResDto> signUp(@RequestBody MemberSignUpReqDto dto) {

        MemberResDto result =  memberService.signUp(dto);

        return ResponseEntity.status(HttpStatus.CREATED).body(result);
    }

    // 아이디 사용 가능 여부 GET /members/check 는 IP당 호출 제한이 있어서 MemberIdCheckController

    @GetMapping("/my")
    public ResponseEntity<MemberResDto> getMyInfo(@AuthenticationPrincipal CustomMemberDetails memberDetails) {

        MemberResDto result =  memberService.getMyInfo(memberDetails.getMember().getMemberNo());

        return ResponseEntity.status(HttpStatus.OK).body(result);
    }

    @PutMapping("/my")
    public ResponseEntity<MemberResDto> updateMyInfo(@AuthenticationPrincipal CustomMemberDetails memberDetails, @RequestBody MemberReqDto dto) {

        MemberResDto result =  memberService.updateMyInfo(memberDetails.getMember().getMemberNo(), dto);

        return ResponseEntity.status(HttpStatus.OK).body(result);
    }

    // 온보딩: 닉네임 (한 번만. 이미 있으면 400, 이후 수정은 PUT /members/my)
    @PutMapping("/my/name")
    public ResponseEntity<MemberResDto> enterName(@AuthenticationPrincipal CustomMemberDetails memberDetails, @RequestBody NameReqDto dto) {

        return ResponseEntity.ok(memberService.enterName(memberDetails.getMember().getMemberNo(), dto.getName()));
    }

    // 온보딩: 성별 (한 번만. 이미 있으면 400)
    @PutMapping("/my/gender")
    public ResponseEntity<MemberResDto> enterGender(@AuthenticationPrincipal CustomMemberDetails memberDetails, @RequestBody GenderReqDto dto) {

        return ResponseEntity.ok(memberService.enterGender(memberDetails.getMember().getMemberNo(), dto.getGender()));
    }

    // 미팅 첫 신청 때 생년월일 (한 번만, U5-2). 만 14세 미만이면 정지가 저장된 뒤 403 (서비스 트랜잭션이 끝난 뒤 던지므로 정지는 그대로 남음)
    @PutMapping("/my/birth-date")
    public ResponseEntity<MemberResDto> enterBirthDate(@AuthenticationPrincipal CustomMemberDetails memberDetails, @RequestBody BirthDateReqDto dto) {
        MemberResDto result = memberService.enterBirthDate(memberDetails.getMember().getMemberNo(), dto.getBirthDate());
        if (Member.STATUS_SUSPENDED.equals(result.getStatus())) {
            throw new MemberException("만 14세 미만은 UNIV3를 이용할 수 없어요. 계정이 이용 정지됐어요.", HttpStatus.FORBIDDEN);
        }
        return ResponseEntity.ok(result);
    }

    // 온보딩: 활동 지역 (1~3개)
    // 본인확인: 상태 조회, 신청(포즈 받기), 포즈 셀카 올리기 (feature.identity-verification=false면 404)
    @GetMapping("/my/verification")
    public ResponseEntity<MyVerificationResDto> getMyVerification(@AuthenticationPrincipal CustomMemberDetails memberDetails) {
        featureFlags.requireIdentityVerification();

        return ResponseEntity.ok(identityVerificationService.getMyVerification(memberDetails.getMember().getMemberNo()));
    }

    @PostMapping("/my/verification")
    public ResponseEntity<MyVerificationResDto> requestVerification(@AuthenticationPrincipal CustomMemberDetails memberDetails) {
        featureFlags.requireIdentityVerification();

        return ResponseEntity.ok(identityVerificationService.request(memberDetails.getMember().getMemberNo()));
    }

    @PostMapping("/my/verification/selfie")
    public ResponseEntity<MyVerificationResDto> submitSelfie(@AuthenticationPrincipal CustomMemberDetails memberDetails,
                                                             @RequestParam("file") MultipartFile file) {
        featureFlags.requireIdentityVerification();

        return ResponseEntity.ok(identityVerificationService.submitSelfie(memberDetails.getMember().getMemberNo(), file));
    }

    // 내 연락처 (본인만. 상대에게 공개는 5·6장)
    @GetMapping("/my/contact")
    public ResponseEntity<ContactResDto> getMyContact(@AuthenticationPrincipal CustomMemberDetails memberDetails) {

        return ResponseEntity.ok(memberContactService.getMyContact(memberDetails.getMember().getMemberNo()));
    }

    @PutMapping("/my/contact")
    public ResponseEntity<ContactResDto> updateMyContact(@AuthenticationPrincipal CustomMemberDetails memberDetails, @RequestBody ContactReqDto dto) {

        return ResponseEntity.ok(memberContactService.updateMyContact(memberDetails.getMember().getMemberNo(), dto));
    }

    @PutMapping("/my/tags")
    public ResponseEntity<MemberResDto> updateMyTags(@AuthenticationPrincipal CustomMemberDetails memberDetails, @RequestBody TagsReqDto dto) {

        return ResponseEntity.ok(memberService.updateMyTags(memberDetails.getMember().getMemberNo(), dto.getTagIds()));
    }

    // 내 사진 저장 (최대 6장, 보낸 순서 = 표시 순서, 첫 번째 = 대표 사진)
    @PutMapping("/my/photos")
    public ResponseEntity<MemberResDto> updateMyPhotos(@AuthenticationPrincipal CustomMemberDetails memberDetails, @RequestBody PhotosReqDto dto) {

        return ResponseEntity.ok(memberService.updateMyPhotos(memberDetails.getMember().getMemberNo(), dto.getKeys()));
    }

    // 본인 탈퇴 (비밀번호 재확인). DELETE 본문은 프록시에서 버려질 수 있어 POST 사용
    @PostMapping("/my/withdraw")
    public ResponseEntity<Void> withdrawMyAccount(@AuthenticationPrincipal CustomMemberDetails memberDetails, @RequestBody WithdrawReqDto dto) {

        memberService.withdrawMyAccount(memberDetails.getMember().getMemberNo(), dto.getPwd());

        return ResponseEntity.noContent().build();
    }

}
