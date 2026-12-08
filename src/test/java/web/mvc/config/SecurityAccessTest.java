package web.mvc.config;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;
import web.mvc.support.TestMembers;
import web.mvc.service.BoardService;
import web.mvc.service.MemberService;

import java.util.List;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// URL별 접근 권한 확인 (서비스는 Mock이라 DB 데이터와 무관)
@SpringBootTest
@AutoConfigureMockMvc
class SecurityAccessTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TestMembers testMembers;

    @MockBean
    private MemberService memberService;

    @MockBean
    private BoardService boardService;

    @AfterEach
    void cleanUp() {
        testMembers.cleanUp();
    }

    // 실제 회원을 만들어 토큰 발급 (JWTFilter가 DB에서 회원을 확인함)
    private String bearer(String role) {
        return testMembers.bearer(role);
    }

    @Test
    void 관리자_API는_비로그인이면_401() throws Exception {
        mockMvc.perform(get("/admin/members"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void 관리자_API는_일반_사용자면_403() throws Exception {
        mockMvc.perform(get("/admin/members").header("Authorization", bearer("ROLE_USER")))
                .andExpect(status().isForbidden());
    }

    @Test
    void 관리자_API는_관리자면_200() throws Exception {
        given(memberService.getAllMembers()).willReturn(List.of());

        mockMvc.perform(get("/admin/members").header("Authorization", bearer("ROLE_ADMIN")))
                .andExpect(status().isOk());
    }

    @Test
    void 관리자_PATCH도_일반_사용자면_403() throws Exception {
        mockMvc.perform(patch("/admin/members/1").header("Authorization", bearer("ROLE_USER")))
                .andExpect(status().isForbidden());
    }

    @Test
    void 내_게시글은_비로그인이면_401() throws Exception {
        mockMvc.perform(get("/boards/my"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void 내_게시글은_로그인하면_200() throws Exception {
        given(boardService.getMyBoards(anyLong())).willReturn(List.of());

        mockMvc.perform(get("/boards/my").header("Authorization", bearer("ROLE_USER")))
                .andExpect(status().isOk());
    }

    @Test
    void 예전_로컬_사진_경로는_더_이상_제공하지_않는다() throws Exception {
        // 2-7: /images/** 매핑 제거 (사진은 S3 서명 URL로만 제공)
        mockMvc.perform(get("/images/피크닉.jpg"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/images/피크닉.jpg").header("Authorization", bearer("ROLE_USER")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));
    }

    @Test
    void 게시글_조회는_로그인_필요_비로그인은_401() throws Exception {
        // UNIV3 (2026-12-09): 비로그인은 시작 페이지만. 게시판 목록·검색·상세 모두 로그인 필요
        mockMvc.perform(get("/boards")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/boards/search").param("keyword", "x")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/boards/1")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/boards").header("Authorization", testMembers.bearer("ROLE_USER")))
                .andExpect(status().isOk());
    }
}
