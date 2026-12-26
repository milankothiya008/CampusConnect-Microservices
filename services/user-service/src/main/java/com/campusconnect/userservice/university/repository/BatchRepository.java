package com.campusconnect.userservice.university.repository;

import com.campusconnect.userservice.university.model.Batch;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

public interface BatchRepository extends MongoRepository<Batch, String> {

    boolean existsByCodeAndActiveTrue(String code);

    Optional<Batch> findByCode(String code);

    List<Batch> findAllByOrderByCodeAsc();

    List<Batch> findByActiveTrueOrderByCodeAsc();
}
