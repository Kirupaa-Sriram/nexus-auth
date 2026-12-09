package com.nexusauth.notes.config;

import com.nexusauth.common.security.NexusJwtAuthenticationConverter;
import com.nexusauth.common.security.ProblemDetailAccessDeniedHandler;
import com.nexusauth.common.security.ProblemDetailAuthenticationEntryPoint;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    /** Actuator is served on the management port (not published to the host). Only health/info/prometheus are reachable. */
    @Bean
    @Order(0)
    SecurityFilterChain actuator(HttpSecurity http) throws Exception {
        http.securityMatcher("/actuator/**")
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(a -> a
                        .requestMatchers("/actuator/health/**", "/actuator/info", "/actuator/prometheus").permitAll()
                        .anyRequest().denyAll());
        return http.build();
    }
    /**
     * Resource Server: Bearer JWT. The decoder is auto-configured from
     * spring.security.oauth2.resourceserver.jwt.{jwk-set-uri,issuer-uri}: keys come from the INTERNAL URL,
     * `iss` is checked against the PUBLIC URL. No DB call, no shared secret.
     */
    @Bean
    @Order(1)
    SecurityFilterChain api(HttpSecurity http, NexusJwtAuthenticationConverter converter,
                            ProblemDetailAuthenticationEntryPoint ep, ProblemDetailAccessDeniedHandler adh) throws Exception {
        http.securityMatcher("/api/**")
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(a -> a.anyRequest().authenticated())
                .oauth2ResourceServer(rs -> rs.jwt(j -> j.jwtAuthenticationConverter(converter))
                        .authenticationEntryPoint(ep).accessDeniedHandler(adh))
                .exceptionHandling(e -> e.authenticationEntryPoint(ep).accessDeniedHandler(adh));
        return http.build();
    }

    /** OAuth2 Client: browser SSO. Unauthenticated → redirect to NexusAuth; existing NexusAuth session → no prompt. */
    @Bean @Order(2)
    SecurityFilterChain web(HttpSecurity http) throws Exception {
        http.authorizeHttpRequests(a -> a
                        .requestMatchers("/actuator/health/**", "/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs/**").permitAll()
                        .anyRequest().authenticated())
                .oauth2Login(Customizer.withDefaults())
                .logout(l -> l.logoutSuccessUrl("/"));     // local logout only; see "Known limits"
        return http.build();
    }
}
