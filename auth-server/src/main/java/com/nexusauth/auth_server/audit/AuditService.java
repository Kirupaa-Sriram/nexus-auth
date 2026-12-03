package com.nexusauth.auth_server.audit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@Service
public class AuditService {
    private static final Logger AUDIT = LoggerFactory.getLogger("AUDIT");
    private final AuditLogRepository repo;
    public AuditService(AuditLogRepository repo) { this.repo = repo; }

    /** REQUIRES_NEW: an audit row must survive even when the business transaction rolls back. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(String type, String principal, String details) {
        String ip = RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes a
                ? a.getRequest().getRemoteAddr() : null;
        String p = clean(principal), d = clean(details);
        AUDIT.info("event={} principal={} ip={} details={}", type, p, ip, d);
        repo.save(new AuditLog(type, p, ip, d == null ? null : d.substring(0, Math.min(d.length(), 1000))));
    }

    private static String clean(String s) { return s == null ? null : s.replaceAll("[\\r\\n\\t]", "_"); } // log-injection guard
}
