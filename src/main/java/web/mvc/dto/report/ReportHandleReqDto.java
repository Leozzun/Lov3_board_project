package web.mvc.dto.report;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// 관리자 신고 처리: HIDE(숨김) / RESTORE(숨김 해제) / DELETE(삭제, 30일 보관) / DISMISS(문제 없음). 사용자 신고는 DISMISS만
@Getter @Setter @NoArgsConstructor
public class ReportHandleReqDto {

    private String targetType;
    private Long targetId;
    private String action;
}
