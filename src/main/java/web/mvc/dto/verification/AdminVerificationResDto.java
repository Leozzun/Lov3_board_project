package web.mvc.dto.verification;

import lombok.Getter;

import java.time.LocalDateTime;
import java.util.List;

// 관리자 검수 대기 항목: 셀카(10분 서명 URL)와 비교할 프로필 사진
@Getter
public class AdminVerificationResDto {

    private final Long verificationId;
    private final Long memberNo;
    private final String name;
    private final String gender;
    private final Integer age;
    private final String pose;
    private final String selfieUrl;
    private final String mainPhotoUrl;        // 셀카를 올릴 때의 대표 사진
    private final List<String> photoUrls;     // 지금 사진 전부 (대표부터)
    private final LocalDateTime submitDate;

    public AdminVerificationResDto(Long verificationId, Long memberNo, String name, String gender, Integer age, String pose,
                                   String selfieUrl, String mainPhotoUrl, List<String> photoUrls, LocalDateTime submitDate) {
        this.verificationId = verificationId;
        this.memberNo = memberNo;
        this.name = name;
        this.gender = gender;
        this.age = age;
        this.pose = pose;
        this.selfieUrl = selfieUrl;
        this.mainPhotoUrl = mainPhotoUrl;
        this.photoUrls = photoUrls;
        this.submitDate = submitDate;
    }
}
