package com.example.bartexchangeai.security;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;

import java.io.IOException;

/**
 * Пускает в веб-интерфейс только ADMIN. Остальным сессия аннулируется,
 * чтобы вход не создавал частично привилегированную сессию.
 */
@RequiredArgsConstructor
public class AdminLoginSuccessHandler implements AuthenticationSuccessHandler {

    private static final String ADMIN_ROLE = "ROLE_ADMIN";
    private static final String SUCCESS_REDIRECT = "/web";
    private static final String ERROR_REDIRECT = "/web/login?error";

    private final LoginAttemptService loginAttemptService;

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request,
                                        HttpServletResponse response,
                                        Authentication authentication) throws IOException, ServletException {
        boolean admin = authentication.getAuthorities().stream()
                .anyMatch(authority -> ADMIN_ROLE.equals(authority.getAuthority()));
        if (!admin) {
            new SecurityContextLogoutHandler().logout(request, response, authentication);
            response.sendRedirect(ERROR_REDIRECT);
            return;
        }
        loginAttemptService.reset(authentication.getName());
        response.sendRedirect(SUCCESS_REDIRECT);
    }
}
