package web.mvc.service;

import org.springframework.web.multipart.MultipartFile;

public interface S3FileService {

    // 이미지 검증 후 S3에 저장하고 S3 키를 반환 (DB에는 이 키를 저장)
    // dir: 용도별 폴더 (profile, place, selfie ...)
    String upload(MultipartFile file, String dir);

    // 1시간 유효한 서명 URL (key가 없으면 null)
    String getUrl(String key);

    // S3에서 삭제 (key가 없으면 아무것도 안 함)
    void delete(String key);
}
