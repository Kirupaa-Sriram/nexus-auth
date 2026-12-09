package com.nexusauth.auth_server.config;

import com.nexusauth.auth_server.security.CustomUserDetailsService;

import com.nexusauth.auth_server.security.federated.FederatedLoginSuccessHandler;
import com.nexusauth.common.security.NexusJwtAuthenticationConverter;
import com.nexusauth.common.security.ProblemDetailAccessDeniedHandler;
import com.nexusauth.common.security.ProblemDetailAuthenticationEntryPoint;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.DefaultAuthenticationEventPublisher;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.authorization.AuthorizationEventPublisher;
import org.springframework.security.authorization.SpringAuthorizationEventPublisher;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.DelegatingPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.server.authorization.config.annotation.web.configuration.OAuth2AuthorizationServerConfiguration;
import org.springframework.security.oauth2.server.authorization.config.annotation.web.configurers.OAuth2AuthorizationServerConfigurer;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;
import org.springframework.security.web.util.matcher.MediaTypeRequestMatcher;


@Configuration
@EnableWebSecurity
@EnableMethodSecurity            // turns on @PreAuthorize / @PostAuthorize
public class SecurityConfig {

    /**
     * Chain 0: actuator. Served on the separate management port (never published to the host), so Prometheus can
     * scrape it on the Docker network. Only health, info and prometheus are reachable; everything else is denied.
     */
    @Bean @Order(0)
    SecurityFilterChain actuatorChain(HttpSecurity http) throws Exception {
        http.securityMatcher("/actuator/**")
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(a -> a
                        .requestMatchers("/actuator/health/**", "/actuator/info", "/actuator/prometheus").permitAll()
                        .anyRequest().denyAll());
        return http.build();
    }

    /** Chain 1: Authorization Server endpoints (/oauth2/**, /.well-known/**, /userinfo, /connect/**) */
    @Bean @Order(1)
    SecurityFilterChain authorizationServerChain(HttpSecurity http) throws Exception {
        OAuth2AuthorizationServerConfiguration.applyDefaultSecurity(http);
        http.getConfigurer(OAuth2AuthorizationServerConfigurer.class).oidc(Customizer.withDefaults());
        http.exceptionHandling(e -> e.defaultAuthenticationEntryPointFor(
                        new LoginUrlAuthenticationEntryPoint("/login"),      // browsers → login page (SSO entry)
                        new MediaTypeRequestMatcher(MediaType.TEXT_HTML)))
                .oauth2ResourceServer(rs -> rs.jwt(Customizer.withDefaults()));  // /userinfo needs bearer auth
        return http.build();
    }

    /** Chain 2: first-party REST API. Stateless, Bearer JWT validated against our own JWKS. */
    @Bean @Order(2)
    SecurityFilterChain apiChain(HttpSecurity http,
                                 NexusJwtAuthenticationConverter converter,
                                 ProblemDetailAuthenticationEntryPoint entryPoint,
                                 ProblemDetailAccessDeniedHandler deniedHandler) throws Exception {
        http.securityMatcher("/api/**")
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(a -> a
                        .requestMatchers("/api/auth/register", "/api/auth/login",
                                "/api/auth/refresh", "/api/auth/logout").permitAll()
                        .anyRequest().authenticated())          // incl. /api/auth/logout-all, /api/users/**, /api/admin/**
                .oauth2ResourceServer(rs -> rs
                        .jwt(j -> j.jwtAuthenticationConverter(converter))
                        .authenticationEntryPoint(entryPoint)
                        .accessDeniedHandler(deniedHandler))
                .exceptionHandling(e -> e.authenticationEntryPoint(entryPoint).accessDeniedHandler(deniedHandler));
        return http.build();
    }

    /** Chain 3: browser login = THE SSO session (form + Google). */
    @Bean @Order(3)
    SecurityFilterChain webChain(HttpSecurity http,
                                 FederatedLoginSuccessHandler federatedSuccess) throws Exception {
        http.authorizeHttpRequests(a -> a
                        .requestMatchers("/error",
                                "/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs/**").permitAll()
                        .anyRequest().authenticated())
                .formLogin(Customizer.withDefaults())       // generated page lists the form AND the Google link
                .oauth2Login(o -> o.successHandler(federatedSuccess));
        return http.build();
    }

    // ---- authentication plumbing ------------------------------------------------------------

    /** New hashes get a {bcrypt} prefix; legacy un-prefixed $2a$ hashes from Phases 1–2 still verify. */
    @Bean
    PasswordEncoder passwordEncoder() {
        DelegatingPasswordEncoder encoder = (DelegatingPasswordEncoder) PasswordEncoderFactories.createDelegatingPasswordEncoder();
        encoder.setDefaultPasswordEncoderForMatches(new BCryptPasswordEncoder());
        return encoder;
    }

    @Bean
    DaoAuthenticationProvider authenticationProvider(CustomUserDetailsService uds, PasswordEncoder encoder) {
        DaoAuthenticationProvider p = new DaoAuthenticationProvider();
        p.setUserDetailsService(uds);
        p.setPasswordEncoder(encoder);
        p.setForcePrincipalAsString(true);   // principal = email String: serializes cleanly into the SSO session
        return p;                            // and SAS's JDBC authorization store; roles live in authorities
    }

    @Bean
    AuthenticationManager authenticationManager(DaoAuthenticationProvider provider, ApplicationEventPublisher publisher) {
        ProviderManager pm = new ProviderManager(provider);
        pm.setAuthenticationEventPublisher(new DefaultAuthenticationEventPublisher(publisher)); // feeds SecurityAuditListener
        return pm;
    }

    @Bean
    AuthorizationEventPublisher authorizationEventPublisher(ApplicationEventPublisher publisher) {
        return new SpringAuthorizationEventPublisher(publisher);                                // AccessDenied audit events
    }
}
