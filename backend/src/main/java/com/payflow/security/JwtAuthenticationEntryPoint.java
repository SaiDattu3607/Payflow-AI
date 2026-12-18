package com.payflow.security;

import java.io.IOException;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.payflow.dto.ApiErrorResponse;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

@Component
public class JwtAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private final ObjectMapper objectMapper;

    public JwtAuthenticationEntryPoint(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public void commence(
            HttpServletRequest request,
            HttpServletResponse response,
            AuthenticationException authException)
            throws IOException, ServletException {
        String errorCode = (String) request.getAttribute(JwtAuthenticationFilter.AUTHENTICATION_ERROR_ATTRIBUTE);
        String code = errorCode == null ? "UNAUTHORIZED" : errorCode;
        String message = switch (code) {
            case JwtAuthenticationFilter.EXPIRED_TOKEN -> "JWT has expired";
            case JwtAuthenticationFilter.INVALID_TOKEN -> "JWT is invalid";
            default -> "Authentication is required";
        };

        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(
                response.getOutputStream(),
                ApiErrorResponse.of(HttpStatus.UNAUTHORIZED, code, message, request.getRequestURI()));
    }
}
