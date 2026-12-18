package web.mvc.dto.school;

// 합치기 결과: 합친 학과 + 비교값이 바뀐 짝 찾는 중 과팅 신청 수 + 그 자리에서 생긴 매칭 수
public record SchoolDepartmentMergeResDto(SchoolDepartmentAdminResDto department, int meetingApplications, int matches) {
}
