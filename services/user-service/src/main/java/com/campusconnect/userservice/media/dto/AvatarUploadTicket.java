package com.campusconnect.userservice.media.dto;

import java.util.Map;

public record AvatarUploadTicket(String uploadUrl, Map<String, String> fields, long expiresInSeconds) {
}
