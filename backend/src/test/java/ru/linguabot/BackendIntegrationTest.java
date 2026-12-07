package ru.linguabot;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import java.util.Map;
import java.util.List;
import ru.linguabot.dto.AiDto;
import ru.linguabot.service.AiClient;
import ru.linguabot.error.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class BackendIntegrationTest {
    @Container static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16");
    @DynamicPropertySource static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }
    @MockitoBean AiClient ai;
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate db;
    private static final String API = "/api/v1";
    private static final String PASSWORD = "demo-pass-123";

    @BeforeEach void reset() {
        if (!Boolean.TRUE.equals(db.queryForObject("SELECT to_regclass('users') IS NOT NULL", Boolean.class))) {
            new ResourceDatabasePopulator(new ClassPathResource("migrations/001_init.sql"),
                new ClassPathResource("migrations/002_auth_and_topics.sql"),
                new ClassPathResource("migrations/003_vocabulary.sql")).execute(db.getDataSource());
        }
        db.update("DELETE FROM users");
    }

    private ResultActions register(String login) throws Exception {
        return mvc.perform(post(API + "/auth/register").contentType("application/json")
            .content(json.writeValueAsString(Map.of("login", login, "password", PASSWORD))));
    }
    private String login(String login) throws Exception {
        var result = mvc.perform(post(API + "/auth/login").contentType("application/json")
            .content(json.writeValueAsString(Map.of("login", login, "password", PASSWORD))))
            .andExpect(status().isOk()).andExpect(jsonPath("$.token_type").value("Bearer"))
            .andReturn();
        return "Bearer " + json.readTree(result.getResponse().getContentAsString()).get("access_token").asText();
    }
    private long createProfile(String auth, String language) throws Exception {
        var result = mvc.perform(post(API + "/profiles").header("Authorization", auth).contentType("application/json")
            .content(json.writeValueAsString(Map.of("language", language))))
            .andExpect(status().isCreated()).andExpect(jsonPath("$.language").value(language))
            .andExpect(jsonPath("$.level").value("A1")).andExpect(jsonPath("$.provisional").value(true)).andReturn();
        return json.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }
    @Test void registrationLoginAndExpiry() throws Exception {
        mvc.perform(get(API + "/health")).andExpect(status().isOk());
        mvc.perform(get(API + "/profiles")).andExpect(status().isUnauthorized());
        register("student1").andExpect(status().isCreated()).andExpect(jsonPath("$.user_id").isNumber());
        register("student1").andExpect(status().isConflict());
        mvc.perform(post(API + "/auth/login").contentType("application/json")
            .content("{\"login\":\"student1\",\"password\":\"wrong-password\"}"))
            .andExpect(status().isUnauthorized());
        String passwordHash = db.queryForObject("SELECT password_hash FROM users WHERE login='student1'", String.class);
        assertNotNull(passwordHash);
        assertNotEquals(PASSWORD, passwordHash);
        String auth = login("student1");
        String tokenHash = db.queryForObject("SELECT token_hash FROM access_tokens", String.class);
        assertNotEquals(auth.substring(7), tokenHash);
        mvc.perform(get(API + "/profiles").header("Authorization",auth)).andExpect(status().isOk());
        db.update("UPDATE access_tokens SET created_at=now()-interval '2 days', expires_at=now()-interval '1 day'");
        mvc.perform(get(API + "/profiles").header("Authorization",auth)).andExpect(status().isUnauthorized());
    }
    @Test void profilesAreSeparateAndProgressInitialized() throws Exception {
        register("student1").andExpect(status().isCreated());
        register("student2").andExpect(status().isCreated());
        String first = login("student1"), second = login("student2");
        long en = createProfile(first,"en"), de = createProfile(first,"de");
        assertNotEquals(en,de);
        assertEquals(2L, db.queryForObject("SELECT count(*) FROM progress", Long.class).longValue());
        mvc.perform(post(API + "/profiles").header("Authorization",first).contentType("application/json")
            .content("{\"language\":\"en\"}")).andExpect(status().isConflict());
        mvc.perform(post(API + "/profiles").header("Authorization",first).contentType("application/json")
            .content("{\"language\":\"fr\"}")).andExpect(status().isBadRequest());
        mvc.perform(get(API + "/profiles").header("Authorization",first)).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2));
        mvc.perform(get(API + "/profiles").header("Authorization",second)).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
    }
    @Test void sessionsCheckOwnershipAndTopicLanguage() throws Exception {
        register("student1").andExpect(status().isCreated());
        register("student2").andExpect(status().isCreated());
        String first = login("student1"), second = login("student2");
        long profile = createProfile(first,"en");
        mvc.perform(get(API + "/topics?language=en").header("Authorization", first))
            .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(3));
        Long wrongTopic = db.queryForObject("SELECT min(id) FROM topics WHERE language='de'", Long.class);
        String path = API + "/profiles/" + profile + "/sessions";
        mvc.perform(post(path).header("Authorization",second).contentType("application/json").content("{}"))
            .andExpect(status().isNotFound());
        mvc.perform(post(path).header("Authorization",first).contentType("application/json")
            .content(json.writeValueAsString(Map.of("topic_id",wrongTopic)))).andExpect(status().isBadRequest());
        var result = mvc.perform(post(path).header("Authorization",first).contentType("application/json").content("{}"))
            .andExpect(status().isCreated()).andReturn();
        long session = json.readTree(result.getResponse().getContentAsString()).get("session_id").asLong();
        String close = API + "/sessions/" + session + "/close";
        mvc.perform(post(close).header("Authorization",second)).andExpect(status().isNotFound());
        mvc.perform(post(close).header("Authorization",first)).andExpect(status().isNoContent());
        mvc.perform(post(close).header("Authorization",first)).andExpect(status().isNoContent());
        assertTrue(Boolean.TRUE.equals(db.queryForObject("SELECT ended_at IS NOT NULL FROM dialogue_sessions WHERE id=?", Boolean.class,session)));
    }
    @Test void assessmentAndDialoguePersistAndRetrySafely() throws Exception {
        register("student1").andExpect(status().isCreated());
        register("student2").andExpect(status().isCreated());
        String auth=login("student1"), other=login("student2");
        long profile=createProfile(auth,"en");
        when(ai.assess(eq("en"),anyList())).thenReturn(new AiDto.Assessment("A2",true,Map.of("tokens",9)));
        mvc.perform(post(API+"/profiles/"+profile+"/assessment").header("Authorization",auth).contentType("application/json")
            .content("{\"samples\":[\"I am here.\",\"I like tea.\",\"We are friends.\"]}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.level").value("A2"));
        assertEquals("A2",db.queryForObject("SELECT level FROM learning_profiles WHERE id=?",String.class,profile));
        var created=mvc.perform(post(API+"/profiles/"+profile+"/sessions").header("Authorization",auth).contentType("application/json").content("{}"))
            .andExpect(status().isCreated()).andReturn();
        long id=json.readTree(created.getResponse().getContentAsString()).get("session_id").asLong();
        String path=API+"/sessions/"+id+"/messages";
        String request=json.writeValueAsString(Map.of("request_id","a07dff2d-2f4d-4c8f-aad9-df04d309c984","text","I go yesterday."));
        when(ai.tutor(any())).thenThrow(new ApiException(HttpStatus.SERVICE_UNAVAILABLE,"AI_UNAVAILABLE","Unavailable"));
        mvc.perform(post(path).header("Authorization",auth).contentType("application/json").content(request))
            .andExpect(status().isServiceUnavailable()).andExpect(jsonPath("$.retryable").value(true));
        assertEquals(0L,db.queryForObject("SELECT count(*) FROM messages",Long.class).longValue());
        doReturn(new AiDto.TutorReply("Where did you go?",List.of(new AiDto.Correction("past","I go yesterday.","I went yesterday.","Past Simple")),List.of())).when(ai).tutor(any());
        mvc.perform(post(path).header("Authorization",other).contentType("application/json").content(request)).andExpect(status().isNotFound());
        for(int i=0;i<2;i++)mvc.perform(post(path).header("Authorization",auth).contentType("application/json").content(request))
            .andExpect(status().isOk()).andExpect(jsonPath("$.reply").value("Where did you go?"));
        verify(ai,times(2)).tutor(any());
        assertEquals(2L,db.queryForObject("SELECT count(*) FROM messages",Long.class).longValue());
        assertEquals(1,db.queryForObject("SELECT count FROM mistakes WHERE profile_id=?",Integer.class,profile));
        mvc.perform(post(path).header("Authorization",auth).contentType("application/json").content(request.replace("I go yesterday.","Different text"))).andExpect(status().isConflict());
        mvc.perform(get(path).header("Authorization",auth)).andExpect(status().isOk()).andExpect(jsonPath("$.messages.length()").value(2));
        mvc.perform(get(path).header("Authorization",other)).andExpect(status().isNotFound());
    }
}
