package com.campusconnect.userservice.university;

import com.campusconnect.userservice.common.persistence.BaseEntity;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;

@Getter
@Setter
@NoArgsConstructor
@Document("departments")
public class Department extends BaseEntity {

    @Id
    private String id;

    @Indexed(unique = true)
    private String code;

    private String name;

    @Field("is_active")
    private boolean active;
}
