package web.mvc.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import web.mvc.domain.MeetingApplication;
import web.mvc.domain.Member;
import web.mvc.repository.MeetingApplicationRepository;
import web.mvc.service.DepartmentKeyService;

import java.util.Objects;

/**
 * 과팅 신청의 학과 비교값 (U4-7). 짝을 찾는 중(WAITING)인 신청만 바꿈 — 끝난 매칭·취소는 그대로
 * - 배포 뒤 서버가 켜질 때: 비어 있는 것만 채움 (V47 전 신청)
 * - 관리자가 학과를 합치거나 추가·이름을 바꾼 뒤: 그 학교 신청을 다시 계산
 * 신청 당시 학과 이름으로 계산. 회원이 그 이름 그대로 목록 학과를 골라 둔 상태면 그 번호도 씀
 */
@Component
@RequiredArgsConstructor
public class MeetingDepartmentKeys {

    private final MeetingApplicationRepository applicationRepository;
    private final DepartmentKeyService departmentKeyService;

    // 바뀐 신청 수
    @Transactional
    public int refresh(Long schoolId, boolean onlyMissing) {
        int changed = 0;
        for (MeetingApplication a : applicationRepository.findWaitingWithDepartment(schoolId, onlyMissing)) {
            Member m = a.getMember();
            boolean sameAsNow = m.getSchool() != null && m.getSchool().getSchoolId().equals(a.getSchoolId())
                    && m.getDepartment() != null && m.getDepartment().strip().equals(a.getDepartment());
            String key = departmentKeyService.keyOf(a.getSchoolId(), sameAsNow ? m.getDepartmentId() : null, a.getDepartment());
            if (!Objects.equals(key, a.getDepartmentKey())) {
                a.setDepartmentKey(key);
                changed++;
            }
        }
        return changed;
    }
}
