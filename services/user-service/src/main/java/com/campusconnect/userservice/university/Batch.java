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

    /** A new, active batch, e.g. code {@code 27} and label {@code Batch 2027}. */
    public static Batch create(String code, String label) {
        Batch batch = new Batch();
        batch.code = code;
        batch.label = label;
        batch.active = true;
        return batch;
    }

    /** Changes the label and/or the active flag; {@code null} means "leave unchanged". The code never changes. */
    public void update(String label, Boolean active) {
        if (label != null) {
            this.label = label;
        }
        if (active != null) {
            this.active = active;
        }
    }

    /** For the audit log, e.g. {@code "Batch 2024, active"}. */
    public String describeState() {
        return label + (active ? ", active" : ", inactive");
    }
}
