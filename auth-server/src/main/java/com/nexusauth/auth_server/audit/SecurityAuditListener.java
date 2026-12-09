package com.nexusauth.auth_server.audit;

import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.event.AbstractAuthenticationFailureEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.security.authorization.event.AuthorizationDeniedEvent;
import org.springframework.stereotype.Component;

@Component
public class SecurityAuditListener {
    private final AuditService audit;
    private final MeterRegistry metrics;

    public SecurityAuditListener(AuditService audit, MeterRegistry metrics) {
        this.audit = audit;
        this.metrics = metrics;
    }

    // Only password logins: JWT bearer auth fires events on EVERY request and would flood the table.
    @EventListener
    public void onSuccess(AuthenticationSuccessEvent e) {
        if (e.getAuthentication() instanceof UsernamePasswordAuthenticationToken) {
            audit.record("LOGIN_SUCCESS", e.getAuthentication().getName(), null);
            metrics.counter("nexus.auth.login", "outcome", "success").increment();
        }
    }

    @EventListener
    public void onFailure(AbstractAuthenticationFailureEvent e) {
        if (e.getAuthentication() instanceof UsernamePasswordAuthenticationToken) {
            String reason = e.getException().getClass().getSimpleName();      // low cardinality: BadCredentialsException, ...
            audit.record("LOGIN_FAILURE", String.valueOf(e.getAuthentication().getName()), reason);
            metrics.counter("nexus.auth.login", "outcome", "failure", "reason", reason).increment();
        }
    }

    @EventListener
    public void onDenied(AuthorizationDeniedEvent<?> e) {
        var auth = e.getAuthentication().get();
        if (auth != null && !(auth instanceof AnonymousAuthenticationToken)) {
            audit.record("ACCESS_DENIED", auth.getName(), null);
            metrics.counter("nexus.auth.access.denied").increment();
        }
    }
}