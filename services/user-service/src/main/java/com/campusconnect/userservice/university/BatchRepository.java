package com.campusconnect.userservice.university;

import org.springframework.data.mongodb.repository.MongoRepository;

public interface BatchRepository extends MongoRepository<Batch, String> {

    boolean existsByCodeAndActiveTrue(String code);
}
