package com.example.airbnb_clone_02;

import com.example.airbnb_clone_02.model.Homestay;
import com.example.airbnb_clone_02.repository.PostgresHomestayRepository;
import com.example.airbnb_clone_02.service.AirbnbDataService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The app starts while the DB is down and the DB recovers later: data is reloaded automatically and the error block disappears. */
@SpringBootTest
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class DataRecoveryTests {

    @Autowired private WebApplicationContext context;
    @Autowired private AirbnbDataService dataService;

    @MockitoBean private PostgresHomestayRepository homestayRepository;

    @Test
    void retryLoadsHomestaysOnceTheDatabaseIsBackAndClearsTheError() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        assertFalse(dataService.isUsingPostgres());
        mockMvc.perform(get("/")).andExpect(content().string(containsString("Không thể tải dữ liệu chỗ ở")));

        Homestay row = new Homestay();
        row.setId(UUID.randomUUID());
        row.setShortTitle("Nhà thử nghiệm phục hồi");
        row.setLongTitle("Nhà thử nghiệm phục hồi");
        row.setSubTitle("2 khách");
        row.setProvince("Hà Nội");
        row.setAddress("1 Phố Thử");
        row.setType("Căn hộ");
        row.setCategory("city");
        row.setOriginalPrice(1_000_000);
        row.setCoverPhoto("/images/homestay-hanoi-1.jpg");
        when(homestayRepository.isDatabaseAvailable()).thenReturn(true);
        when(homestayRepository.findAllHomestays(any(), any())).thenReturn(List.of(row));

        dataService.retryLoadWhenUnavailable();

        assertTrue(dataService.isUsingPostgres());
        assertEquals(1, dataService.getAllHomestays().size());
        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Nhà thử nghiệm phục hồi")))
                .andExpect(content().string(not(containsString("Không thể tải dữ liệu chỗ ở"))));
    }
}
