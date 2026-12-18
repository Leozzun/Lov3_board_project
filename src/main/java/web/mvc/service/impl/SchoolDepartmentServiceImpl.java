package web.mvc.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import web.mvc.domain.Member;
import web.mvc.domain.SchoolDepartment;
import web.mvc.dto.school.SchoolDepartmentListResDto;
import web.mvc.exception.MemberException;
import web.mvc.repository.MemberRepository;
import web.mvc.repository.SchoolDepartmentRepository;
import web.mvc.service.SchoolDepartmentService;

import java.util.List;
import java.util.Objects;

/**
 * 회원 학과 목록 (U4-7, SPEC 2-6)
 * - 내 학교(학교 인증한 학교)의 숨기지 않은 학과만. 회원 정보·인원수 없음
 * - 학교가 없으면(학교 인증 전 계정은 JWTFilter가 먼저 403, 학교 없는 관리자) 404
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SchoolDepartmentServiceImpl implements SchoolDepartmentService {

    static final String PUBLIC_SOURCE_LABEL = "대학알리미";

    private final MemberRepository memberRepository;
    private final SchoolDepartmentRepository departmentRepository;

    @Override
    public SchoolDepartmentListResDto getMyDepartments(Long memberNo) {
        Member member = memberRepository.findById(memberNo).orElseThrow(SchoolDepartmentServiceImpl::notFound);
        if (member.getSchool() == null) throw notFound();
        List<SchoolDepartment> list = departmentRepository.findBySchoolSchoolIdAndHiddenFalseOrderByDepartmentNameAsc(member.getSchool().getSchoolId());
        boolean anyPublic = list.stream().anyMatch(d -> SchoolDepartment.SOURCE_PUBLIC.equals(d.getSource()));
        return new SchoolDepartmentListResDto(
                list.stream().map(d -> new SchoolDepartmentListResDto.Item(d.getSchoolDepartmentId(), d.getDepartmentName())).toList(),
                anyPublic ? PUBLIC_SOURCE_LABEL : null);
    }

    @Override
    public SchoolDepartment pickable(Member member, Long departmentId) {
        if (member.getSchool() == null) throw new MemberException("학교 인증 뒤에 학과 목록에서 고를 수 있어요.");
        return departmentRepository.findBySchoolDepartmentIdAndSchoolSchoolId(departmentId, member.getSchool().getSchoolId())
                .filter(d -> !d.isHidden() || Objects.equals(d.getSchoolDepartmentId(), member.getDepartmentId()))
                .orElseThrow(() -> new MemberException("목록에 없는 학과예요. 다시 골라 주세요."));
    }

    private static MemberException notFound() {
        return new MemberException("학교 인증 뒤에 학과 목록을 볼 수 있어요.", HttpStatus.NOT_FOUND);
    }
}
