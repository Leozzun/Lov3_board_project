package web.mvc.dto.admin;

import lombok.Getter;

import java.util.List;

// 기존 사진 재처리 결과
@Getter
public class ImageReprocessResDto {

    private final boolean dryRun;
    private final int total;                    // DB가 참조하는 사진 키 수 (회원 사진 + 장소 사진, 중복 제외)
    private final List<String> processed;       // 처리한 키 (dryRun이면 처리할 키)
    private final List<String> skipped;         // 이미 처리된 키 (lov3-processed)
    private final List<Failure> failed;

    public ImageReprocessResDto(boolean dryRun, int total, List<String> processed, List<String> skipped, List<Failure> failed) {
        this.dryRun = dryRun;
        this.total = total;
        this.processed = processed;
        this.skipped = skipped;
        this.failed = failed;
    }

    @Getter
    public static class Failure {
        private final String key;
        private final String reason;

        public Failure(String key, String reason) {
            this.key = key;
            this.reason = reason;
        }
    }
}
