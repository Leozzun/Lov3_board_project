package web.mvc.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import web.mvc.domain.TasteTag;
import web.mvc.repository.TasteTagRepository;
import web.mvc.support.TestMembers;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// 4-2: 관리자 취향 태그 관리 (추가·이름 변경·숨김·순서 변경, 로컬 MySQL)
@SpringBootTest
@AutoConfigureMockMvc
class TagAdminApiTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private TestMembers testMembers;
    @Autowired private TasteTagRepository tasteTagRepository;

    private final List<Long> created = new ArrayList<>();
    private List<TasteTag> originalOrder;

    @AfterEach
    void cleanUp() {
        if (originalOrder != null) {
            originalOrder.forEach(t -> tasteTagRepository.findById(t.getTagId()).ifPresent(saved -> {
                saved.setSortOrder(t.getSortOrder());
                tasteTagRepository.save(saved);
            }));
        }
        created.forEach(tasteTagRepository::deleteById);
        testMembers.cleanUp();
    }

    private String admin() {
        return testMembers.bearer("ROLE_ADMIN");
    }

    private JsonNode addTag(String name) throws Exception {
        String body = mockMvc.perform(post("/admin/tags").header("Authorization", admin())
                        .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(Map.of("name", name))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        JsonNode tag = objectMapper.readTree(body);
        created.add(tag.get("tagId").asLong());
        return tag;
    }

    private List<String> publicNames() throws Exception {
        JsonNode tags = objectMapper.readTree(mockMvc.perform(get("/tags")).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
        List<String> names = new ArrayList<>();
        tags.forEach(t -> names.add(t.get("name").asText()));
        return names;
    }

    @Test
    void 관리자만_관리할_수_있다() throws Exception {
        String user = testMembers.bearer("ROLE_USER");
        mockMvc.perform(get("/admin/tags").header("Authorization", user)).andExpect(status().isForbidden());
        mockMvc.perform(post("/admin/tags").header("Authorization", user)
                .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"x\"}")).andExpect(status().isForbidden());
        mockMvc.perform(patch("/admin/tags/1").header("Authorization", user)
                .contentType(MediaType.APPLICATION_JSON).content("{\"active\":false}")).andExpect(status().isForbidden());
        mockMvc.perform(put("/admin/tags/order").header("Authorization", user)
                .contentType(MediaType.APPLICATION_JSON).content("{\"tagIds\":[]}")).andExpect(status().isForbidden());
        mockMvc.perform(get("/admin/tags")).andExpect(status().isUnauthorized());
    }

    @Test
    void 추가하면_맨_뒤에_보이는_상태로_들어가고_중복_이름은_거부() throws Exception {
        JsonNode tag = addTag("it캠핑");

        assertThat(tag.get("active").asBoolean()).isTrue();
        List<String> names = publicNames();
        assertThat(names.get(names.size() - 1)).isEqualTo("it캠핑");

        mockMvc.perform(post("/admin/tags").header("Authorization", admin())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\" it캠핑 \"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("이미 있는 태그예요."));
        mockMvc.perform(post("/admin/tags").header("Authorization", admin())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"" + "가".repeat(11) + "\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void 이름_변경과_숨김_다시_보이기() throws Exception {
        long id = addTag("it피크닉").get("tagId").asLong();

        mockMvc.perform(patch("/admin/tags/" + id).header("Authorization", admin())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"it소풍\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("it소풍")).andExpect(jsonPath("$.active").value(true));

        mockMvc.perform(patch("/admin/tags/" + id).header("Authorization", admin())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"active\":false}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("it소풍")).andExpect(jsonPath("$.active").value(false));
        assertThat(publicNames()).doesNotContain("it소풍");
        mockMvc.perform(get("/admin/tags").header("Authorization", admin()))
                .andExpect(jsonPath("$[?(@.name == 'it소풍')].active").value(false));

        mockMvc.perform(patch("/admin/tags/" + id).header("Authorization", admin())
                .contentType(MediaType.APPLICATION_JSON).content("{\"active\":true}")).andExpect(status().isOk());
        assertThat(publicNames()).contains("it소풍");

        mockMvc.perform(patch("/admin/tags/" + id).header("Authorization", admin())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"카페\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("이미 있는 태그예요."));
        mockMvc.perform(patch("/admin/tags/99999999").header("Authorization", admin())
                .contentType(MediaType.APPLICATION_JSON).content("{\"active\":false}")).andExpect(status().isNotFound());
    }

    @Test
    void 순서는_전체_태그를_한_번씩_보내야_바뀐다() throws Exception {
        originalOrder = tasteTagRepository.findAllByOrderBySortOrderAsc().stream().map(t -> {
            TasteTag copy = new TasteTag();
            copy.setTagId(t.getTagId());
            copy.setSortOrder(t.getSortOrder());
            return copy;
        }).toList();
        List<Long> ids = new ArrayList<>(originalOrder.stream().map(TasteTag::getTagId).toList());
        Collections.reverse(ids);

        mockMvc.perform(put("/admin/tags/order").header("Authorization", admin())
                        .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(Map.of("tagIds", ids))))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].tagId").value(ids.get(0)));
        assertThat(publicNames().get(0)).isEqualTo(tasteTagRepository.findById(ids.get(0)).orElseThrow().getName());

        mockMvc.perform(put("/admin/tags/order").header("Authorization", admin())
                        .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(Map.of("tagIds", ids.subList(0, 3)))))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("전체 태그를 한 번씩 보내 주세요."));
    }
}
