package web.mvc.dto.school;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// 관리자 추가 요청 처리: 기존 학교에 연결(domain, schoolId) / 새 학교로 추가(domain, schoolName, regionId) / 무시(domain)
@Getter @Setter @NoArgsConstructor
public class SchoolRequestHandleReqDto {

    private String domain;
    private Long schoolId;
    private String schoolName;
    private Long regionId;
    private Boolean includeSubdomains;
}
