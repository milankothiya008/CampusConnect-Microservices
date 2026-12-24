package com.campusconnect.userservice.university;

import org.springframework.data.mongodb.repository.MongoRepository;

public interface DepartmentRepository extends MongoRepository<Department, String> {

    boolean existsByCodeAndActiveTrue(String code);
}
