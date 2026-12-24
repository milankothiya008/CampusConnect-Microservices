
package com.campusconnect.userservice.common.persistence;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import lombok.NoArgsConstructor;
import lombok.AccessLevel;

import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.mongodb.core.mapping.Field;

import java.time.LocalDateTime;

@Getter
@Setter
@SuperBuilder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public abstract class BaseEntity {

    @CreatedDate
    @Field(value = "created_at", write = Field.Write.NON_NULL)
    private LocalDateTime createdAt;

    @LastModifiedDate
    @Field(value = "updated_at", write = Field.Write.NON_NULL)
    private LocalDateTime updatedAt;

    @CreatedBy
    @Field(value = "created_by", write = Field.Write.NON_NULL)
    private String createdBy;

    @LastModifiedBy
    @Field(value = "updated_by", write = Field.Write.NON_NULL)
    private String updatedBy;
}
