package com.nexusauth.common.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nexusauth.common.web.Problems;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

import java.io.IOException;

/** Invoked by ExceptionTranslationFilter (anonymous hits protected URL) and BearerTokenAuthenticationFilter (bad token). */
@Component
public class ProblemDetailAuthenticationEntryPoint implements AuthenticationEntryPoint {
    private final ObjectMapper mapper;
    public ProblemDetailAuthenticationEntryPoint(ObjectMapper mapper) { this.mapper = mapper; }

    @Override
    public void commence(HttpServletRequest req, HttpServletResponse res, AuthenticationException ex) throws IOException {
        boolean badToken = ex instanceof OAuth2AuthenticationException;
        res.setHeader(HttpHeaders.WWW_AUTHENTICATE, badToken ? "Bearer error=\"invalid_token\"" : "Bearer");
        var pd = Problems.of(HttpStatus.UNAUTHORIZED, badToken
                ? "The access token is invalid or expired" : "Authentication is required to access this resource");
        pd.setProperty("path", req.getRequestURI());              // never echo ex.getMessage(): it can leak details
        Problems.write(mapper, res, pd);
    }
}
