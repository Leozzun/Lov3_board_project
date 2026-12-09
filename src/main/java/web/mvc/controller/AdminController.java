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
import web.mvc.config.FeatureFlags;
import web.mvc.dto.verification.AdminPhotoReviewResDto;
import web.mvc.dto.verification.AdminVerificationResDto;
import web.mvc.dto.verification.RejectReqDto;
import web.mvc.dto.place.GoogleCandidateResDto;
import web.mvc.dto.place.GooglePlacesStatusResDto;
import web.mvc.dto.place.PlaceConfirmReqDto;
import web.mvc.dto.place.PlaceConfirmResDto;
import web.mvc.dto.place.PlaceExtractReqDto;
import web.mvc.dto.place.PlaceExtractResDto;
import web.mvc.service.AdminPlaceService;
import web.mvc.service.AdminSchoolService;
import web.mvc.dto.school.SchoolAdminResDto;
import web.mvc.dto.school.SchoolDomainReqDto;
import web.mvc.dto.school.SchoolReqDto;
import web.mvc.dto.school.SchoolRequestHandleReqDto;
import web.mvc.dto.school.SchoolRequestResDto;
import web.mvc.dto.report.AdminReportResDto;
import web.mvc.dto.report.AnonymousRevealLogResDto;
import web.mvc.dto.report.AnonymousRevealReqDto;
import web.mvc.dto.report.AnonymousRevealResDto;
import web.mvc.dto.report.ReportHandleReqDto;
import web.mvc.service.AdminReportService;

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
    private final FeatureFlags featureFlags;
    private final AdminPlaceService adminPlaceService;
    private final AdminSchoolService adminSchoolService;
    private final AdminReportService adminReportService;

    // ---------- AI 연결 확인 (Lambda 왕복, Bedrock 호출 없음) ----------

    @PostMapping("/ai/ping")
    public ResponseEntity<AiStatusResDto> pingAi() {
        return ResponseEntity.ok(aiAdminService.ping());
    }

    // ---------- 게시판 신고 (UNIV3 U3-4) ----------

    // status: PENDING(처리 전, 기본) / HANDLED(최근 처리)
    @GetMapping("/reports")
    public ResponseEntity<List<AdminReportResDto>> getReports(@RequestParam(defaultValue = "PENDING") String status) {
        return ResponseEntity.ok(adminReportService.getReports(status));
    }

    @PostMapping("/reports/handle")
    public ResponseEntity<Void> handleReport(@AuthenticationPrincipal CustomMemberDetails memberDetails, @RequestBody ReportHandleReqDto dto) {
        adminReportService.handle(dto, memberDetails.getMember().getMemberNo());
        return ResponseEntity.noContent().build();
    }

    // 신고된 익명 글·댓글의 작성자 확인 (사유 필수, 열람 기록 저장)
    @PostMapping("/reports/reveal")
    public ResponseEntity<AnonymousRevealResDto> revealWriter(@AuthenticationPrincipal CustomMemberDetails memberDetails,
                                                              @RequestBody AnonymousRevealReqDto dto) {
        return ResponseEntity.ok(adminReportService.reveal(dto, memberDetails.getMember().getMemberNo()));
    }

    @GetMapping("/reports/reveal-logs")
    public ResponseEntity<List<AnonymousRevealLogResDto>> getRevealLogs() {
        return ResponseEntity.ok(adminReportService.getRevealLogs());
    }

    // ---------- 학교 관리 (UNIV3 U2) ----------

    @GetMapping("/schools")
    public ResponseEntity<List<SchoolAdminResDto>> getSchools() {
        return ResponseEntity.ok(adminSchoolService.getSchools());
    }

    @PostMapping("/schools")
    public ResponseEntity<SchoolAdminResDto> addSchool(@RequestBody SchoolReqDto dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(adminSchoolService.addSchool(dto));
    }

    @PatchMapping("/schools/{schoolId}")
    public ResponseEntity<SchoolAdminResDto> updateSchool(@PathVariable Long schoolId, @RequestBody SchoolReqDto dto) {
        return ResponseEntity.ok(adminSchoolService.updateSchool(schoolId, dto));
    }

    @PostMapping("/schools/{schoolId}/domains")
    public ResponseEntity<SchoolAdminResDto> addSchoolDomain(@PathVariable Long schoolId, @RequestBody SchoolDomainReqDto dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(adminSchoolService.addDomain(schoolId, dto));
    }

    @DeleteMapping("/schools/{schoolId}/domains/{domainId}")
    public ResponseEntity<SchoolAdminResDto> deleteSchoolDomain(@PathVariable Long schoolId, @PathVariable Long domainId) {
        return ResponseEntity.ok(adminSchoolService.deleteDomain(schoolId, domainId));
    }

    // 우리 학교 추가 요청: 목록(처리 전, 도메인별) / 기존 학교에 연결 / 새 학교로 추가 / 무시
    @GetMapping("/schools/requests")
    public ResponseEntity<List<SchoolRequestResDto>> getSchoolRequests() {
        return ResponseEntity.ok(adminSchoolService.getRequests());
    }

    @PostMapping("/schools/requests/link")
    public ResponseEntity<SchoolAdminResDto> linkSchoolRequest(@RequestBody SchoolRequestHandleReqDto dto) {
        return ResponseEntity.ok(adminSchoolService.linkRequest(dto));
    }

    @PostMapping("/schools/requests/create")
    public ResponseEntity<SchoolAdminResDto> createSchoolFromRequest(@RequestBody SchoolRequestHandleReqDto dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(adminSchoolService.createFromRequest(dto));
    }

    @PostMapping("/schools/requests/ignore")
    public ResponseEntity<Void> ignoreSchoolRequest(@RequestBody SchoolRequestHandleReqDto dto) {
        adminSchoolService.ignoreRequest(dto.getDomain());
        return ResponseEntity.noContent().build();
    }

    // ---------- AI 장소 추출·확정 (7단계) ----------

    // 글 → AI 추출 → Google 검색 → 신뢰도 (저장 없음)
    @PostMapping("/places/extract")
    public ResponseEntity<PlaceExtractResDto> extractPlaces(@RequestBody PlaceExtractReqDto dto) {
        return ResponseEntity.ok(adminPlaceService.extract(dto.getText()));
    }

    // LOW/NOT_FOUND용 Google 직접 검색
    @GetMapping("/places/google-search")
    public ResponseEntity<List<GoogleCandidateResDto>> searchGooglePlaces(@RequestParam String query) {
        return ResponseEntity.ok(adminPlaceService.searchGoogle(query));
    }

    // 확정 → 장소 탭에 추가 (이미 있는 place_id면 재사용). "공개 장소 확인"이 true가 아니면 400
    @PostMapping("/places/confirm")
    public ResponseEntity<List<PlaceConfirmResDto>> confirmPlaces(@AuthenticationPrincipal CustomMemberDetails memberDetails,
                                                                  @RequestBody PlaceConfirmReqDto dto) {
        return ResponseEntity.ok(adminPlaceService.confirm(memberDetails.getMember().getMemberNo(), dto));
    }

    @GetMapping("/places/google-status")
    public ResponseEntity<GooglePlacesStatusResDto> getGooglePlacesStatus() {
        return ResponseEntity.ok(adminPlaceService.googleStatus());
    }

    // ---------- 본인확인 검수 (셀카 URL 10분) ----------

    @GetMapping("/verifications")
    public ResponseEntity<List<AdminVerificationResDto>> getPendingVerifications() {
        featureFlags.requireIdentityVerification();
        return ResponseEntity.ok(identityVerificationService.getPending());
    }

    @PostMapping("/verifications/{verificationId}/approve")
    public ResponseEntity<Void> approveVerification(@AuthenticationPrincipal CustomMemberDetails memberDetails, @PathVariable Long verificationId) {
        featureFlags.requireIdentityVerification();
        identityVerificationService.approve(memberDetails.getMember().getMemberNo(), verificationId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/verifications/{verificationId}/reject")
    public ResponseEntity<Void> rejectVerification(@AuthenticationPrincipal CustomMemberDetails memberDetails, @PathVariable Long verificationId,
                                                   @RequestBody RejectReqDto dto) {
        featureFlags.requireIdentityVerification();
        identityVerificationService.reject(memberDetails.getMember().getMemberNo(), verificationId, dto.getReason());
        return ResponseEntity.noContent().build();
    }

    // ---------- 본인확인 회원의 대표 사진 변경 확인 ----------

    @GetMapping("/photo-reviews")
    public ResponseEntity<List<AdminPhotoReviewResDto>> getPendingPhotoReviews() {
        featureFlags.requireIdentityVerification();
        return ResponseEntity.ok(identityVerificationService.getPendingPhotoReviews());
    }

    @PostMapping("/photo-reviews/{reviewId}/approve")
    public ResponseEntity<Void> approvePhotoChange(@AuthenticationPrincipal CustomMemberDetails memberDetails, @PathVariable Long reviewId) {
        featureFlags.requireIdentityVerification();
        identityVerificationService.approvePhotoChange(memberDetails.getMember().getMemberNo(), reviewId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/photo-reviews/{reviewId}/reject")
    public ResponseEntity<Void> rejectPhotoChange(@AuthenticationPrincipal CustomMemberDetails memberDetails, @PathVariable Long reviewId,
                                                  @RequestBody RejectReqDto dto) {
        featureFlags.requireIdentityVerification();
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
