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
@Document("batches")
public class Batch extends BaseEntity {

    @Id
    private String id;

    @Indexed(unique = true)
    private String code;

    private String label;

    @Field("is_active")
    private boolean active;

    public static Batch create(String code, String label) {
        Batch batch = new Batch();
        batch.code = code;
        batch.label = label;
        batch.active = true;
        return batch;
    }

    public void update(String label, Boolean active) {
        if (label != null) {
            this.label = label;
        }
        if (active != null) {
            this.active = active;
        }
    }

    public String describeForAudit() {
        return label + (active ? ", active" : ", inactive");
    }
}
