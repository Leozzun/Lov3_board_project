package web.mvc.dto;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.Test;
import web.mvc.domain.Board;
import web.mvc.domain.Member;
import web.mvc.dto.board.BoardResDto;

import static org.assertj.core.api.Assertions.assertThat;

// 다른 회원에게 나가는 응답에 이메일, 로그인 ID 등이 들어가지 않는지 확인 (DB 없이 JSON 변환만 검사)
class MemberExposureTest {

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    private Member member(Long memberNo) {
        Member member = new Member();
        member.setMemberNo(memberNo);
        member.setId("login" + memberNo);
        member.setPwd("encoded-password");
        member.setName("홍길동" + memberNo);
        member.setEmail("user" + memberNo + "@example.com");
        member.setRole("ROLE_USER");
        member.setGender("MALE");
        member.setIntroduce("자기소개");
        return member;
    }

    private Board board(Member writer) {
        Board board = new Board();
        board.setBoardId(1L);
        board.setTitle("제목");
        board.setContent("내용");
        board.setMember(writer);
        return board;
    }

    private void assertNoPrivateFields(JsonNode memberJson) {
        assertThat(memberJson.has("email")).isFalse();
        assertThat(memberJson.has("profileImgKey")).isFalse();
        assertThat(memberJson.has("id")).isFalse();
        assertThat(memberJson.has("pwd")).isFalse();
        assertThat(memberJson.has("role")).isFalse();
    }

    @Test
    void 비로그인_게시글_응답에는_공개_프로필만_나간다() throws Exception {
        JsonNode json = objectMapper.valueToTree(new BoardResDto(board(member(1L)), false, java.util.List.of(), null, false));
        JsonNode writer = json.get("member");

        assertNoPrivateFields(writer);
        assertThat(writer.has("profileImg")).isFalse();
        assertThat(writer.has("photos")).isFalse();
        assertThat(writer.has("introduce")).isFalse();
        assertThat(writer.get("name").asText()).isEqualTo("홍길동1");
        assertThat(writer.get("memberNo").asLong()).isEqualTo(1L);
    }

    @Test
    void 로그인_게시글_응답에는_사진과_자기소개가_추가된다() throws Exception {
        JsonNode json = objectMapper.valueToTree(new BoardResDto(board(member(1L)), true,
                java.util.List.of("https://signed/profile.jpg", "https://signed/second.jpg"), null, false));
        JsonNode writer = json.get("member");

        assertNoPrivateFields(writer);
        assertThat(writer.get("profileImg").asText()).isEqualTo("https://signed/profile.jpg");   // 대표 사진 = 첫 번째
        assertThat(writer.get("photos").size()).isEqualTo(2);
        assertThat(writer.get("introduce").asText()).isEqualTo("자기소개");
    }

    @Test
    void 익명_게시글_응답에는_작성자_정보가_없다() throws Exception {
        web.mvc.domain.Board board = board(member(1L));
        board.setAnonymous(true);
        JsonNode json = objectMapper.valueToTree(new BoardResDto(board, true, java.util.List.of(), 2L, false));
        assertThat(json.get("member").isNull()).isTrue();
        assertThat(json.get("anonymous").asBoolean()).isTrue();
        assertThat(json.get("mine").asBoolean()).isFalse();
        assertThat(json.toString()).doesNotContain("홍길동1");
    }
}
