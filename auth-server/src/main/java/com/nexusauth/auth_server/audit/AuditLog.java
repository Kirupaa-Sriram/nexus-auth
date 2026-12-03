package com.nexusauth.auth_server.audit;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "audit_log")
public class AuditLog {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "event_type", nullable = false, length = 64)
    private String eventType;

    @Column
    private String principal;

    @Column(name = "ip_address", length = 64)
    private String ipAddress;

    @Column(length = 1000)
    private String details;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected AuditLog() {}
    public AuditLog(String eventType, String principal, String ip, String details) {
        this.eventType = eventType;
        this.principal = principal;
        this.ipAddress = ip;
        this.details = details;
    }
}
