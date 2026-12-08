package web.mvc.advice;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import web.mvc.exception.BoardException;
import web.mvc.exception.PlaceException;
import web.mvc.support.TestMembers;
import web.mvc.service.BoardService;
import web.mvc.service.PlaceService;
import web.mvc.service.S3FileService;

import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// 모든 오류 응답이 {"error","message","method","uri"} 형식인지 확인
@SpringBootTest
@AutoConfigureMockMvc
class ErrorResponseTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TestMembers testMembers;

    @MockBean
    private BoardService boardService;

    @MockBean
    private PlaceService placeService;

    @MockBean
    private S3FileService s3FileService;

    @AfterEach
    void cleanUp() {
        testMembers.cleanUp();
    }

    // 실제 회원을 만들어 토큰 발급 (JWTFilter가 DB에서 회원을 확인함)
    private String bearer(long expiredMs) {
        return testMembers.bearer(testMembers.create("ROLE_USER"), expiredMs);
    }

    @Test
    void 도메인_예외는_예외의_상태코드와_메시지() throws Exception {
        given(boardService.getBoard(anyLong(), anyBoolean(), anyBoolean())).willThrow(new BoardException("글번호 없음"));

        mockMvc.perform(get("/boards/999").header("Authorization", bearer(60_000)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.message").value("글번호 없음"))
                .andExpect(jsonPath("$.method").value("GET"))
                .andExpect(jsonPath("$.uri").value("/boards/999"));
    }

    @Test
    void PlaceException은_넘겨받은_상태코드를_그대로_쓴다() throws Exception {
        given(placeService.getPlace(anyLong())).willThrow(new PlaceException("장소 없음", HttpStatus.NOT_FOUND));

        mockMvc.perform(get("/places/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("장소 없음"));
    }

    @Test
    void 비로그인으로_로그인_필요한_API를_부르면_401_형식() throws Exception {
        mockMvc.perform(get("/members/my"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.message").value("로그인이 필요합니다."))
                .andExpect(jsonPath("$.uri").value("/members/my"));
    }

    @Test
    void 망가진_토큰은_공개_API에서도_401() throws Exception {
        mockMvc.perform(get("/boards").header("Authorization", "Bearer not-a-jwt"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("UNAUTHORIZED"));
    }

    @Test
    void 빈_토큰도_401() throws Exception {
        mockMvc.perform(get("/boards").header("Authorization", "Bearer "))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("UNAUTHORIZED"));
    }

    @Test
    void 만료된_토큰은_401() throws Exception {
        mockMvc.perform(get("/members/my").header("Authorization", bearer(-1000L)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("UNAUTHORIZED"));
    }

    @Test
    void 잘못된_JSON은_400_형식() throws Exception {
        mockMvc.perform(post("/boards").header("Authorization", bearer(60_000L))
                        .contentType(MediaType.APPLICATION_JSON).content("{broken"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.message").value("요청 형식이 올바르지 않습니다."));
    }

    @Test
    void 없는_주소는_404_형식() throws Exception {
        mockMvc.perform(get("/no-such-path").header("Authorization", bearer(60_000L)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));
    }

    @Test
    void 예상하지_못한_예외는_500이고_내부_내용을_숨긴다() throws Exception {
        given(boardService.getBoard(anyLong(), anyBoolean(), anyBoolean())).willThrow(new IllegalStateException("DB 내부 정보"));

        mockMvc.perform(get("/boards/1").header("Authorization", bearer(60_000)))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.error").value("INTERNAL_SERVER_ERROR"))
                .andExpect(jsonPath("$.message").value("서버 오류가 발생했습니다."))
                .andExpect(content().string(not(containsString("DB 내부 정보"))));
    }

    @Test
    void multipart_한도_초과는_413과_이유() throws Exception {
        // 실제 한도 초과는 Tomcat이 던지지만, 여기서는 같은 예외로 응답 형식만 확인
        given(s3FileService.upload(any(), any())).willThrow(new MaxUploadSizeExceededException(12L * 1024 * 1024));

        mockMvc.perform(multipart("/upload/image").file(new MockMultipartFile("file", "a.png", "image/png", new byte[]{1}))
                        .header("Authorization", bearer(60_000L)))
                .andExpect(status().isPayloadTooLarge())
                .andExpect(jsonPath("$.error").value("PAYLOAD_TOO_LARGE"))
                .andExpect(jsonPath("$.message").value("파일은 10MB 이하만 올릴 수 있습니다."));
    }

    @Test
    void 로그인_실패도_같은_형식() throws Exception {
        mockMvc.perform(post("/login").contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("username", "no-such-user-for-test").param("password", "wrong"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.message").value("아이디 또는 비밀번호가 올바르지 않습니다."))
                .andExpect(jsonPath("$.uri").value("/login"));
    }
}
