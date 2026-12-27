package com.campusconnect.userservice.user.repository;

import com.campusconnect.userservice.user.model.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface UserSearchRepository {

    Page<User> search(UserFilter filter, Pageable pageable);
}
