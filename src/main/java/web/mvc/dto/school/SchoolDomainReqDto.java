package web.mvc.dto.school;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// 관리자 학교 도메인 추가
@Getter @Setter @NoArgsConstructor
public class SchoolDomainReqDto {

    private String domain;                 // 예: g.shingu.ac.kr (@ 없이, 소문자로 저장)
    private Boolean includeSubdomains;     // true면 하위 도메인도 인정 (기본 false)
}
