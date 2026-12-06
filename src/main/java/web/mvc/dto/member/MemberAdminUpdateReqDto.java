package web.mvc.dto.member;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

// 관리자 회원 수정 (보낸 항목만 변경)
@Getter @Setter @NoArgsConstructor
public class MemberAdminUpdateReqDto {

    private String status;          // ACTIVE / SUSPENDED (WITHDRAWN은 탈퇴 기능으로만)
    private String statusReason;    // 정지 이유 (비우면 ADMIN)
    private LocalDate birthDate;
    private String gender;          // MALE / FEMALE / OTHER
}
