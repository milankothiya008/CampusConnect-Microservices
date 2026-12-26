package com.campusconnect.userservice.university;

import com.campusconnect.userservice.common.persistence.BaseEntity;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;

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

    public static Department create(String code, String name) {
        Department department = new Department();
        department.code = code;
        department.name = name;
        department.active = true;
        return department;
    }

    public void update(String name, Boolean active) {
        if (name != null) {
            this.name = name;
        }
        if (active != null) {
            this.active = active;
        }
    }

    public String describeForAudit() {
        return name + (active ? ", active" : ", inactive");
    }
}
