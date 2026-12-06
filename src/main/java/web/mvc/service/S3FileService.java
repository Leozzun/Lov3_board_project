package web.mvc.service;

import org.springframework.web.multipart.MultipartFile;

public interface S3FileService {

    // 키(key): DB에 저장하는 값. dev/·prod/ 경로는 빼고 저장 (예: place/3f2a...e1.jpg, legacy/피크닉.jpg)
    //          실제 S3 위치는 {dev|prod}/{key}

    // 이미지 검증 후 S3에 저장하고 키를 반환
    // dir: 용도별 폴더 (profile, place, selfie ...)
    String upload(MultipartFile file, String dir);

    // 1시간 유효한 서명 URL (key가 없으면 null)
    String getUrl(String key);

    // S3에서 삭제 (key가 없으면 아무것도 안 함)
    void delete(String key);

    // 사진 키 저장 전 검사 → 저장할 값 반환
    // - 빈 값: null (사진 없음)
    // - 지금 저장된 값과 같음: 그대로 (기존 legacy/ 사진 유지)
    // - 새 값: upload()가 만든 {dir}/{UUID}.{확장자} 형식만 허용
    //   (임의 URL, 다른 폴더, 다른 사람의 legacy/ 사진을 가져다 쓰는 것을 막음)
    String validateImageKey(String currentKey, String requestedKey, String dir);
}
