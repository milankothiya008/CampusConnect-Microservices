package com.campusconnect.userservice.media;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.net.http.HttpClient;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.TreeMap;

/** Deletes images with Cloudinary's signed "destroy" call. */
@Slf4j
@Component
@RequiredArgsConstructor
class CloudinaryImageStorage implements ImageStorage {

    private static final Duration TIMEOUT = Duration.ofSeconds(10); // never hang a request on Cloudinary

    private final CloudinaryProperties cloudinary;
    private final RestClient http = createHttpClient();

    @Override
    public void delete(String publicId) {
        if (!cloudinary.isConfigured()) {
            return;
        }

        Map<String, String> signed = new TreeMap<>();
        signed.put("invalidate", "true"); // also remove the cached copies from Cloudinary's CDN
        signed.put("public_id", publicId);
        signed.put("timestamp", String.valueOf(Instant.now().getEpochSecond()));

        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        for (Map.Entry<String, String> parameter : signed.entrySet()) {
            form.add(parameter.getKey(), parameter.getValue());
        }
        form.add("api_key", cloudinary.apiKey());
        form.add("signature", CloudinarySigner.sign(signed, cloudinary.apiSecret()));

        try {
            http.post()
                    .uri("https://api.cloudinary.com/v1_1/" + cloudinary.cloudName() + "/image/destroy")
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientException e) {
            // The photo is already gone from the profile; the stored file is replaced by the next upload.
            log.warn("Could not delete image {} from Cloudinary: {}", publicId, e.getMessage());
        }
    }

    private static RestClient createHttpClient() {
        HttpClient client = HttpClient.newBuilder().connectTimeout(TIMEOUT).build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(client);
        requestFactory.setReadTimeout(TIMEOUT);
        return RestClient.builder().requestFactory(requestFactory).build();
    }
}
