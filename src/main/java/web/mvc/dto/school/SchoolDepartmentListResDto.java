package web.mvc.dto.school;

import java.util.List;

// 회원 학과 목록. source = 공공데이터로 넣은 학과가 있으면 화면 출처 표시("대학알리미"), 없으면 null (공공누리 제1유형)
public record SchoolDepartmentListResDto(List<Item> departments, String source) {

    public record Item(Long departmentId, String departmentName) {
    }
}
