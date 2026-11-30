package com.example.bartexchangeai.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpMethod;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Блокирует попытку входа до проверки пароля, если логин временно заблокирован.
 */
@RequiredArgsConstructor
public class LoginAttemptFilter extends OncePerRequestFilter {

    static final String LOGIN_PROCESSING_URL = "/web/login";
    private static final String ERROR_REDIRECT = "/web/login?error";

    private final LoginAttemptService loginAttemptService;

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        if (HttpMethod.POST.matches(request.getMethod())
                && LOGIN_PROCESSING_URL.equals(request.getRequestURI())
                && loginAttemptService.isBlocked(request.getParameter("username"))) {
            response.sendRedirect(ERROR_REDIRECT);
            return;
        }
        filterChain.doFilter(request, response);
    }
}
