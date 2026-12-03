package com.nexusauth.auth_server.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class RefreshTokenCleanupJob {
    private static final Logger log = LoggerFactory.getLogger(RefreshTokenCleanupJob.class);
    private final RefreshTokenService service;
    public RefreshTokenCleanupJob(RefreshTokenService service) { this.service = service; }

    @Scheduled(cron = "0 0 3 * * *")
    public void purge() { log.info("Purged {} expired refresh tokens", service.purgeExpired()); }
}
