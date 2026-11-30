package com.example.bartexchangeai.security;

import org.junit.jupiter.api.Test;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;

class AuthorizationServiceTest {

    private final AuthorizationService service =
            new AuthorizationService(null, null, null, null, null);

    @Test
    void adminRoleIsRecognised() {
        assertTrue(service.isAdmin(authentication("ROLE_USER", "ROLE_ADMIN")));
    }

    @Test
    void plainUserIsNotAdmin() {
        assertFalse(service.isAdmin(authentication("ROLE_USER")));
    }

    @Test
    void anonymousIsNotAdmin() {
        assertFalse(service.isAdmin(authentication("ROLE_ANONYMOUS")));
        assertFalse(service.isAdmin(null));
    }

    private Authentication authentication(String... roles) {
        Authentication authentication = mock(Authentication.class);
        List<SimpleGrantedAuthority> authorities = List.of(roles).stream()
                .map(SimpleGrantedAuthority::new)
                .toList();
        doReturn(List.copyOf(authorities)).when(authentication).getAuthorities();
        return authentication;
    }
}
