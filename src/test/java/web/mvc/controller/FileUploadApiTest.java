package web.mvc.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import web.mvc.domain.Member;
import web.mvc.jwt.JWTUtil;
import web.mvc.service.S3FileService;

import static org.mockito.ArgumentMatchers.any;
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
    private JWTUtil jwtUtil;

    @MockBean
    private S3FileService s3FileService;

    private final MockMultipartFile file = new MockMultipartFile("file", "a.jpg", "image/jpeg", new byte[]{1, 2, 3});

    private String bearer(String role) {
        Member member = new Member();
        member.setMemberNo(1L);
        member.setId("tester");
        member.setName("테스터");
        return "Bearer " + jwtUtil.createJwt(member, role, 60_000L);
    }

    @Test
    void 프로필_사진은_로그인_사용자가_profile_폴더로_올린다() throws Exception {
        given(s3FileService.upload(any(), eq("profile"))).willReturn("profile/k.jpg");
        given(s3FileService.getUrl("profile/k.jpg")).willReturn("https://signed/k.jpg");

        mockMvc.perform(multipart("/upload/image").file(file).header("Authorization", bearer("ROLE_USER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.imageKey").value("profile/k.jpg"))
                .andExpect(jsonPath("$.imageUrl").value("https://signed/k.jpg"));
    }

    @Test
    void 비로그인은_업로드_불가() throws Exception {
        mockMvc.perform(multipart("/upload/image").file(file))
                .andExpect(status().isUnauthorized());
        verify(s3FileService, never()).upload(any(), any());
    }

    @Test
    void 장소_사진_업로드는_관리자만_place_폴더로() throws Exception {
        mockMvc.perform(multipart("/admin/upload/image").file(file).header("Authorization", bearer("ROLE_USER")))
                .andExpect(status().isForbidden());

        given(s3FileService.upload(any(), eq("place"))).willReturn("place/k.jpg");
        given(s3FileService.getUrl("place/k.jpg")).willReturn("https://signed/k.jpg");
        mockMvc.perform(multipart("/admin/upload/image").file(file).header("Authorization", bearer("ROLE_ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.imageKey").value("place/k.jpg"));
    }
}
