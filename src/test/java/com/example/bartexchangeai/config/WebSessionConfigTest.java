package com.example.bartexchangeai.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.core.io.ClassPathResource;
import org.springframework.test.context.ActiveProfiles;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * FR-007, FR-011: таймаут сессии и флаги cookie заданы явно.
 */
@SpringBootTest
@ActiveProfiles("test")
class WebSessionConfigTest {

    @Autowired
    private Environment environment;

    @Test
    void sessionTimeoutAndCookieFlagsAreConfigured() {
        assertEquals("30m", environment.getProperty("server.servlet.session.timeout"));
        assertEquals("true", environment.getProperty("server.servlet.session.cookie.http-only"));
        assertEquals("lax", environment.getProperty("server.servlet.session.cookie.same-site"));
    }

    @Test
    void prodProfileMarksSessionCookieSecure() throws Exception {
        ClassPathResource resource = new ClassPathResource("application-prod.properties");
        String content = new String(resource.getInputStream().readAllBytes(), StandardCharsets.UTF_8);

        assertTrue(content.contains("server.servlet.session.cookie.secure=true"));
    }
}
