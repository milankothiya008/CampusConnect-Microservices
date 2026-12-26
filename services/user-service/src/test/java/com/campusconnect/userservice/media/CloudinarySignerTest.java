package com.campusconnect.userservice.media;

import com.campusconnect.userservice.common.error.BusinessException;
import com.campusconnect.userservice.common.error.ErrorCode;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Plain unit tests: no Spring, no Cloudinary. */
class CloudinarySignerTest {

    @Test
    void signsLikeCloudinarysOwnDocumentedExample() {
        // https://cloudinary.com/documentation/authentication_signatures (API secret "abcd")
        Map<String, String> parameters = Map.of(
                "timestamp", "1315060510",
                "public_id", "sample_image",
                "eager", "w_400,h_300,c_pad|w_260,h_200,c_crop");

        assertThat(CloudinarySigner.sign(parameters, "abcd")).isEqualTo("bfd09f95f331f558cbd1320e67aa8d488770583e");
    }

    @Test
    void acceptsOnlyTheExactSignedUpload() {
        // sha1("public_id=campusconnect/avatars/abc123&version=1712345678" + "abcd"), computed with sha1sum
        String signature = "0ac1a273fbda59a8d59ecad90205d1ccc220fe46";

        assertThat(CloudinarySigner.isGenuineUpload("campusconnect/avatars/abc123", 1712345678L, signature, "abcd")).isTrue();
        assertThat(CloudinarySigner.isGenuineUpload("campusconnect/avatars/xyz789", 1712345678L, signature, "abcd")).isFalse();
        assertThat(CloudinarySigner.isGenuineUpload("campusconnect/avatars/abc123", 1712345679L, signature, "abcd")).isFalse();
        assertThat(CloudinarySigner.isGenuineUpload("campusconnect/avatars/abc123", 1712345678L, signature, "other")).isFalse();
    }

    @Test
    void withoutACloudinaryAccountPhotosAreUnavailableAndTheSecretIsNeverPrinted() {
        CloudinaryProperties none = new CloudinaryProperties("", "", "");
        AvatarService avatars = new AvatarService(none, null, null, null, null);

        assertThat(none.isConfigured()).isFalse();
        assertThatThrownBy(() -> avatars.createUploadTicket())
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.errorCode()).isEqualTo(ErrorCode.MEDIA_NOT_CONFIGURED));
        assertThat(new CloudinaryProperties("c", "k", "s3cr3t").toString()).doesNotContain("s3cr3t");
    }
}
