
package com.campusconnect.userservice.user;

import com.campusconnect.userservice.common.persistence.BaseEntity;


import lombok.*;
import lombok.experimental.SuperBuilder;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;

@Getter
@Setter
@SuperBuilder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Document(collection = "user_blocks")
@CompoundIndex(
        name = "unique_user_block",
        def = "{'blocker_user_id': 1, 'blocked_user_id': 1}",
        unique = true
)
public class UserBlock extends BaseEntity {

    @Id
    private String id;

    @Field("blocker_user_id")
    private String blockerUserId;

    @Field("blocked_user_id")
    private String blockedUserId;
}
