package com.campusconnect.userservice.auth.refreshtoken;

import com.campusconnect.userservice.user.User;



public record RotatedRefreshToken(
        User user,
        String rawRefreshToken
) {
}
