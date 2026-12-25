package com.example.library;

import com.example.library.dto.RegisterRequest;
import com.example.library.logging.LogSafe;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestConstructor;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@ExtendWith(OutputCaptureExtension.class)
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL)
class LoggingTest {

    private static final String PASSWORD = "S3cret-Passw0rd";
    private static final String WRONG_PASSWORD = "Wr0ng-Passw0rd";

    private final MockMvc mockMvc;

    LoggingTest(MockMvc mockMvc) {
        this.mockMvc = mockMvc;
    }

    @Test
    @WithMockUser
    void crudOperationsAreLogged(CapturedOutput output) throws Exception {
        String body = mockMvc.perform(post("/api/categories").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Logged category\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        int id = JsonPath.read(body, "$.id");
        mockMvc.perform(delete("/api/categories/{id}", id)).andExpect(status().isNoContent());

        assertThat(output).contains("Category created: id=" + id, "Category deleted: id=" + id);
    }

    @Test
    void securityEventsAreLoggedWithoutCredentials(CapturedOutput output) throws Exception {
        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"loguser\",\"password\":\"" + PASSWORD + "\"}")).andExpect(status().isCreated());
        mockMvc.perform(get("/api/profile").with(httpBasic("loguser", PASSWORD))).andExpect(status().isOk());
        mockMvc.perform(get("/api/profile").with(httpBasic("loguser", WRONG_PASSWORD)))
                .andExpect(status().isUnauthorized());
        // The password typed into the username field, and a password rejected by validation
        mockMvc.perform(get("/api/profile").with(httpBasic(PASSWORD, "x"))).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"other\",\"password\":\"pw-7chr\u10d0" + "x".repeat(60) + "\"}"))
                .andExpect(status().isBadRequest());

        assertThat(output).contains("User registered: user=loguser", "Login succeeded: user=loguser",
                "Login failed: user=lo***", "GET /api/profile -> 401: error.unauthorized",
                "POST /api/auth/register -> 400: error.validation, fields=[password]");
        assertThat(output).doesNotContain(PASSWORD, WRONG_PASSWORD, "pw-7chr", "$2a$", "Basic ",
                base64("loguser:" + PASSWORD), base64("loguser:" + WRONG_PASSWORD));
    }

    @Test
    void exceptionsAreLoggedByKey(CapturedOutput output) throws Exception {
        mockMvc.perform(get("/api/books/999999")).andExpect(status().isNotFound());

        assertThat(output).contains("GET /api/books/999999 -> 404: error.book.notFound");
    }

    @Test
    void userInputCannotForgeLogLines() {
        assertThat(LogSafe.clean("a\r\nERROR fake\u0085\u2028b")).isEqualTo("a__ERROR fake__b");
        assertThat(LogSafe.clean(null)).isEqualTo("-");
        assertThat(LogSafe.clean("x".repeat(500))).hasSize(103);
        assertThat(LogSafe.mask("a\nbc")).isEqualTo("a_***");
        assertThat(LogSafe.mask("ab")).isEqualTo("***");
        assertThat(new RegisterRequest("user", PASSWORD).toString()).doesNotContain(PASSWORD);
    }

    private static String base64(String value) {
        return Base64.getEncoder().encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }
}
