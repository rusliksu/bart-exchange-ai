package com.example.bartexchangeai.controller;

import com.example.bartexchangeai.model.user.Role;
import com.example.bartexchangeai.model.user.User;
import com.example.bartexchangeai.repository.UserRepository;
import com.example.bartexchangeai.security.LoginAttemptService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class WebLoginTest {

    private static final String PASSWORD = "secret-password";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private LoginAttemptService loginAttemptService;

    @Test
    void loginPageRendersFormWithCsrf() throws Exception {
        mockMvc.perform(get("/web/login"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Вход администратора")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("name=\"_csrf\"")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("name=\"username\"")));
    }

    @Test
    void adminLoginCreatesSessionAndShowsQualityCard() throws Exception {
        createUser("login-admin", Role.ADMIN);

        MockHttpSession session = login("login-admin", PASSWORD);

        mockMvc.perform(get("/web").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Качество рекомендаций")));
    }

    @Test
    void userWithoutAdminRoleIsRejected() throws Exception {
        createUser("login-plain", Role.USER);

        mockMvc.perform(post("/web/login").with(csrf())
                        .param("username", "login-plain")
                        .param("password", PASSWORD))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/web/login?error"));
    }

    @Test
    void wrongPasswordAndUnknownUserGiveSameRedirect() throws Exception {
        createUser("login-known", Role.ADMIN);

        mockMvc.perform(post("/web/login").with(csrf())
                        .param("username", "login-known")
                        .param("password", "wrong"))
                .andExpect(redirectedUrl("/web/login?error"));

        mockMvc.perform(post("/web/login").with(csrf())
                        .param("username", "login-unknown")
                        .param("password", "wrong"))
                .andExpect(redirectedUrl("/web/login?error"));
    }

    @Test
    void loginWithoutCsrfIsRejected() throws Exception {
        createUser("login-csrf", Role.ADMIN);

        mockMvc.perform(post("/web/login")
                        .param("username", "login-csrf")
                        .param("password", PASSWORD))
                .andExpect(status().isForbidden());
    }

    @Test
    void fiveFailuresBlockEvenCorrectPassword() throws Exception {
        createUser("login-blocked", Role.ADMIN);

        for (int i = 0; i < 5; i++) {
            mockMvc.perform(post("/web/login").with(csrf())
                            .param("username", "login-blocked")
                            .param("password", "wrong"))
                    .andExpect(redirectedUrl("/web/login?error"));
        }
        assertTrue(loginAttemptService.isBlocked("login-blocked"));

        mockMvc.perform(post("/web/login").with(csrf())
                        .param("username", "login-blocked")
                        .param("password", PASSWORD))
                .andExpect(redirectedUrl("/web/login?error"));
    }

    @Test
    void successfulLoginResetsFailures() throws Exception {
        createUser("login-reset", Role.ADMIN);
        for (int i = 0; i < 4; i++) {
            mockMvc.perform(post("/web/login").with(csrf())
                    .param("username", "login-reset")
                    .param("password", "wrong"));
        }

        login("login-reset", PASSWORD);

        assertFalse(loginAttemptService.isBlocked("login-reset"));
    }

    @Test
    void logoutWithoutCsrfIsRejected() throws Exception {
        createUser("login-logout-csrf", Role.ADMIN);
        MockHttpSession session = login("login-logout-csrf", PASSWORD);

        mockMvc.perform(post("/web/logout").session(session))
                .andExpect(status().isForbidden());
    }

    @Test
    void logoutEndsSessionAndHidesCard() throws Exception {
        createUser("login-logout", Role.ADMIN);
        MockHttpSession session = login("login-logout", PASSWORD);

        mockMvc.perform(post("/web/logout").session(session).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/web/login?logout"));

        mockMvc.perform(get("/web").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("Качество рекомендаций"))));
    }

    private MockHttpSession login(String username, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/web/login").with(csrf())
                        .param("username", username)
                        .param("password", password))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/web"))
                .andReturn();
        MockHttpSession session = (MockHttpSession) result.getRequest().getSession(false);
        assertNotNull(session, "после входа должна существовать сессия");
        return session;
    }

    private void createUser(String username, Role role) {
        User user = new User();
        user.setUsername(username);
        user.setEmail(username + "@test.com");
        user.setPassword(passwordEncoder.encode(PASSWORD));
        user.setRole(role);
        user.setRating(0.0f);
        userRepository.save(user);
    }
}
