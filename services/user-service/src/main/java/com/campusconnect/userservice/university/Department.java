
package com.campusconnect.userservice.university;

import com.campusconnect.userservice.common.persistence.SoftDeleteEntity;


import lombok.Getter;
import lombok.Setter;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import lombok.Builder;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;

@Getter
@Setter
@SuperBuilder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Document(collection = "departments")
public class Department extends SoftDeleteEntity {

    @Id
    private String id;

    @Indexed(unique = true)
    @Field("name")
    private String name;

    @Builder.Default
    @Field("is_active")
    private boolean active = true;
}
