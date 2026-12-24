package com.campusconnect.userservice.university;

import com.campusconnect.userservice.common.persistence.BaseEntity;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;

/** A batch of students, identified by the two-digit year of admission (e.g. {@code 24}) used in their emails. */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Document("batches")
public class Batch extends BaseEntity {

    @Id
    private String id;

    @Indexed(unique = true)
    private String code;

    private String label;

    @Field("is_active")
    private boolean active;
}
