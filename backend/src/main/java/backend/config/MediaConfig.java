package backend.config;

import backend.media.MediaObjectStore;
import backend.media.NoOpMediaObjectStore;
import backend.media.S3MediaObjectStore;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3ClientBuilder;

import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;

/**
 * Media download client and object store. S3 is optional so the context starts
 * without write credentials; generation then no-ops.
 */
@Configuration
public class MediaConfig {

    /**
     * HTTP client used to fetch the public original before Thumbnailator runs.
     *
     * @param properties connect/read timeout for the original download
     * @return RestClient dedicated to media downloads
     */
    @Bean
    public RestClient mediaDownloadRestClient(MediaStorageProperties properties) {
        Duration timeout = properties.getDownloadTimeout();
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(timeout)
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(timeout);
        return RestClient.builder()
                .requestFactory(requestFactory)
                .build();
    }

    /**
     * Writable S3 store when bucket and region are set; otherwise a no-op store.
     *
     * @param properties              bucket, region, optional MinIO endpoint
     * @param mediaDownloadRestClient public-URL GET for originals
     * @return object store used by variant generation
     */
    @Bean
    public MediaObjectStore mediaObjectStore(
            MediaStorageProperties properties,
            @Qualifier("mediaDownloadRestClient") RestClient mediaDownloadRestClient) {
        if (!properties.isS3WriteConfigured()) {
            return new NoOpMediaObjectStore();
        }
        return new S3MediaObjectStore(s3Client(properties), mediaDownloadRestClient, properties);
    }

    private static S3Client s3Client(MediaStorageProperties properties) {
        MediaStorageProperties.S3Properties s3 = properties.getS3();
        S3ClientBuilder builder = S3Client.builder()
                .region(Region.of(s3.getRegion()))
                .credentialsProvider(DefaultCredentialsProvider.create());
        if (s3.getEndpoint() != null && !s3.getEndpoint().isBlank()) {
            builder.endpointOverride(URI.create(s3.getEndpoint()))
                    .forcePathStyle(true);
        }
        return builder.build();
    }
}
