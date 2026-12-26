package com.campusconnect.userservice.media;

import com.campusconnect.userservice.common.text.Hashing;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;
import java.util.TreeMap;

final class CloudinarySigner {

    private CloudinarySigner() {
    }

    static String sign(Map<String, String> parameters, String apiSecret) {
        StringBuilder text = new StringBuilder();
        for (Map.Entry<String, String> parameter : new TreeMap<>(parameters).entrySet()) {
            if (!text.isEmpty()) {
                text.append('&');
            }
            text.append(parameter.getKey()).append('=').append(parameter.getValue());
        }
        return Hashing.sha1Hex(text + apiSecret);
    }

    static boolean isGenuineUpload(String publicId, long version, String signature, String apiSecret) {
        String expected = Hashing.sha1Hex("public_id=" + publicId + "&version=" + version + apiSecret);
        return MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8), signature.getBytes(StandardCharsets.UTF_8));
    }
}
