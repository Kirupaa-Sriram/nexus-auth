package com.nexusauth.notes.storage;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties(prefix = "app.storage")
public record StorageProperties(int maxAttachmentsPerNote, List<String> allowedContentTypes, S3 s3) {

    public StorageProperties {
        if (maxAttachmentsPerNote <= 0) maxAttachmentsPerNote = 10;
        allowedContentTypes = (allowedContentTypes == null || allowedContentTypes.isEmpty())
                ? List.of("image/png", "image/jpeg", "application/pdf", "text/plain")
                : allowedContentTypes.stream().map(String::toLowerCase).toList();
    }

    /**
     * @param endpoint  blank = real AWS S3. Set to the LocalStack URL in dev (path-style access is then enabled).
     * @param accessKey blank = default AWS credential chain (env, profile, IAM role). Only dev sets dummy values for LocalStack.
     */
    public record S3(String bucket, String region, String endpoint, String accessKey, String secretKey, boolean createBucket) {}
}
