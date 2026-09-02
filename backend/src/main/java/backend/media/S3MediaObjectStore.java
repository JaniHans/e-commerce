package backend.media;

import backend.config.MediaStorageProperties;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;

import java.util.Optional;

/**
 * S3-backed store: originals are fetched from the public URL, variants are written
 * with PutObject, and backfill uses HeadObject.
 */
public final class S3MediaObjectStore implements MediaObjectStore, DisposableBean {

    private final S3Client s3Client;
    private final RestClient mediaDownloadRestClient;
    private final MediaStorageProperties mediaStorageProperties;

    public S3MediaObjectStore(
            S3Client s3Client,
            RestClient mediaDownloadRestClient,
            MediaStorageProperties mediaStorageProperties) {
        this.s3Client = s3Client;
        this.mediaDownloadRestClient = mediaDownloadRestClient;
        this.mediaStorageProperties = mediaStorageProperties;
    }

    @Override
    public Optional<byte[]> get(String key) {
        if (key == null || key.isBlank()) {
            return Optional.empty();
        }
        try {
            byte[] body = mediaDownloadRestClient.get()
                    .uri(publicUrl(key))
                    .retrieve()
                    .body(byte[].class);
            return body == null || body.length == 0 ? Optional.empty() : Optional.of(body);
        } catch (RestClientException ex) {
            return Optional.empty();
        }
    }

    @Override
    public void put(String key, byte[] bytes, String contentType) {
        PutObjectRequest request = PutObjectRequest.builder()
                .bucket(mediaStorageProperties.getS3().getBucket())
                .key(key)
                .contentType(contentType)
                .build();
        s3Client.putObject(request, RequestBody.fromBytes(bytes));
    }

    @Override
    public boolean exists(String key) {
        try {
            s3Client.headObject(HeadObjectRequest.builder()
                    .bucket(mediaStorageProperties.getS3().getBucket())
                    .key(key)
                    .build());
            return true;
        } catch (NoSuchKeyException ex) {
            return false;
        } catch (S3Exception ex) {
            if (ex.statusCode() == 404) {
                return false;
            }
            throw ex;
        }
    }

    @Override
    public boolean isWritable() {
        return true;
    }

    @Override
    public void destroy() {
        s3Client.close();
    }

    private String publicUrl(String key) {
        String baseUrl = mediaStorageProperties.getPublicBaseUrl();
        if (baseUrl.endsWith("/")) {
            return baseUrl + key;
        }
        return baseUrl + "/" + key;
    }
}
