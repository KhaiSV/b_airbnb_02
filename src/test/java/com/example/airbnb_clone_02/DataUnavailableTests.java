package com.example.airbnb_clone_02;

import com.example.airbnb_clone_02.repository.PostgresHomestayRepository;
import com.example.airbnb_clone_02.repository.UserRepository.UserRecord;
import com.example.airbnb_clone_02.service.AirbnbDataService;
import com.example.airbnb_clone_02.service.UserAccountService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * PostgreSQL has no homestay data (repository is mocked: isDatabaseAvailable() = false):
 * no hardcoded sample data remains and the pages show an error block.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class DataUnavailableTests {

    private static final String ERROR_TEXT = "Không thể tải dữ liệu chỗ ở";

    @LocalServerPort private int port;
    @Autowired private WebApplicationContext context;
    @Autowired private AirbnbDataService dataService;
    @Autowired private UserAccountService accounts;
    @Autowired private JdbcTemplate jdbc;

    @MockitoBean private PostgresHomestayRepository homestayRepository;

    private final HttpClient client = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).build();
    private UserRecord user;

    @BeforeEach
    void createUser() {
        user = TestUsers.register(accounts, TestUsers.uniqueEmail());
    }

    @AfterEach
    void deleteUser() {
        TestUsers.delete(jdbc, user.id());
    }

    private HttpResponse<String> getHtml(String path) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Accept", "text/html").GET().build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void noHardcodedSampleHomestaysRemain() {
        assertFalse(dataService.isUsingPostgres());
        assertTrue(dataService.getAllHomestays().isEmpty(), "không được còn homestay mẫu viết cứng");
        assertTrue(dataService.getHomeSections().isEmpty());
    }

    @Test
    void homeAndSearchShowErrorPlaceholderInsteadOfListings() throws Exception {
        for (String path : new String[]{"/", "/?category=pool", "/search", "/search?location=Hu%E1%BA%BF"}) {
            HttpResponse<String> response = getHtml(path);
            assertEquals(200, response.statusCode(), path);
            assertTrue(response.body().contains(ERROR_TEXT), path + " phải có khối báo lỗi");
            assertFalse(response.body().contains("href=\"/homestay/"), path + " không được còn thẻ chỗ ở");
            assertFalse(response.body().contains("An Hiên"), path + " không được còn tên homestay mẫu");
            assertFalse(response.body().contains("Không tìm thấy chỗ ở phù hợp"),
                    path + " không được báo 'không có kết quả' khi thực chất là lỗi dữ liệu");
        }
    }

    @Test
    void homestayDetailIsServiceUnavailableNotNotFound() throws Exception {
        HttpResponse<String> response = getHtml("/homestay/" + UUID.randomUUID());

        assertEquals(503, response.statusCode());
        assertTrue(response.body().contains(ERROR_TEXT));
    }

    @Test
    void wishlistsShowErrorPlaceholderForLoggedInUser() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();

        mockMvc.perform(get("/wishlists").with(authentication(TestUsers.authenticationFor(user))))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(ERROR_TEXT)))
                .andExpect(content().string(not(containsString("Tạo danh sách yêu thích đầu tiên"))));
    }
}
