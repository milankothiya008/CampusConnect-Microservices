package com.campusconnect.userservice.user;

import com.campusconnect.userservice.common.api.PageResponse;
import com.campusconnect.userservice.common.api.Paging;
import com.campusconnect.userservice.common.error.BusinessException;
import com.campusconnect.userservice.common.error.ErrorCode;
import com.campusconnect.userservice.user.dto.PublicProfileResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** Other people: search by name (SRS R1.9) and public profiles (R1.8). Only public fields, ever. */
@Service
@RequiredArgsConstructor
public class PeopleService {

    /** One letter would match nearly everyone: that is a list of all students, not a search. */
    private static final int MIN_SEARCH_LENGTH = 2;

    private final UserRepository users;
    private final UserMapper mapper;

    public PageResponse<PublicProfileResponse> searchByName(String name, int page, int size) {
        String text = name == null ? "" : name.trim();
        if (text.length() < MIN_SEARCH_LENGTH) {
            throw new BusinessException(ErrorCode.INVALID_PARAMETER, "Enter at least 2 letters of the name.");
        }

        Page<User> found = users.searchPeopleByName(Pattern.quote(text), Paging.of(page, size, Sort.by("name")));
        List<PublicProfileResponse> items = new ArrayList<>();
        for (User user : found.getContent()) {
            items.add(mapper.toPublicProfile(user));
        }
        return PageResponse.of(items, found);
    }

    /** The admin and deactivated accounts have no public profile: the same 404 as "no such user". */
    public PublicProfileResponse getProfile(String userId) {
        User user = users.findByIdAndDeletedFalse(userId).orElse(null);
        if (user == null || !user.isActive() || user.getRole() == Role.ADMIN) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }
        return mapper.toPublicProfile(user);
    }
}
