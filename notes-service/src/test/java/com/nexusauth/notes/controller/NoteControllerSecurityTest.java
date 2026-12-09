package com.nexusauth.notes.controller;

import com.nexusauth.common.security.NexusJwtAuthenticationConverter;
import com.nexusauth.common.security.ProblemDetailAccessDeniedHandler;
import com.nexusauth.common.security.ProblemDetailAuthenticationEntryPoint;
import com.nexusauth.notes.config.SecurityConfig;
import com.nexusauth.notes.service.NoteService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Proves the authorization model without a database or a running auth server:
 * scopes decide what the CLIENT may do, so a token with only ROLE_USER (the old login token) is rejected.
 */
@WebMvcTest(NoteController.class)
@Import({SecurityConfig.class, NexusJwtAuthenticationConverter.class,
        ProblemDetailAuthenticationEntryPoint.class, ProblemDetailAccessDeniedHandler.class})
@TestPropertySource(properties = {"notes_client_secret=test-secret", "db_password=unused"})
class NoteControllerSecurityTest {

    @Autowired MockMvc mvc;
    @MockBean NoteService service;
    @MockBean JwtDecoder jwtDecoder;      // satisfies the resource server; tokens are injected by the jwt() post-processor

    private static final String BODY = "{\"title\":\"t\",\"content\":\"c\",\"tags\":[\"work\"]}";

    @Test
    void readScopeCanListNotes() throws Exception {
        when(service.list(eq("user-1"), any())).thenReturn(Page.empty());

        mvc.perform(get("/api/notes").with(jwt()
                        .jwt(j -> j.claim("uid", "user-1"))
                        .authorities(new SimpleGrantedAuthority("SCOPE_notes.read"))))
                .andExpect(status().isOk());
    }

    @Test
    void readScopeCanSearch() throws Exception {
        when(service.search(eq("user-1"), eq("meeting"), eq("work"), eq(0), eq(20))).thenReturn(Page.empty());

        mvc.perform(get("/api/notes/search").param("q", "meeting").param("tag", "work").with(jwt()
                        .jwt(j -> j.claim("uid", "user-1"))
                        .authorities(new SimpleGrantedAuthority("SCOPE_notes.read"))))
                .andExpect(status().isOk());
    }

    @Test
    void readOnlyTokenCannotCreate() throws Exception {
        mvc.perform(post("/api/notes").contentType(MediaType.APPLICATION_JSON).content(BODY)
                        .with(jwt().jwt(j -> j.claim("uid", "user-1"))
                                .authorities(new SimpleGrantedAuthority("SCOPE_notes.read"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void roleOnlyTokenIsForbidden() throws Exception {
        // The original bug: login token had ROLE_USER and no scope claim.
        mvc.perform(get("/api/notes").with(jwt()
                        .jwt(j -> j.claim("uid", "user-1"))
                        .authorities(new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void anonymousIsUnauthorized() throws Exception {
        mvc.perform(get("/api/notes")).andExpect(status().isUnauthorized());
    }
}
