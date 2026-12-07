package web.mvc.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import web.mvc.dto.admin.ImageReprocessResDto;
import web.mvc.dto.member.MemberAdminUpdateReqDto;
import web.mvc.dto.member.MemberResDto;
import web.mvc.dto.tag.TagOrderReqDto;
import web.mvc.dto.tag.TagReqDto;
import web.mvc.dto.tag.TagResDto;
import web.mvc.security.CustomMemberDetails;
import web.mvc.service.ImageReprocessService;
import web.mvc.service.MemberService;
import web.mvc.service.TasteTagService;
import web.mvc.service.AiAdminService;
import web.mvc.dto.ai.AiStatusResDto;
import web.mvc.service.IdentityVerificationService;
import web.mvc.dto.verification.AdminPhotoReviewResDto;
import web.mvc.dto.verification.AdminVerificationResDto;
import web.mvc.dto.verification.RejectReqDto;

import java.util.List;

@RestController
@RequestMapping("/admin")
@RequiredArgsConstructor
public class AdminController {

    private final MemberService memberService;
    private final ImageReprocessService imageReprocessService;
    private final TasteTagService tasteTagService;
    private final AiAdminService aiAdminService;
    private final IdentityVerificationService identityVerificationService;

    // ---------- AI 연결 확인 (Lambda 왕복, Bedrock 호출 없음) ----------

    @PostMapping("/ai/ping")
    public ResponseEntity<AiStatusResDto> pingAi() {
        return ResponseEntity.ok(aiAdminService.ping());
    }

    // ---------- 본인확인 검수 (셀카 URL 10분) ----------

    @GetMapping("/verifications")
    public ResponseEntity<List<AdminVerificationResDto>> getPendingVerifications() {
        return ResponseEntity.ok(identityVerificationService.getPending());
    }

    @PostMapping("/verifications/{verificationId}/approve")
    public ResponseEntity<Void> approveVerification(@AuthenticationPrincipal CustomMemberDetails memberDetails, @PathVariable Long verificationId) {
        identityVerificationService.approve(memberDetails.getMember().getMemberNo(), verificationId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/verifications/{verificationId}/reject")
    public ResponseEntity<Void> rejectVerification(@AuthenticationPrincipal CustomMemberDetails memberDetails, @PathVariable Long verificationId,
                                                   @RequestBody RejectReqDto dto) {
        identityVerificationService.reject(memberDetails.getMember().getMemberNo(), verificationId, dto.getReason());
        return ResponseEntity.noContent().build();
    }

    // ---------- 본인확인 회원의 대표 사진 변경 확인 ----------

    @GetMapping("/photo-reviews")
    public ResponseEntity<List<AdminPhotoReviewResDto>> getPendingPhotoReviews() {
        return ResponseEntity.ok(identityVerificationService.getPendingPhotoReviews());
    }

    @PostMapping("/photo-reviews/{reviewId}/approve")
    public ResponseEntity<Void> approvePhotoChange(@AuthenticationPrincipal CustomMemberDetails memberDetails, @PathVariable Long reviewId) {
        identityVerificationService.approvePhotoChange(memberDetails.getMember().getMemberNo(), reviewId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/photo-reviews/{reviewId}/reject")
    public ResponseEntity<Void> rejectPhotoChange(@AuthenticationPrincipal CustomMemberDetails memberDetails, @PathVariable Long reviewId,
                                                  @RequestBody RejectReqDto dto) {
        identityVerificationService.rejectPhotoChange(memberDetails.getMember().getMemberNo(), reviewId, dto.getReason());
        return ResponseEntity.noContent().build();
    }

    // ---------- 취향 태그 (삭제 대신 숨김) ----------

    @GetMapping("/tags")
    public ResponseEntity<List<TagResDto>> getAllTags() {
        return ResponseEntity.ok(tasteTagService.getAllTags());
    }

    @PostMapping("/tags")
    public ResponseEntity<TagResDto> addTag(@RequestBody TagReqDto dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(tasteTagService.addTag(dto));
    }

    @PatchMapping("/tags/{tagId}")
    public ResponseEntity<TagResDto> updateTag(@PathVariable Long tagId, @RequestBody TagReqDto dto) {
        return ResponseEntity.ok(tasteTagService.updateTag(tagId, dto));
    }

    @PutMapping("/tags/order")
    public ResponseEntity<List<TagResDto>> reorderTags(@RequestBody TagOrderReqDto dto) {
        return ResponseEntity.ok(tasteTagService.reorderTags(dto.getTagIds()));
    }

    // 기존 사진 재처리 (배포 후 1회). dryRun=true면 대상만 확인 (docs/DEPLOY_ENV.md 14장)
    @PostMapping("/images/reprocess")
    public ResponseEntity<ImageReprocessResDto> reprocessImages(@RequestParam(defaultValue = "true") boolean dryRun) {
        return ResponseEntity.ok(imageReprocessService.reprocess(dryRun));
    }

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
