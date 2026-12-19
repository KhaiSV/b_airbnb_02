package com.example.airbnb_clone_02;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The 404 page is only rendered through the servlet container's error dispatch, so a real server is needed
 * (MockMvc does not run that step).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class NotFoundPageTests {

    @LocalServerPort
    private int port;

    private final HttpClient client = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).build();

    private HttpResponse<String> getHtml(String path) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Accept", "text/html")
                .GET().build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void unknownHomestayRendersTheCustom404Page() throws Exception {
        HttpResponse<String> response = getHtml("/homestay/" + UUID.randomUUID());

        assertEquals(404, response.statusCode());
        assertTrue(response.body().contains("Rất tiếc, chúng tôi không tìm thấy trang này"));
        assertTrue(response.body().contains("Về trang chủ"));
        assertTrue(response.body().contains("site-header") || response.body().contains("header-logo"),
                "trang 404 phải có header chung của site");
    }

    @Test
    void malformedHomestayIdIsAlsoNotFound() throws Exception {
        HttpResponse<String> response = getHtml("/homestay/khong-phai-uuid");

        assertEquals(404, response.statusCode());
        assertTrue(response.body().contains("Về trang chủ"));
    }
}
