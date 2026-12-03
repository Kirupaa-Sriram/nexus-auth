package com.nexusauth.notes.controller;

import org.springframework.context.annotation.Profile;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.annotation.RegisteredOAuth2AuthorizedClient;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
public class HomeController {
    @GetMapping("/")
    public Map<String, Object> home(@AuthenticationPrincipal OidcUser user) {
        return Map.of("app", "notes-service", "subject", user.getSubject(),
                "email", String.valueOf(user.getEmail()), "roles", String.valueOf(user.getClaims().get("roles")));
    }

    /** DEV ONLY: shows the session's access token so you can curl /api/notes. Absent under the prod profile. */
    @Profile("!prod")
    @GetMapping("/dev/token")
    public Map<String, Object> token(@RegisteredOAuth2AuthorizedClient("nexus") OAuth2AuthorizedClient client) {
        return Map.of("access_token", client.getAccessToken().getTokenValue(), "scopes", client.getAccessToken().getScopes());
    }
}
