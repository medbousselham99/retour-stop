package com.retourstop;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Authentication and authorization rules, against the seeded demo companies (DataInitializer). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthSecurityTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;

    private JsonNode login(String email, String password) throws Exception {
        String body = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(body);
    }

    @Test
    void loginReturnsAccessAndRefreshTokens() throws Exception {
        JsonNode res = login("ops@amana.ma", "password123");
        assertFalse(res.path("token").asText().isEmpty());
        assertFalse(res.path("refreshToken").asText().isEmpty());
    }

    @Test
    void wrongPasswordIsRejected() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"ops@amana.ma\",\"password\":\"wrong\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void protectedEndpointWithoutTokenReturns401() throws Exception {
        mvc.perform(get("/api/dashboard")).andExpect(status().isUnauthorized());
    }

    @Test
    void forgedTokenReturns401() throws Exception {
        mvc.perform(get("/api/dashboard").header("Authorization", "Bearer abc.def.ghi"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void accessTokenGrantsAccess() throws Exception {
        String token = login("ops@amana.ma", "password123").path("token").asText();
        mvc.perform(get("/api/dashboard").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }

    @Test
    void refreshTokenCannotBeUsedAsAccessToken() throws Exception {
        String refresh = login("ops@amana.ma", "password123").path("refreshToken").asText();
        mvc.perform(get("/api/dashboard").header("Authorization", "Bearer " + refresh))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void refreshRotatesTokensButRejectsAccessToken() throws Exception {
        JsonNode tokens = login("ops@amana.ma", "password123");
        mvc.perform(post("/api/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + tokens.path("refreshToken").asText() + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty());
        mvc.perform(post("/api/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + tokens.path("token").asText() + "\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void photoUploadIsLimitedToOwnerAndImages() throws Exception {
        String owner = login("ops@amana.ma", "password123").path("token").asText();
        String other = login("contact@livo.ma", "password123").path("token").asText();

        String created = mvc.perform(post("/api/reports").header("Authorization", "Bearer " + owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phone\":\"0611111111\",\"city\":\"Casablanca\",\"date\":\"2026-01-15\","
                                + "\"type\":\"Refus de réception\",\"value\":300}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long reportId = json.readTree(created).path("id").asLong();

        var image = new MockMultipartFile("photo", "proof.png", "image/png", new byte[]{1, 2, 3});
        var html = new MockMultipartFile("photo", "../../evil.html", "text/html", "<script>".getBytes());

        mvc.perform(multipart("/api/reports/" + reportId + "/photo").file(image)
                        .header("Authorization", "Bearer " + other))
                .andExpect(status().isBadRequest());
        mvc.perform(multipart("/api/reports/" + reportId + "/photo").file(html)
                        .header("Authorization", "Bearer " + owner))
                .andExpect(status().isBadRequest());
        mvc.perform(multipart("/api/reports/" + reportId + "/photo").file(image)
                        .header("Authorization", "Bearer " + owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.path").value(org.hamcrest.Matchers.endsWith(".png")));
    }
}
