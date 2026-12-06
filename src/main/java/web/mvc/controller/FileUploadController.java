package web.mvc.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import web.mvc.service.S3FileService;

import java.util.Map;

/**
 * 이미지 업로드 (S3 저장)
 * 응답: {"imageKey": "place/3f2a...e1.jpg", "imageUrl": "https://...서명 URL"}
 * - imageKey: 장소 등록·프로필 수정 요청에 그대로 넣어서 저장
 * - imageUrl: 업로드 직후 미리보기용 (1시간 유효)
 */
@RestController
@RequiredArgsConstructor
public class FileUploadController {

    private final S3FileService s3FileService;

    // 관리자 전용 (장소 사진)
    @PostMapping("/admin/upload/image")
    public ResponseEntity<Map<String, String>> adminUploadImage(@RequestParam("file") MultipartFile file) {
        return upload(file, "place");
    }

    // 로그인한 유저 전용 (프로필 사진)
    @PostMapping("/upload/image")
    public ResponseEntity<Map<String, String>> uploadImage(@RequestParam("file") MultipartFile file) {
        return upload(file, "profile");
    }

    private ResponseEntity<Map<String, String>> upload(MultipartFile file, String dir) {
        String key = s3FileService.upload(file, dir);
        return ResponseEntity.ok(Map.of("imageKey", key, "imageUrl", s3FileService.getUrl(key)));
    }
}
