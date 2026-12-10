package web.mvc.service;

import web.mvc.dto.home.HomeResDto;

// 홈 (U6, SPEC 10): 기존 서비스(시간표·미팅·게시판)를 섹션마다 따로 불러서 묶음
public interface HomeService {

    HomeResDto getHome(Long memberNo);
}
