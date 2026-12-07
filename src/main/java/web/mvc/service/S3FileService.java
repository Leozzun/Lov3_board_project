package web.mvc.service;

import org.springframework.web.multipart.MultipartFile;

import java.time.Duration;

public interface S3FileService {

    // 키(key): DB에 저장하는 값. dev/·prod/ 경로는 빼고 저장 (예: place/3f2a...e1.jpg, legacy/피크닉.jpg)
    //          실제 S3 위치는 {dev|prod}/{key}

    // 이미지 검증 후 S3에 저장하고 키를 반환
    // dir: 용도별 폴더 (profile, place, selfie ...)
    String upload(MultipartFile file, String dir);

    // 1시간 유효한 서명 URL (key가 없으면 null)
    String getUrl(String key);

    // 유효 시간을 정한 서명 URL (본인확인 셀카는 10분)
    String getUrl(String key, Duration expiration);

    // S3에서 삭제 (key가 없으면 아무것도 안 함)
    void delete(String key);

    // 업로드 직후 임시 위치 (tmp/{회원번호}/). 장소 등록·사진 저장 때 정식 경로로 옮김, 안 쓰면 수명 주기 규칙으로 1일 뒤 삭제
    String tempDir(Long ownerNo);

    // 이 회원이 올린 임시 키인지 (tmp/{회원번호}/{UUID}.jpg)
    boolean isOwnTempKey(String key, Long ownerNo);

    // 임시 키를 정식 경로({dir}/{UUID}.jpg)로 복사하고 새 키를 반환 (임시 원본 삭제는 호출한 쪽에서 deleteAfterCommit)
    // 트랜잭션이 롤백되면 복사한 대상 객체를 지움 (DB에 안 남은 사진이 S3에 쌓이지 않게)
    String copyToFinal(String tempKey, String dir);

    // ---------- 기존 사진 재처리용 ----------

    // 처리(리사이즈·메타데이터 제거)를 마친 객체인지 (S3 메타데이터 lov3-processed)
    boolean isProcessed(String key);

    // 원본 내려받기
    byte[] download(String key);

    // 처리한 JPEG로 같은 키에 덮어쓰기 (처리 완료 표시 포함)
    void overwriteProcessed(String key, byte[] jpeg);

    // 트랜잭션이 커밋된 뒤에 S3에서 삭제 (DB가 롤백되면 남김, 삭제 실패는 로그만). 트랜잭션 밖이면 바로 삭제
    void deleteAfterCommit(String key);
}
