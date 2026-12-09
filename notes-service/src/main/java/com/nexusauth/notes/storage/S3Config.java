package com.nexusauth.notes.storage;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3ClientBuilder;
import software.amazon.awssdk.services.s3.model.CreateBucketRequest;
import software.amazon.awssdk.services.s3.model.HeadBucketRequest;
import software.amazon.awssdk.services.s3.model.NoSuchBucketException;

import java.net.URI;

/**
 * One client definition for both worlds. With no endpoint it talks to real AWS S3 using the default credential
 * chain (IAM role in prod). With an endpoint (LocalStack) it uses path-style addressing.
 */
@Configuration
@EnableConfigurationProperties(StorageProperties.class)
public class S3Config {
    private static final Logger log = LoggerFactory.getLogger(S3Config.class);

    @Bean
    S3Client s3Client(StorageProperties props) {
        StorageProperties.S3 s3 = props.s3();
        S3ClientBuilder builder = S3Client.builder().region(Region.of(s3.region()));

        AwsCredentialsProvider credentials = hasText(s3.accessKey()) && hasText(s3.secretKey())
                ? StaticCredentialsProvider.create(AwsBasicCredentials.create(s3.accessKey(), s3.secretKey()))
                : DefaultCredentialsProvider.builder().build();
        builder.credentialsProvider(credentials);

        if (hasText(s3.endpoint())) {
            builder.endpointOverride(URI.create(s3.endpoint())).forcePathStyle(true);
            log.info("S3 client using custom endpoint {} (path-style)", s3.endpoint());
        }
        return builder.build();
    }

    /** Dev only (app.storage.s3.create-bucket=true): create the bucket in LocalStack if it does not exist. */
    @Bean
    @ConditionalOnProperty(prefix = "app.storage.s3", name = "create-bucket", havingValue = "true")
    ApplicationRunner bucketInitializer(S3Client client, StorageProperties props) {
        return (ApplicationArguments args) -> {
            String bucket = props.s3().bucket();
            try {
                client.headBucket(HeadBucketRequest.builder().bucket(bucket).build());
            } catch (NoSuchBucketException e) {
                client.createBucket(CreateBucketRequest.builder().bucket(bucket).build());
                log.info("Created S3 bucket {}", bucket);
            }
        };
    }

    private static boolean hasText(String s) { return s != null && !s.isBlank(); }
}
