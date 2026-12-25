package com.campusconnect.userservice.university;

import com.campusconnect.userservice.common.persistence.BaseEntity;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;

/**
 * A department, identified by its code (e.g. {@code CE}), the same code that appears in university emails.
 *
 * <p>Other services refer to departments by this code, never by {@link #id}: a code is meaningful
 * everywhere without asking user-service to translate it (F01 decision D4).
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Document("departments")
public class Department extends BaseEntity {

    @Id
    private String id;

    @Indexed(unique = true)
    private String code;

    private String name;

    @Field("is_active")
    private boolean active;

    /** A new, active department. {@code code} must already be in upper case. */
    public static Department create(String code, String name) {
        Department department = new Department();
        department.code = code;
        department.name = name;
        department.active = true;
        return department;
    }

    /**
     * Changes the name and/or the active flag; {@code null} means "leave unchanged".
     * The code never changes: it is part of every email address in the department.
     */
    public void update(String name, Boolean active) {
        if (name != null) {
            this.name = name;
        }
        if (active != null) {
            this.active = active;
        }
    }

    /** For the audit log, e.g. {@code "Computer Engineering, active"}. */
    public String describeState() {
        return name + (active ? ", active" : ", inactive");
    }
}
