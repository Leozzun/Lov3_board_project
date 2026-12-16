package web.mvc.service;

import web.mvc.dto.stats.AdminStatsResDto;

public interface AdminStatsService {

    // schoolId가 null이거나 없는·사용 안 하는 학교면 전체
    AdminStatsResDto getStats(Long schoolId);
}
