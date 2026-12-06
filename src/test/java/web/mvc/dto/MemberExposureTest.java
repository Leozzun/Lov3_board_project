package web.mvc.dto;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.Test;
import web.mvc.domain.Board;
import web.mvc.domain.DateRequest;
import web.mvc.domain.Member;
import web.mvc.domain.Place;
import web.mvc.dto.board.BoardResDto;
import web.mvc.dto.dateRequest.DateRequestResDto;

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
        member.setProfileImg("profile/key.jpg");
        member.setGender("MALE");
        member.setAge(25);
        member.setIntroduce("자기소개");
        return member;
    }

    private Board board(Member writer) {
        Place place = new Place();
        place.setPlaceId(1L);
        place.setPlaceName("석촌호수");

        Board board = new Board();
        board.setBoardId(1L);
        board.setTitle("제목");
        board.setContent("내용");
        board.setMember(writer);
        board.setPlace(place);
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
        JsonNode json = objectMapper.valueToTree(new BoardResDto(board(member(1L)), false, java.util.List.of(), null));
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
                java.util.List.of("https://signed/profile.jpg", "https://signed/second.jpg"), null));
        JsonNode writer = json.get("member");

        assertNoPrivateFields(writer);
        assertThat(writer.get("profileImg").asText()).isEqualTo("https://signed/profile.jpg");   // 대표 사진 = 첫 번째
        assertThat(writer.get("photos").size()).isEqualTo(2);
        assertThat(writer.get("introduce").asText()).isEqualTo("자기소개");
    }

    @Test
    void 데이트_신청_응답의_보낸사람_받는사람에도_이메일과_로그인ID가_없다() throws Exception {
        DateRequest request = new DateRequest();
        request.setRequestId(1L);
        request.setMessage("신청합니다");
        request.setBoard(board(member(1L)));
        request.setSender(member(2L));

        JsonNode json = objectMapper.valueToTree(new DateRequestResDto(request,
                java.util.List.of("https://signed/a.jpg"), java.util.List.of("https://signed/b.jpg")));

        assertNoPrivateFields(json.get("sender"));
        assertNoPrivateFields(json.get("receiver"));
        assertThat(json.get("sender").get("introduce").asText()).isEqualTo("자기소개");
    }
}
