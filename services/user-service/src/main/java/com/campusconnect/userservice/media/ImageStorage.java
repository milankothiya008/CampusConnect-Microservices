package com.campusconnect.userservice.media;

/**
 * Where uploaded images live (a port, like the mailer in F01 D10). Production: Cloudinary.
 * Tests: a fake that records what would have been deleted.
 */
public interface ImageStorage {

    /** Deletes an image. Best effort: a failure is logged, never shown to the user. */
    void delete(String publicId);
}
