package web.mvc.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import web.mvc.domain.Board;
import web.mvc.domain.Member;
import web.mvc.domain.Place;
import web.mvc.repository.BoardRepository;
import web.mvc.repository.MemberContactRepository;
import web.mvc.repository.PlaceRepository;
import web.mvc.support.TestMembers;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// 4-3: 내 연락처 (형식 검사, 소문자 저장, 공개할 연락처, 암호화 저장, 본인만 조회, 탈퇴 시 삭제)
@SpringBootTest
@AutoConfigureMockMvc
class ContactApiTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private TestMembers testMembers;
    @Autowired private MemberContactRepository memberContactRepository;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private PlaceRepository placeRepository;
    @Autowired private BoardRepository boardRepository;

    private Board board;
    private Place place;

    @AfterEach
    void cleanUp() {
        if (board != null) boardRepository.deleteById(board.getBoardId());
        if (place != null) placeRepository.deleteById(place.getPlaceId());
        testMembers.cleanUp();
    }

    private ResultActions save(String bearer, String kakaoId, String instagramId, String revealType) throws Exception {
        Map<String, Object> body = new HashMap<>();
        if (kakaoId != null) body.put("kakaoId", kakaoId);
        if (instagramId != null) body.put("instagramId", instagramId);
        if (revealType != null) body.put("revealType", revealType);
        return mockMvc.perform(put("/members/my/contact").header("Authorization", bearer)
                .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body)));
    }

    @Test
    void 로그인해야_볼_수_있다() throws Exception {
        mockMvc.perform(get("/members/my/contact")).andExpect(status().isUnauthorized());
    }

    @Test
    void 하나만_입력하면_그쪽이_공개_연락처_대소문자는_소문자로() throws Exception {
        String bearer = testMembers.bearer(testMembers.create("ROLE_USER"));

        mockMvc.perform(get("/members/my/contact").header("Authorization", bearer))
                .andExpect(status().isOk()).andExpect(jsonPath("$.kakaoId").doesNotExist());

        save(bearer, " Lov3.Kakao ", null, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.kakaoId").value("lov3.kakao"))
                .andExpect(jsonPath("$.revealType").value("KAKAO"));
    }

    @Test
    void 인스타는_골뱅이를_떼고_소문자로_저장() throws Exception {
        String bearer = testMembers.bearer(testMembers.create("ROLE_USER"));

        save(bearer, null, "@My_Insta.22", null).andExpect(status().isOk())
                .andExpect(jsonPath("$.instagramId").value("my_insta.22"))
                .andExpect(jsonPath("$.revealType").value("INSTAGRAM"));
    }

    @Test
    void 둘_다_있으면_공개할_연락처를_골라야_하고_보낸_항목만_바뀐다() throws Exception {
        String bearer = testMembers.bearer(testMembers.create("ROLE_USER"));
        save(bearer, "kakao01", null, null).andExpect(status().isOk());

        save(bearer, null, "insta01", null).andExpect(status().isOk())
                .andExpect(jsonPath("$.revealType").value("KAKAO"));   // 기존 선택 유지

        save(bearer, null, null, "INSTAGRAM").andExpect(status().isOk())
                .andExpect(jsonPath("$.kakaoId").value("kakao01"))
                .andExpect(jsonPath("$.instagramId").value("insta01"))
                .andExpect(jsonPath("$.revealType").value("INSTAGRAM"));

        // 공개 연락처로 고른 쪽을 지우면 남은 쪽으로
        save(bearer, null, "", null).andExpect(status().isOk())
                .andExpect(jsonPath("$.instagramId").doesNotExist())
                .andExpect(jsonPath("$.revealType").value("KAKAO"));

        // 모두 지우면 행 삭제
        save(bearer, "", null, null).andExpect(status().isOk()).andExpect(jsonPath("$.revealType").doesNotExist());
        mockMvc.perform(get("/members/my/contact").header("Authorization", bearer)).andExpect(jsonPath("$.kakaoId").doesNotExist());
    }

    @Test
    void 처음부터_둘_다_보내면_공개할_연락처가_필요하다() throws Exception {
        String bearer = testMembers.bearer(testMembers.create("ROLE_USER"));

        save(bearer, "kakao01", "insta01", null).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("카카오톡과 인스타그램 중 공개할 연락처를 골라 주세요."));
        save(bearer, "kakao01", null, "INSTAGRAM").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("입력하지 않은 연락처는 공개할 연락처로 고를 수 없어요."));
        save(bearer, "kakao01", "insta01", "PHONE").andExpect(status().isBadRequest());
        save(bearer, "kakao01", "insta01", "INSTAGRAM").andExpect(status().isOk());
    }

    @Test
    void 형식이_틀리면_거부하고_메시지에_입력값을_넣지_않는다() throws Exception {
        String bearer = testMembers.bearer(testMembers.create("ROLE_USER"));

        for (String bad : new String[]{"abc", "a".repeat(21), "카카오아이디", "has space", "bad!id"}) {
            String body = save(bearer, bad, null, null).andExpect(status().isBadRequest())
                    .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
            assertThat(body).contains("카카오톡 ID는").doesNotContain(bad);
        }
        for (String bad : new String[]{".start", "end.", "two..dots", "a".repeat(31), "bad-dash", "@"}) {
            if (bad.equals("@")) {
                save(bearer, null, bad, null).andExpect(status().isOk());   // @만 보내면 빈 값 = 지움
                continue;
            }
            save(bearer, null, bad, null).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message").value("인스타그램 ID는 영문, 숫자, . _ 로 1~30자여야 하고, 마침표로 시작·끝나거나 연속될 수 없어요."));
        }
        // 연락처 칸에는 ContactPatternChecker를 적용하지 않음
        save(bearer, "010-1234-5678", null, null).andExpect(status().isOk());
    }

    @Test
    void DB에는_암호문으로_저장된다() throws Exception {
        Member me = testMembers.create("ROLE_USER");
        save(testMembers.bearer(me), "plainkakao", "plaininsta", "KAKAO").andExpect(status().isOk());

        Map<String, Object> row = jdbcTemplate.queryForMap(
                "SELECT kakao_id, instagram_id, reveal_type FROM member_contact WHERE member_no = ?", me.getMemberNo());
        assertThat((String) row.get("kakao_id")).startsWith("v1:").doesNotContain("plainkakao");
        assertThat((String) row.get("instagram_id")).startsWith("v1:").doesNotContain("plaininsta");
        assertThat(row.get("reveal_type")).isEqualTo("KAKAO");
    }

    @Test
    void 내_정보_관리자_목록_게시글_응답에는_연락처가_없다() throws Exception {
        Member me = testMembers.create("ROLE_USER");
        String bearer = testMembers.bearer(me);
        save(bearer, "secretkakao", "secretinsta", "KAKAO").andExpect(status().isOk());
        place = new Place();
        place.setPlaceName("테스트장소");
        place = placeRepository.save(place);
        board = new Board();
        board.setTitle("t");
        board.setContent("c");
        board.setMember(me);
        board.setPlace(place);
        board = boardRepository.save(board);

        for (String body : new String[]{
                mockMvc.perform(get("/members/my").header("Authorization", bearer)).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8),
                mockMvc.perform(get("/admin/members").header("Authorization", testMembers.bearer("ROLE_ADMIN"))).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8),
                mockMvc.perform(get("/boards/" + board.getBoardId()).header("Authorization", testMembers.bearer("ROLE_USER"))).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8)}) {
            assertThat(body).doesNotContain("secretkakao", "secretinsta", "kakaoId", "instagramId");
        }
    }

    @Test
    void 탈퇴하면_연락처를_지운다() throws Exception {
        Member me = testMembers.create("ROLE_USER", LocalDate.of(2000, 1, 1), passwordEncoder.encode("abcd1234"));
        String bearer = testMembers.bearer(me);
        save(bearer, "kakao01", null, null).andExpect(status().isOk());

        mockMvc.perform(post("/members/my/withdraw").header("Authorization", bearer)
                .contentType(MediaType.APPLICATION_JSON).content("{\"pwd\":\"abcd1234\"}")).andExpect(status().isNoContent());

        assertThat(memberContactRepository.findById(me.getMemberNo())).isEmpty();
    }
}
