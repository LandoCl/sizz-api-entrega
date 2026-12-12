package com.zigzag.sizz.config;

import java.net.URI;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

import com.zigzag.sizz.common.service.LocalStorageService;
import com.zigzag.sizz.common.service.S3StorageService;
import com.zigzag.sizz.common.service.StorageService;

import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.BucketAlreadyExistsException;
import software.amazon.awssdk.services.s3.model.CreateBucketRequest;
import jakarta.annotation.PostConstruct;

/**
 * Configuración del servicio de almacenamiento.
 * Soporta almacenamiento Local (en subdirectorios) y S3 (RustFS) con separación por buckets clasificados.
 */
@Configuration
public class StorageConfig {

    // ==========================================
    // ALMACENAMIENTO LOCAL (sizz.storage.mode=local)
    // ==========================================

    @Bean
    @Primary
    @ConditionalOnProperty(name = "sizz.storage.mode", havingValue = "local", matchIfMissing = true)
    public StorageService localStorageService(
            @Value("${sizz.storage.local-path:/var/lib/sizz/uploads}") String storagePath) {
        return new LocalStorageService(storagePath);
    }

    @Bean("scholarshipStorageService")
    @ConditionalOnProperty(name = "sizz.storage.mode", havingValue = "local", matchIfMissing = true)
    public StorageService scholarshipLocalStorageService(
            @Value("${sizz.storage.local-path.scholarships:${sizz.storage.local-path:/var/lib/sizz/uploads}}") String storagePath) {
        return new LocalStorageService(storagePath);
    }

    @Bean("publicImagesStorageService")
    @ConditionalOnProperty(name = "sizz.storage.mode", havingValue = "local", matchIfMissing = true)
    public StorageService publicImagesLocalStorageService(
            @Value("${sizz.storage.local-path.public-images:/var/lib/sizz/uploads/public-images}") String storagePath) {
        return new LocalStorageService(storagePath);
    }

    @Bean("profilePhotosStorageService")
    @ConditionalOnProperty(name = "sizz.storage.mode", havingValue = "local", matchIfMissing = true)
    public StorageService profilePhotosLocalStorageService(
            @Value("${sizz.storage.local-path.profile-photos:/var/lib/sizz/uploads/profile-photos}") String storagePath) {
        return new LocalStorageService(storagePath);
    }

    @Bean("identificationDocsStorageService")
    @ConditionalOnProperty(name = "sizz.storage.mode", havingValue = "local", matchIfMissing = true)
    public StorageService identificationDocsLocalStorageService(
            @Value("${sizz.storage.local-path.identification-docs:/var/lib/sizz/uploads/identification-documents}") String storagePath) {
        return new LocalStorageService(storagePath);
    }

    @Bean("reservationDocsStorageService")
    @ConditionalOnProperty(name = "sizz.storage.mode", havingValue = "local", matchIfMissing = true)
    public StorageService reservationDocsLocalStorageService(
            @Value("${sizz.storage.local-path.reservation-docs:/var/lib/sizz/uploads/reservation-documents}") String storagePath) {
        return new LocalStorageService(storagePath);
    }

    @Bean("eventDocsStorageService")
    @ConditionalOnProperty(name = "sizz.storage.mode", havingValue = "local", matchIfMissing = true)
    public StorageService eventDocsLocalStorageService(
            @Value("${sizz.storage.local-path.event-docs:/var/lib/sizz/uploads/event-documents}") String storagePath) {
        return new LocalStorageService(storagePath);
    }

    @Bean("reservationAdminDocsStorageService")
    @ConditionalOnProperty(name = "sizz.storage.mode", havingValue = "local", matchIfMissing = true)
    public StorageService reservationAdminDocsLocalStorageService(
            @Value("${sizz.storage.local-path.reservation-admin-docs:/var/lib/sizz/uploads/reservation-admin-documents}") String storagePath) {
        return new LocalStorageService(storagePath);
    }

    @Bean("documentsStorageService")
    @ConditionalOnProperty(name = "sizz.storage.mode", havingValue = "local", matchIfMissing = true)
    public StorageService documentsLocalStorageService(
            @Value("${sizz.storage.local-path.documents:/var/lib/sizz/uploads/sizz-documents}") String storagePath) {
        return new LocalStorageService(storagePath);
    }

    @Bean("officialDocumentsStorageService")
    @ConditionalOnProperty(name = "sizz.storage.mode", havingValue = "local", matchIfMissing = true)
    public StorageService officialDocumentsLocalStorageService(
            @Value("${sizz.storage.local-path.official-documents:/var/lib/sizz/uploads/sizz-official-documents}") String storagePath) {
        return new LocalStorageService(storagePath);
    }

    // ==========================================
    // ALMACENAMIENTO S3 / RustFS (sizz.storage.mode=s3)
    // ==========================================

    @Bean
    @ConditionalOnProperty(name = "sizz.storage.mode", havingValue = "s3")
    public S3Client s3Client(
            @Value("${sizz.storage.s3.endpoint:http://rustfs:9000}") String endpoint,
            @Value("${sizz.storage.s3.access-key:}") String accessKey,
            @Value("${sizz.storage.s3.secret-key:}") String secretKey) {
        return S3Client.builder()
                .endpointOverride(URI.create(endpoint))
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(accessKey, secretKey)))
                .region(Region.US_EAST_1)
                .forcePathStyle(true)
                .build();
    }

    @Bean
    @Primary
    @ConditionalOnProperty(name = "sizz.storage.mode", havingValue = "s3")
    public StorageService s3StorageService(
            S3Client s3Client,
            @Value("${sizz.storage.s3.bucket.default:${sizz.storage.s3.bucket:sizz-uploads}}") String defaultBucket) {
        return new S3StorageService(s3Client, defaultBucket);
    }

    @Bean("scholarshipStorageService")
    @ConditionalOnProperty(name = "sizz.storage.mode", havingValue = "s3")
    public StorageService scholarshipS3StorageService(
            S3Client s3Client,
            @Value("${sizz.storage.s3.bucket.scholarships:sizz-scholarships}") String bucket) {
        return new S3StorageService(s3Client, bucket);
    }

    @Bean("publicImagesStorageService")
    @ConditionalOnProperty(name = "sizz.storage.mode", havingValue = "s3")
    public StorageService publicImagesS3StorageService(
            S3Client s3Client,
            @Value("${sizz.storage.s3.bucket.public-images:sizz-public-images}") String bucket) {
        return new S3StorageService(s3Client, bucket);
    }

    @Bean("profilePhotosStorageService")
    @ConditionalOnProperty(name = "sizz.storage.mode", havingValue = "s3")
    public StorageService profilePhotosS3StorageService(
            S3Client s3Client,
            @Value("${sizz.storage.s3.bucket.profile-photos:sizz-profile-photos}") String bucket) {
        return new S3StorageService(s3Client, bucket);
    }

    @Bean("identificationDocsStorageService")
    @ConditionalOnProperty(name = "sizz.storage.mode", havingValue = "s3")
    public StorageService identificationDocsS3StorageService(
            S3Client s3Client,
            @Value("${sizz.storage.s3.bucket.identification-docs:sizz-identification-documents}") String bucket) {
        return new S3StorageService(s3Client, bucket);
    }

    @Bean("reservationDocsStorageService")
    @ConditionalOnProperty(name = "sizz.storage.mode", havingValue = "s3")
    public StorageService reservationDocsS3StorageService(
            S3Client s3Client,
            @Value("${sizz.storage.s3.bucket.reservation-docs:sizz-reservation-documents}") String bucket) {
        return new S3StorageService(s3Client, bucket);
    }

    @Bean("eventDocsStorageService")
    @ConditionalOnProperty(name = "sizz.storage.mode", havingValue = "s3")
    public StorageService eventDocsS3StorageService(
            S3Client s3Client,
            @Value("${sizz.storage.s3.bucket.event-docs:sizz-event-documents}") String bucket) {
        return new S3StorageService(s3Client, bucket);
    }

    @Bean("reservationAdminDocsStorageService")
    @ConditionalOnProperty(name = "sizz.storage.mode", havingValue = "s3")
    public StorageService reservationAdminDocsS3StorageService(
            S3Client s3Client,
            @Value("${sizz.storage.s3.bucket.reservation-admin-docs:sizz-reservation-admin-documents}") String bucket) {
        return new S3StorageService(s3Client, bucket);
    }

    @Bean("documentsStorageService")
    @ConditionalOnProperty(name = "sizz.storage.mode", havingValue = "s3")
    public StorageService documentsS3StorageService(
            S3Client s3Client,
            @Value("${sizz.storage.s3.bucket.documents:sizz-documents}") String bucketName) {
        return new S3StorageService(s3Client, bucketName);
    }

    @Bean("officialDocumentsStorageService")
    @ConditionalOnProperty(name = "sizz.storage.mode", havingValue = "s3")
    public StorageService officialDocumentsS3StorageService(
            S3Client s3Client,
            @Value("${sizz.storage.s3.bucket.official-documents:sizz-official-documents}") String bucketName) {
        return new S3StorageService(s3Client, bucketName);
    }

    // ==========================================
    // AUTO-CREACIÓN DE BUCKETS EN EL INICIO
    // ==========================================

    @Bean
    @ConditionalOnProperty(name = "sizz.storage.mode", havingValue = "s3")
    public S3BucketInitializer s3BucketInitializer(
            S3Client s3Client,
            @Value("${sizz.storage.s3.bucket.default:${sizz.storage.s3.bucket:sizz-uploads}}") String defaultBucket,
            @Value("${sizz.storage.s3.bucket.scholarships:sizz-scholarships}") String scholarshipBucket,
            @Value("${sizz.storage.s3.bucket.public-images:sizz-public-images}") String publicImagesBucket,
            @Value("${sizz.storage.s3.bucket.profile-photos:sizz-profile-photos}") String profilePhotosBucket,
            @Value("${sizz.storage.s3.bucket.identification-docs:sizz-identification-documents}") String idDocsBucket,
            @Value("${sizz.storage.s3.bucket.reservation-docs:sizz-reservation-documents}") String reservationDocsBucket,
            @Value("${sizz.storage.s3.bucket.event-docs:sizz-event-documents}") String eventDocsBucket,
            @Value("${sizz.storage.s3.bucket.reservation-admin-docs:sizz-reservation-admin-documents}") String reservationAdminBucket,
            @Value("${sizz.storage.s3.bucket.documents:sizz-documents}") String documentsBucket,
            @Value("${sizz.storage.s3.bucket.official-documents:sizz-official-documents}") String officialDocumentsBucket) {
        return new S3BucketInitializer(s3Client, List.of(
                defaultBucket,
                scholarshipBucket,
                publicImagesBucket,
                profilePhotosBucket,
                idDocsBucket,
                reservationDocsBucket,
                eventDocsBucket,
                reservationAdminBucket,
                documentsBucket,
                officialDocumentsBucket
        ));
    }

    public static class S3BucketInitializer {
        private final S3Client s3Client;
        private final List<String> buckets;

        public S3BucketInitializer(S3Client s3Client, List<String> buckets) {
            this.s3Client = s3Client;
            this.buckets = buckets;
        }

        @PostConstruct
        public void initBuckets() {
            for (String bucket : buckets) {
                try {
                    s3Client.createBucket(CreateBucketRequest.builder().bucket(bucket).build());
                } catch (BucketAlreadyExistsException e) {
                    // El bucket ya existe, continuar normalmente
                } catch (Exception e) {
                    // Log o ignorar si el servicio ya cuenta con el bucket
                }
            }
        }
    }
}
