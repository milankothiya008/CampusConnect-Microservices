package com.campusconnect.userservice.media.dto;

import java.util.Map;

/**
 * Permission to upload one profile photo straight to Cloudinary (SRS S6).
 *
 * <p>The client sends the image as {@code file}, together with every entry of {@code fields}, as
 * multipart/form-data to {@code uploadUrl}. Cloudinary checks the signature: changing any field
 * (another public id, other formats...) makes the upload fail.
 *
 * @param expiresInSeconds Cloudinary refuses a signature whose timestamp is more than 1 hour old
 */
public record AvatarUploadTicket(String uploadUrl, Map<String, String> fields, long expiresInSeconds) {
}
