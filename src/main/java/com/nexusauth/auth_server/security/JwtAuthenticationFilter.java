package com.nexusauth.auth_server.security;

import java.io.IOException;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextHolderStrategy;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.web.filter.OncePerRequestFilter;

public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER_PREFIX = "Bearer ";
    private final JwtService jwtService;
    private final CustomUserDetailsService userDetailsService;
    private final SecurityContextHolderStrategy contextHolderStrategy =
            SecurityContextHolder.getContextHolderStrategy();
    private final WebAuthenticationDetailsSource detailsSource = new WebAuthenticationDetailsSource();

    public JwtAuthenticationFilter(JwtService jwtService, CustomUserDetailsService userDetailsService) {
        this.jwtService = jwtService;
        this.userDetailsService = userDetailsService;
    }

    @Override
    public void doFilterInternal(HttpServletRequest request,
                                 HttpServletResponse response,
                                 FilterChain chain) throws ServletException, IOException {

        String header = request.getHeader(HttpHeaders.AUTHORIZATION);

        // No bearer token → not our business. Continue as anonymous.
        if (header == null || !header.startsWith(BEARER_PREFIX)) {
            chain.doFilter(request, response);
            return;
        }

        String token  = header.substring(BEARER_PREFIX.length());

        try{
            Claims claims = jwtService.parse(token);      // signature + exp + iss
            UserDetails user = userDetailsService.loadUserByUsername(claims.getSubject());

            if (user.isEnabled()) {   // the AuthenticationManager's status checks are bypassed here, so we do it
                UsernamePasswordAuthenticationToken authentication =
                        UsernamePasswordAuthenticationToken.authenticated(user, null, user.getAuthorities());
                authentication.setDetails(detailsSource.buildDetails(request));

                SecurityContext context = contextHolderStrategy.createEmptyContext();
                context.setAuthentication(authentication);
                contextHolderStrategy.setContext(context);
            }
        }
        catch(JwtException | IllegalArgumentException | UsernameNotFoundException ex){
               // Invalid token → stay anonymous. The entry point will answer 401 if the URL is protected.
               contextHolderStrategy.clearContext();
               logger.debug("JWT rejected: " + ex.getMessage());
        }
        chain.doFilter(request, response);
    }
}
