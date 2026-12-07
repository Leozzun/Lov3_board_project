package web.mvc.dto.verification;

import lombok.Getter;

import java.time.LocalDateTime;
import java.util.List;

// 관리자 사진 변경 확인 항목: 새 대표 사진과 승인 때 사진(지금도 남아 있는 것만)
@Getter
public class AdminPhotoReviewResDto {

    private final Long reviewId;
    private final Long memberNo;
    private final String name;
    private final String newPhotoUrl;
    private final List<String> verifiedPhotoUrls;   // 비어 있으면 비교할 사진 없음 (사용자가 승인 때 사진을 모두 지움)
    private final LocalDateTime verifiedDate;
    private final LocalDateTime requestDate;

    public AdminPhotoReviewResDto(Long reviewId, Long memberNo, String name, String newPhotoUrl, List<String> verifiedPhotoUrls,
                                  LocalDateTime verifiedDate, LocalDateTime requestDate) {
        this.reviewId = reviewId;
        this.memberNo = memberNo;
        this.name = name;
        this.newPhotoUrl = newPhotoUrl;
        this.verifiedPhotoUrls = verifiedPhotoUrls;
        this.verifiedDate = verifiedDate;
        this.requestDate = requestDate;
    }
}
