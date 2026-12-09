package web.mvc.dto.report;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// 신고: 대상(BOARD 글번호 / COMMENT 댓글번호 / MEMBER 회원번호) + 사유 (기타면 내용 필수)
@Getter @Setter @NoArgsConstructor
public class ReportReqDto {

    private String targetType;
    private Long targetId;
    private String reason;               // CONTACT, ABUSE, SEXUAL, IMPERSONATION, MONEY, ETC
    private String detail;               // 500자 이하, 관리자만 봄
}
