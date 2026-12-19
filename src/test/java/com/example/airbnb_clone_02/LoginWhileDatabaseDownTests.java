package com.example.airbnb_clone_02;

import com.example.airbnb_clone_02.service.UserAccountService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Logging in while PostgreSQL is down must report a connection error, not "wrong password". */
@SpringBootTest
class LoginWhileDatabaseDownTests {

    @Autowired
    private WebApplicationContext context;

    @MockitoBean
    private UserAccountService accounts;

    @Test
    void loginReportsDatabaseProblemInsteadOfWrongPassword() throws Exception {
        when(accounts.loadUserByUsername(any())).thenThrow(new DataAccessResourceFailureException("connection refused"));
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();

        MvcResult result = mockMvc.perform(post("/auth/login").with(csrf())
                        .param("username", "ai-do@example.test").param("password", "bat-ky"))
                .andExpect(status().is3xxRedirection())
                .andReturn();

        mockMvc.perform(get("/login").session((MockHttpSession) result.getRequest().getSession(false)))
                .andExpect(content().string(containsString("Không thể kết nối cơ sở dữ liệu")))
                .andExpect(content().string(not(containsString("Sai tên đăng nhập/email hoặc mật khẩu"))));
    }
}
