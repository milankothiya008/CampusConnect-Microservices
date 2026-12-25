package com.campusconnect.userservice.media;

import com.campusconnect.userservice.common.error.BusinessException;
import com.campusconnect.userservice.common.error.ErrorCode;
import com.campusconnect.userservice.media.dto.AvatarUploadTicket;
import com.campusconnect.userservice.media.dto.ConfirmAvatarRequest;
import com.campusconnect.userservice.user.CurrentUserService;
import com.campusconnect.userservice.user.User;
import com.campusconnect.userservice.user.UserMapper;
import com.campusconnect.userservice.user.UserRepository;
import com.campusconnect.userservice.user.dto.UserResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Map;
import java.util.TreeMap;

/**
 * Profile photos (SRS R1.8, S6), in three steps (F05 D3):
 * <ol>
 *   <li>we sign an upload ticket;</li>
 *   <li>the browser uploads the image straight to Cloudinary: the file never passes through our service;</li>
 *   <li>the browser sends us Cloudinary's signed answer, and we save the photo's URL.</li>
 * </ol>
 */
@Service
@RequiredArgsConstructor
public class AvatarService {

    /** Every user has one fixed public id: a new photo replaces the old one, and nobody can write another's. */
    static final String FOLDER = "campusconnect/avatars/";
    private static final String ALLOWED_FORMATS = "jpg,png,webp";
    /** Cloudinary scales the image down to at most 1024 x 1024 before storing it. */
    private static final String INCOMING_TRANSFORMATION = "c_limit,h_1024,w_1024";
    /** What profiles show: 256 x 256 around the face, in the best format and quality for each browser. */
    private static final String DISPLAY_TRANSFORMATION = "c_fill,g_face,h_256,w_256/f_auto,q_auto";
    private static final long TICKET_VALIDITY_SECONDS = 3600;

    private final CloudinaryProperties cloudinary;
    private final CurrentUserService currentUser;
    private final UserRepository users;
    private final UserMapper userMapper;
    private final ImageStorage imageStorage;

    public AvatarUploadTicket createUploadTicket() {
        requireConfigured();
        User user = currentUser.getCurrentUser();

        Map<String, String> signed = new TreeMap<>();
        signed.put("allowed_formats", ALLOWED_FORMATS);
        signed.put("overwrite", "true");
        signed.put("public_id", publicIdOf(user));
        signed.put("timestamp", String.valueOf(Instant.now().getEpochSecond()));
        signed.put("transformation", INCOMING_TRANSFORMATION);

        Map<String, String> fields = new TreeMap<>(signed);
        fields.put("api_key", cloudinary.apiKey());
        fields.put("signature", CloudinarySigner.sign(signed, cloudinary.apiSecret()));

        String uploadUrl = "https://api.cloudinary.com/v1_1/" + cloudinary.cloudName() + "/image/upload";
        return new AvatarUploadTicket(uploadUrl, fields, TICKET_VALIDITY_SECONDS);
    }

    /** Saves the photo, once Cloudinary's signature proves that it was uploaded for this user. */
    public UserResponse confirmUpload(ConfirmAvatarRequest request) {
        requireConfigured();
        User user = currentUser.getCurrentUser();
        String publicId = publicIdOf(user);

        if (!CloudinarySigner.isGenuineUpload(publicId, request.version(), request.signature(), cloudinary.apiSecret())) {
            throw new BusinessException(ErrorCode.INVALID_UPLOAD);
        }

        // The version in the URL changes with every upload, so browsers and the CDN never show an old photo.
        String avatarUrl = "https://res.cloudinary.com/" + cloudinary.cloudName() + "/image/upload/"
                + DISPLAY_TRANSFORMATION + "/v" + request.version() + "/" + publicId;
        users.setAvatarUrl(user.getId(), avatarUrl);
        return userMapper.toResponse(users.findById(user.getId()).orElseThrow());
    }

    public UserResponse removeAvatar() {
        User user = currentUser.getCurrentUser();
        if (user.getAvatarUrl() != null) {
            users.setAvatarUrl(user.getId(), null);
            imageStorage.delete(publicIdOf(user));
        }
        return userMapper.toResponse(users.findById(user.getId()).orElseThrow());
    }

    private void requireConfigured() {
        if (!cloudinary.isConfigured()) {
            throw new BusinessException(ErrorCode.MEDIA_NOT_CONFIGURED);
        }
    }

    private static String publicIdOf(User user) {
        return FOLDER + user.getId();
    }
}
