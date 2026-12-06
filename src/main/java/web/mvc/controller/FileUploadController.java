package web.mvc.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import web.mvc.security.CustomMemberDetails;
import web.mvc.service.S3FileService;

import java.util.Map;

/**
 * 이미지 업로드 (처리 후 S3 임시 위치 tmp/{회원번호}/에 저장)
 * 응답: {"imageKey": "tmp/12/3f2a...e1.jpg", "imageUrl": "https://...서명 URL"}
 * - imageKey: 장소 등록·수정, 내 사진 저장 요청에 그대로 넣음 → 그때 정식 경로(place/, profile/)로 옮김
 *   (본인이 올린 임시 키만 사용 가능. 저장하지 않은 임시 파일은 S3 수명 주기 규칙으로 1일 뒤 삭제)
 * - imageUrl: 업로드 직후 미리보기용 (1시간 유효)
 */
@RestController
@RequiredArgsConstructor
public class FileUploadController {

    private final S3FileService s3FileService;

    // 관리자 전용 (장소 사진)
    @PostMapping("/admin/upload/image")
    public ResponseEntity<Map<String, String>> adminUploadImage(@AuthenticationPrincipal CustomMemberDetails memberDetails,
                                                                @RequestParam("file") MultipartFile file) {
        return upload(file, memberDetails);
    }

    // 로그인한 유저 전용 (프로필 사진)
    @PostMapping("/upload/image")
    public ResponseEntity<Map<String, String>> uploadImage(@AuthenticationPrincipal CustomMemberDetails memberDetails,
                                                           @RequestParam("file") MultipartFile file) {
        return upload(file, memberDetails);
    }

    private ResponseEntity<Map<String, String>> upload(MultipartFile file, CustomMemberDetails memberDetails) {
        String key = s3FileService.upload(file, s3FileService.tempDir(memberDetails.getMember().getMemberNo()));
        return ResponseEntity.ok(Map.of("imageKey", key, "imageUrl", s3FileService.getUrl(key)));
    }
}
