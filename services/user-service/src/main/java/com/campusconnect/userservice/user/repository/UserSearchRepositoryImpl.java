package com.campusconnect.userservice.user.repository;

import com.campusconnect.userservice.common.util.Emails;
import com.campusconnect.userservice.user.model.User;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

@RequiredArgsConstructor
public class UserSearchRepositoryImpl implements UserSearchRepository {

    private final MongoTemplate mongo;

    @Override
    public Page<User> search(UserFilter filter, Pageable pageable) {
        List<Criteria> conditions = new ArrayList<>();
        conditions.add(Criteria.where("deleted").is(false));

        if (StringUtils.hasText(filter.nameContains())) {
            conditions.add(contains("name", filter.nameContains()));
        }
        if (StringUtils.hasText(filter.nameOrEmailContains())) {
            conditions.add(new Criteria().orOperator(
                    contains("name", filter.nameOrEmailContains()),
                    contains("email", filter.nameOrEmailContains())));
        }
        if (StringUtils.hasText(filter.email())) {
            conditions.add(Criteria.where("email").is(Emails.normalize(filter.email())));
        }
        if (filter.roles() != null) {
            conditions.add(Criteria.where("role").in(filter.roles()));
        }
        List<String> departmentCodes = upperCaseCodes(filter.departmentCodes());
        if (!departmentCodes.isEmpty()) {
            conditions.add(Criteria.where("departmentCode").in(departmentCodes));
        }
        if (filter.active() != null) {
            conditions.add(Criteria.where("active").is(filter.active()));
        }

        Query query = new Query(new Criteria().andOperator(conditions));
        long total = mongo.count(query, User.class);
        List<User> found = mongo.find(query.with(pageable), User.class);
        return new PageImpl<>(found, pageable, total);
    }

    private static Criteria contains(String field, String text) {
        return Criteria.where(field).regex(Pattern.quote(text.trim()), "i");
    }

    private static List<String> upperCaseCodes(List<String> codes) {
        List<String> upperCase = new ArrayList<>();
        if (codes == null) {
            return upperCase;
        }
        for (String code : codes) {
            if (StringUtils.hasText(code)) {
                upperCase.add(code.trim().toUpperCase(Locale.ROOT));
            }
        }
        return upperCase;
    }
}
