package web.mvc.controller;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;
import software.amazon.awssdk.core.SdkBytes;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.services.lambda.LambdaClient;
import software.amazon.awssdk.services.lambda.model.InvokeRequest;
import software.amazon.awssdk.services.lambda.model.InvokeResponse;
import web.mvc.support.TestMembers;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// 6단계: 관리자 AI 연결 확인
@SpringBootTest
@AutoConfigureMockMvc
class AdminAiApiTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private TestMembers testMembers;
    @MockBean private LambdaClient lambdaClient;

    @AfterEach
    void cleanUp() {
        testMembers.cleanUp();
    }

    @Test
    void 관리자만() throws Exception {
        mockMvc.perform(post("/admin/ai/ping").header("Authorization", testMembers.bearer("ROLE_USER"))).andExpect(status().isForbidden());
        mockMvc.perform(post("/admin/ai/ping")).andExpect(status().isUnauthorized());
    }

    @Test
    void 연결되면_모델_ID와_한도를_보여준다() throws Exception {
        given(lambdaClient.invoke(any(InvokeRequest.class))).willReturn(InvokeResponse.builder().statusCode(200)
                .payload(SdkBytes.fromUtf8String("{\"statusCode\":200,\"body\":\"{\\\"models\\\":{\\\"place_extract\\\":\\\"global.test-model\\\"}}\"}")).build());

        mockMvc.perform(post("/admin/ai/ping").header("Authorization", testMembers.bearer("ROLE_ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ok").value(true))
                .andExpect(jsonPath("$.functionName").value("lov3-ai-dev"))
                .andExpect(jsonPath("$.models.place_extract").value("global.test-model"))
                .andExpect(jsonPath("$.limits.PLACE_EXTRACT").value(50))
                .andExpect(jsonPath("$.limits.TOTAL").value(1000));
    }

    @Test
    void 연결이_안_되면_이유를_보여주고_오류로_끝나지_않는다() throws Exception {
        given(lambdaClient.invoke(any(InvokeRequest.class))).willThrow(SdkClientException.create("no credentials"));

        mockMvc.perform(post("/admin/ai/ping").header("Authorization", testMembers.bearer("ROLE_ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ok").value(false))
                .andExpect(jsonPath("$.message").value("FAILED"));
    }
}
