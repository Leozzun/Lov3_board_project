package web.mvc.service;

import web.mvc.dto.home.HomeResDto;

// 홈 (U6, SPEC 10): 기존 서비스(시간표·미팅·게시판)를 섹션마다 따로 불러서 묶음
public interface HomeService {

    // schoolId: 관리자만 쓰는 "볼 학교" (2026-12-16). 회원이 보내면 무시하고 본인 학교
    HomeResDto getHome(Long memberNo, Long schoolId);
}
