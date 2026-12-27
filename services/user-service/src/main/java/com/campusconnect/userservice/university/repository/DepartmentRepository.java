package com.campusconnect.userservice.university.repository;

import com.campusconnect.userservice.university.model.Department;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

public interface DepartmentRepository extends MongoRepository<Department, String> {

    boolean existsByCodeAndActiveTrue(String code);

    Optional<Department> findByCode(String code);

    List<Department> findAllByOrderByCodeAsc();

    List<Department> findByActiveTrueOrderByCodeAsc();
}
