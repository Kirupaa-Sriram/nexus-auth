package com.nexusauth.auth_server.exception;

import com.nexusauth.common.web.Problems;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)      // must beat CommonExceptionHandler's catch-all
public class GlobalExceptionHandler {

    @ExceptionHandler(EmailAlreadyExistsException.class)
    ProblemDetail duplicate(EmailAlreadyExistsException ex) { return Problems.of(HttpStatus.CONFLICT, "Email already registered"); }

    @ExceptionHandler(InvalidRefreshTokenException.class)
    ProblemDetail badRefresh(InvalidRefreshTokenException ex) { return Problems.of(HttpStatus.UNAUTHORIZED, "Invalid refresh token"); }

    @ExceptionHandler(AuthenticationException.class)          // from AuthenticationManager inside /api/auth/login
    ProblemDetail badCredentials(AuthenticationException ex) { return Problems.of(HttpStatus.UNAUTHORIZED, "Invalid email or password"); }

}
