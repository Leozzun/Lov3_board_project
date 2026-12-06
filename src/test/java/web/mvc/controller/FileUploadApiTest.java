package web.mvc.controller;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import web.mvc.support.TestMembers;
import web.mvc.service.S3FileService;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// 업로드 API: 권한과 응답 형식 (S3는 Mock)
@SpringBootTest
@AutoConfigureMockMvc
class FileUploadApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TestMembers testMembers;

    @MockBean
    private S3FileService s3FileService;

    private final MockMultipartFile file = new MockMultipartFile("file", "a.jpg", "image/jpeg", new byte[]{1, 2, 3});

    @AfterEach
    void cleanUp() {
        testMembers.cleanUp();
    }

    // 실제 회원을 만들어 토큰 발급 (JWTFilter가 DB에서 회원을 확인함)
    private String bearer(String role) {
        return testMembers.bearer(role);
    }

    @Test
    void 프로필_사진은_로그인_사용자의_임시_경로로_올린다() throws Exception {
        given(s3FileService.tempDir(anyLong())).willReturn("tmp/9");
        given(s3FileService.upload(any(), eq("tmp/9"))).willReturn("tmp/9/k.jpg");
        given(s3FileService.getUrl("tmp/9/k.jpg")).willReturn("https://signed/k.jpg");

        mockMvc.perform(multipart("/upload/image").file(file).header("Authorization", bearer("ROLE_USER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.imageKey").value("tmp/9/k.jpg"))
                .andExpect(jsonPath("$.imageUrl").value("https://signed/k.jpg"));
    }

    @Test
    void 비로그인은_업로드_불가() throws Exception {
        mockMvc.perform(multipart("/upload/image").file(file))
                .andExpect(status().isUnauthorized());
        verify(s3FileService, never()).upload(any(), any());
    }

    @Test
    void 장소_사진_업로드는_관리자만_내_임시_경로로() throws Exception {
        mockMvc.perform(multipart("/admin/upload/image").file(file).header("Authorization", bearer("ROLE_USER")))
                .andExpect(status().isForbidden());

        given(s3FileService.tempDir(anyLong())).willReturn("tmp/9");
        given(s3FileService.upload(any(), eq("tmp/9"))).willReturn("tmp/9/k.jpg");
        given(s3FileService.getUrl("tmp/9/k.jpg")).willReturn("https://signed/k.jpg");
        mockMvc.perform(multipart("/admin/upload/image").file(file).header("Authorization", bearer("ROLE_ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.imageKey").value("tmp/9/k.jpg"));
    }
}
