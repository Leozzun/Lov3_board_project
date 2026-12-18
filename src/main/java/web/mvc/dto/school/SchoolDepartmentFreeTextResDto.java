package web.mvc.dto.school;

import java.util.List;

/**
 * 관리자 합치기 화면: 목록에 없는 직접 입력 학과 하나 (비교값이 같은 이름은 한 줄). 회원 정보 없이 이름과 회원 수만
 * name = 가장 많이 쓴 이름, otherNames = 같은 줄로 묶인 다른 적은 방식(많은 순, 최대 3개), candidates = 비슷한 목록 학과(최대 3개)
 */
public record SchoolDepartmentFreeTextResDto(String name, long memberCount, List<String> otherNames, List<Candidate> candidates) {

    public record Candidate(Long departmentId, String departmentName) {
    }
}
