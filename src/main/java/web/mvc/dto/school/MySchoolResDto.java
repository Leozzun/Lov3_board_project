package web.mvc.dto.school;

import lombok.Getter;

import java.time.LocalDate;
import java.time.LocalDateTime;

// 내 학교 인증 상태 (마이페이지 학교 인증 카드)
@Getter
public class MySchoolResDto {

    private final Long schoolId;                 // 인증 전이면 null
    private final String schoolName;
    private final LocalDateTime verifiedDate;    // 이 학교로 인증(학교 변경)한 시각
    private final LocalDate nextChangeDate;      // 다른 학교로 바꿀 수 있는 날 (30일에 한 번). 지금 바꿀 수 있으면 null
    private final Long signupEmailSchoolId;      // 가입 이메일이 학교 메일이면 그 학교 ("이 메일로 학교 인증" 버튼), 아니면 null
    private final String signupEmailSchoolName;

    public MySchoolResDto(Long schoolId, String schoolName, LocalDateTime verifiedDate, LocalDate nextChangeDate,
                          Long signupEmailSchoolId, String signupEmailSchoolName) {
        this.schoolId = schoolId;
        this.schoolName = schoolName;
        this.verifiedDate = verifiedDate;
        this.nextChangeDate = nextChangeDate;
        this.signupEmailSchoolId = signupEmailSchoolId;
        this.signupEmailSchoolName = signupEmailSchoolName;
    }
}
