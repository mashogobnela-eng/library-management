package com.example.library;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestConstructor;
import org.springframework.test.web.servlet.MockMvc;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Properties;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL)
class LocalizationTest {

    private static final String NOT_FOUND_KA = "წიგნი ვერ მოიძებნა, id: 999999";
    private static final String NOT_FOUND_EN = "Book not found with id 999999";

    private final MockMvc mockMvc;

    LocalizationTest(MockMvc mockMvc) {
        this.mockMvc = mockMvc;
    }

    @Test
    void georgianIsTheDefault() throws Exception {
        mockMvc.perform(get("/api/books/999999"))
                .andExpect(status().isNotFound())
                .andExpect(header().string("Content-Language", "ka"))
                .andExpect(jsonPath("$.error").value("ვერ მოიძებნა"))
                .andExpect(jsonPath("$.message").value(NOT_FOUND_KA));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "en                 | en",
            "en-US,en;q=0.9     | en",
            "ka                 | ka",
            "ka-GE              | ka",
            "de,en;q=0.5        | en",
            "de                 | ka"})
    void acceptLanguageHeaderSelectsTheLanguage(String acceptLanguage, String expected) throws Exception {
        mockMvc.perform(get("/api/books/999999").header("Accept-Language", acceptLanguage))
                .andExpect(header().string("Content-Language", expected))
                .andExpect(jsonPath("$.message").value(expected.equals("en") ? NOT_FOUND_EN : NOT_FOUND_KA));
    }

    @Test
    void langParameterOverridesTheHeader() throws Exception {
        mockMvc.perform(get("/api/books/999999").queryParam("lang", "en").header("Accept-Language", "ka"))
                .andExpect(jsonPath("$.message").value(NOT_FOUND_EN))
                .andExpect(cookie().doesNotExist("lang"));
        mockMvc.perform(get("/api/books/999999").queryParam("lang", "xx").header("Accept-Language", "en"))
                .andExpect(jsonPath("$.message").value(NOT_FOUND_EN));
    }

    @Test
    void validationMessagesAreLocalized() throws Exception {
        String longName = "x".repeat(51);
        String body = """
                {"username":"%s","password":"short"}
                """.formatted(longName);
        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("მონაცემებმა შემოწმება ვერ გაიარა"))
                .andExpect(jsonPath("$.fieldErrors.username")
                        .value("მომხმარებლის სახელი უნდა შეიცავდეს 3-დან 50-მდე სიმბოლოს"))
                .andExpect(jsonPath("$.fieldErrors.password").value("პაროლი უნდა შეიცავდეს 8-დან 64-მდე სიმბოლოს"));
        mockMvc.perform(post("/api/auth/register").header("Accept-Language", "en")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.fieldErrors.password").value("Password must be between 8 and 64 characters"));
    }

    @Test
    void requestParameterErrorsAreLocalized() throws Exception {
        mockMvc.perform(get("/api/books").param("size", "0"))
                .andExpect(jsonPath("$.fieldErrors.size").value("უნდა იყოს 1 ან მეტი"));
        mockMvc.perform(get("/api/books").param("size", "0").header("Accept-Language", "en"))
                .andExpect(jsonPath("$.fieldErrors.size").value("must be greater than or equal to 1"));
        mockMvc.perform(get("/api/books/abc").header("Accept-Language", "en"))
                .andExpect(jsonPath("$.message").value("Parameter 'id' has an invalid value: abc"));
        mockMvc.perform(get("/api/books/price-range").param("min", "1"))
                .andExpect(jsonPath("$.message").value("სავალდებულო პარამეტრი „max“ არ არის მითითებული"));
    }

    /** The 401 is created in the security filter chain, before Spring MVC knows the locale. */
    @Test
    void unauthorizedResponseIsLocalized() throws Exception {
        mockMvc.perform(get("/api/profile"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("არაავტორიზებული"))
                .andExpect(jsonPath("$.message").value(startsWith("საჭიროა ავტორიზაცია")));
        mockMvc.perform(get("/api/profile").header("Accept-Language", "en"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Authentication required or invalid credentials"));
    }

    @Test
    @WithMockUser
    void standardSpringErrorsAreLocalized() throws Exception {
        mockMvc.perform(put("/api/books"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.error").value("მეთოდი დაუშვებელია"));
        mockMvc.perform(get("/api/nothing").header("Accept-Language", "en"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("The requested address does not exist"));
        mockMvc.perform(post("/api/categories").contentType(MediaType.APPLICATION_JSON).content("{broken"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("მოთხოვნის JSON ტანი დაზიანებულია ან ვერ იკითხება"));
    }

    @Test
    void successStatusMessageIsLocalized() throws Exception {
        mockMvc.perform(register("ka"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.message").value("მომხმარებელი წარმატებით დარეგისტრირდა"));
        mockMvc.perform(register("en"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.message").value("User registered successfully"));
    }

    @Test
    @WithMockUser
    void webPagesAreLocalizedAndRememberTheLanguage() throws Exception {
        mockMvc.perform(get("/")).andExpect(content().string(containsString("ბიბლიოთეკის მართვა")));
        mockMvc.perform(get("/books")).andExpect(content().string(containsString("წიგნის დამატება")));
        var chosen = mockMvc.perform(get("/books").queryParam("lang", "en"))
                .andExpect(content().string(containsString("Add book")))
                .andExpect(cookie().value("lang", "en"))
                .andReturn().getResponse().getCookie("lang");
        mockMvc.perform(get("/books/new").cookie(chosen))
                .andExpect(content().string(containsString("Choose an author")));
        mockMvc.perform(post("/books").param("price", "abc"))
                .andExpect(content().string(containsString("მნიშვნელობის ტიპი არასწორია")))
                .andExpect(content().string(containsString("სათაური სავალდებულოა")));
    }

    @Test
    void bothLanguagesHaveTheSameKeys() throws IOException {
        assertThat(load("/messages_en.properties").stringPropertyNames())
                .containsExactlyInAnyOrderElementsOf(load("/messages.properties").stringPropertyNames());
    }

    private static org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder register(String lang) {
        return post("/api/auth/register").header("Accept-Language", lang).contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"username":"%s","password":"not-a-real-password"}
                        """.formatted("user-" + UUID.randomUUID().toString().substring(0, 8)));
    }

    private static Properties load(String resource) throws IOException {
        Properties properties = new Properties();
        try (InputStream in = LocalizationTest.class.getResourceAsStream(resource)) {
            properties.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
        return properties;
    }
}
