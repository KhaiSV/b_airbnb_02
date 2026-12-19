package com.example.airbnb_clone_02;

import com.example.airbnb_clone_02.model.Homestay;
import com.example.airbnb_clone_02.repository.UserRepository.UserRecord;
import com.example.airbnb_clone_02.service.AirbnbDataService;
import com.example.airbnb_clone_02.service.UserAccountService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDate;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
class AirbnbClone02UiTests {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private AirbnbDataService dataService;

    @Autowired
    private UserAccountService accounts;

    @Autowired
    private JdbcTemplate jdbc;

    private MockMvc mockMvc;
    private UserRecord testUser;

    /** Every request in this class goes through the security filter, with a real user just created in the DB. */
    @BeforeEach
    void setup() {
        testUser = TestUsers.register(accounts, TestUsers.uniqueEmail());
        this.mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .defaultRequest(get("/")
                        .with(authentication(TestUsers.authenticationFor(testUser)))
                        .with(csrf()))
                .build();
    }

    @AfterEach
    void cleanup() {
        TestUsers.delete(jdbc, testUser.id());
    }

    @Test
    void homePageRendersRegionalSectionsAndCategories() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Hà Nội")))
                .andExpect(content().string(containsString("Đà Nẵng")));
    }

    @Test
    void postgresDatabaseLoadsRealHomestaysWhenAvailable() {
        List<Homestay> all = dataService.getAllHomestays();
        assertFalse(all.isEmpty());
        if (dataService.isUsingPostgres()) {
            assertTrue(all.size() >= 540, "Expected 540+ rows from local PostgreSQL airbnb_clone_02");
        }
    }

    @Test
    void categoryFilterAndSearchRenderCleanly() throws Exception {
        mockMvc.perform(get("/").param("category", "pool"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Hồ bơi")));

        mockMvc.perform(get("/search").param("location", "Hà Nội"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Hà Nội")));
    }

    @Test
    void detailCheckoutTripsWishlistsHostProfileAllRender() throws Exception {
        Homestay first = dataService.getAllHomestays().get(0);

        mockMvc.perform(get("/homestay/" + first.getId()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(first.getLongTitle())))
                .andExpect(content().string(containsString(first.getShortTitle())))
                .andExpect(content().string(containsString(first.getSubTitle())));

        mockMvc.perform(get("/booking/checkout")
                        .param("homestayId", first.getId().toString())
                        .param("checkIn", LocalDate.now().plusDays(30).toString())
                        .param("checkOut", LocalDate.now().plusDays(33).toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Xác nhận và thanh toán")));

        mockMvc.perform(get("/trips"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Chuyến đi")));

        mockMvc.perform(get("/wishlists"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Danh sách yêu thích")));

        mockMvc.perform(get("/host"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Trung tâm Chủ nhà")));

        mockMvc.perform(get("/profile"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Chỉnh sửa thông tin cá nhân")));
    }

    @Test
    void checkoutForUnknownHomestayIsNotFound() throws Exception {
        mockMvc.perform(get("/booking/checkout").param("homestayId", java.util.UUID.randomUUID().toString()))
                .andExpect(status().isNotFound());
    }

    @Test
    void bookingConfirmAndSuccessPageRender() throws Exception {
        Homestay target = dataService.getAllHomestays().get(1);

        MvcResult result = mockMvc.perform(post("/booking/confirm")
                        .param("homestayId", target.getId().toString())
                        .param("checkIn", LocalDate.now().plusDays(45).toString())
                        .param("checkOut", LocalDate.now().plusDays(48).toString())
                        .param("adults", "2")
                        .param("paymentMethod", "MOMO")
                        .param("noteToHost", "Hẹn gặp chủ nhà lúc 14h"))
                .andExpect(status().is3xxRedirection())
                .andReturn();

        String redirectedUrl = result.getResponse().getRedirectedUrl();
        assertNotNull(redirectedUrl);
        assertTrue(redirectedUrl.startsWith("/booking/success/"));

        mockMvc.perform(get(redirectedUrl))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Yêu cầu đặt phòng đã được ghi nhận!")))
                .andExpect(content().string(containsString("MOMO")));
    }

    @Test
    void reviewHostListingAndProfilePostsWork() throws Exception {
        Homestay target = dataService.getAllHomestays().get(2);

        mockMvc.perform(post("/homestay/" + target.getId() + "/review")
                        .param("rating", "5.0")
                        .param("comment", "Không gian rất tuyệt vời"))
                .andExpect(status().is3xxRedirection());

        mockMvc.perform(post("/host/listings/create")
                        .param("shortTitle", "__TEST_VILLA_CLEANUP__")
                        .param("province", "Đà Nẵng")
                        .param("address", "12 Võ Nguyên Giáp")
                        .param("type", "Biệt thự")
                        .param("category", "pool")
                        .param("price", "2000000")
                        .param("guestCapacity", "4")
                        .param("bedroomCount", "2")
                        .param("bedCount", "2")
                        .param("bathroomCount", "2")
                        .param("description", "Mô tả kiểm thử"))
                .andExpect(status().is3xxRedirection());

        // Clean up temporary test row so PostgreSQL stays untouched
        dataService.getAllHomestays().stream()
                .filter(h -> "__TEST_VILLA_CLEANUP__".equals(h.getShortTitle()))
                .map(Homestay::getId)
                .toList()
                .forEach(dataService::deleteHomestay);

        mockMvc.perform(post("/profile/update")
                        .param("firstName", "Minh Anh")
                        .param("lastName", "Nguyễn")
                        .param("email", "minhanh@airbnb-vn.demo")
                        .param("phone", "0905 123 456")
                        .param("description", "Updated bio"))
                .andExpect(status().is3xxRedirection());
    }

    @Test
    void wishlistToggleApiAndQuoteApiWork() throws Exception {
        Homestay first = dataService.getAllHomestays().get(0);

        mockMvc.perform(post("/api/wishlist/toggle/" + first.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.wishlistCount").isNumber());

        // Toggle back to keep original PostgreSQL state
        mockMvc.perform(post("/api/wishlist/toggle/" + first.getId()))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/homestay/" + first.getId() + "/quote")
                        .param("checkIn", LocalDate.now().plusDays(20).toString())
                        .param("checkOut", LocalDate.now().plusDays(23).toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nights").value(3))
                .andExpect(jsonPath("$.totalFormatted").isString());
    }

    @Test
    void staticCssJsAndImagesAreServed() throws Exception {
        mockMvc.perform(get("/css/style.css")).andExpect(status().isOk());
        mockMvc.perform(get("/js/main.js")).andExpect(status().isOk());
        mockMvc.perform(get("/images/homestay-hue-1.jpg")).andExpect(status().isOk());
    }
}
