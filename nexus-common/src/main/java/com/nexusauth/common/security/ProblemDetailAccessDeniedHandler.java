package com.nexusauth.common.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nexusauth.common.web.Problems;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
public class ProblemDetailAccessDeniedHandler implements AccessDeniedHandler {
    private static final Logger log = LoggerFactory.getLogger(ProblemDetailAccessDeniedHandler.class);
    private final ObjectMapper mapper;
    public ProblemDetailAccessDeniedHandler(ObjectMapper mapper) { this.mapper = mapper; }

    @Override
    public void handle(HttpServletRequest req, HttpServletResponse res, AccessDeniedException ex) throws IOException {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        log.warn("Access denied user={} method={} path={}", auth == null ? "?" : auth.getName(), req.getMethod(), req.getRequestURI());
        var pd = Problems.of(HttpStatus.FORBIDDEN, "You do not have permission to access this resource");
        pd.setProperty("path", req.getRequestURI());
        Problems.write(mapper, res, pd);
    }
}
