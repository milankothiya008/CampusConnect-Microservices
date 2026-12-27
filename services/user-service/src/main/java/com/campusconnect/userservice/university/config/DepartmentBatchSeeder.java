package com.campusconnect.userservice.university.config;

import com.campusconnect.userservice.university.model.Batch;
import com.campusconnect.userservice.university.model.Department;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.Year;

@Slf4j
@Component
@RequiredArgsConstructor
public class DepartmentBatchSeeder implements ApplicationRunner {

    private final UniversityProperties properties;
    private final MongoTemplate mongoTemplate;

    @Override
    public void run(ApplicationArguments args) {
        for (UniversityProperties.DepartmentSeed department : properties.departments()) {
            insertIfMissing(Department.class, department.code(), "name", department.name());
        }

        int currentYear = Year.now().getValue();
        for (int offset = 0; offset < properties.activeBatchYears(); offset++) {
            String code = String.format("%02d", (currentYear - offset) % 100);
            insertIfMissing(Batch.class, code, "label", "Batch " + (currentYear - offset));
        }
        log.info("Reference data ready: {} departments, {} batches",
                properties.departments().size(), properties.activeBatchYears());
    }

    private void insertIfMissing(Class<?> type, String code, String field, String value) {
        Update insertOnly = new Update()
                .setOnInsert(field, value)
                .setOnInsert("is_active", true)
                .setOnInsert("created_at", Instant.now());
        try {
            mongoTemplate.upsert(Query.query(Criteria.where("code").is(code)), insertOnly, type);
        } catch (DuplicateKeyException alreadyInsertedByAnotherInstance) {
        }
    }
}
