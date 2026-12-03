package com.nexusauth.auth_server.security.federated;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.authentication.SavedRequestAwareAuthenticationSuccessHandler;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
public class FederatedLoginSuccessHandler implements AuthenticationSuccessHandler {
    private static final Logger log = LoggerFactory.getLogger(FederatedLoginSuccessHandler.class);

    private final FederatedUserService federated;
    private final SecurityContextRepository repository = new HttpSessionSecurityContextRepository();
    // After login, resume the saved /oauth2/authorize?... request: this is what makes the SSO round-trip work
    private final AuthenticationSuccessHandler delegate = new SavedRequestAwareAuthenticationSuccessHandler();

    public FederatedLoginSuccessHandler(FederatedUserService federated) { this.federated = federated; }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest req, HttpServletResponse res, Authentication auth)
            throws IOException, ServletException {
        if (!(auth.getPrincipal() instanceof OidcUser oidc)) {
            delegate.onAuthenticationSuccess(req, res, auth);
            return;
        }
        try {
            var identity = federated.linkOrCreate(oidc);
            var local = UsernamePasswordAuthenticationToken.authenticated(identity.email(), null, identity.authorities());
            local.setDetails(new WebAuthenticationDetailsSource().buildDetails(req));

            SecurityContext context = SecurityContextHolder.createEmptyContext();
            context.setAuthentication(local);
            SecurityContextHolder.setContext(context);
            repository.saveContext(context, req, res);               // overwrite the Google token in the session

            delegate.onAuthenticationSuccess(req, res, local);
        } catch (FederatedLoginException ex) {
            log.warn("Federated login rejected: {}", ex.getMessage());
            SecurityContextHolder.clearContext();
            req.getSession().invalidate();
            res.sendRedirect("/login?error");
        }
    }
}
