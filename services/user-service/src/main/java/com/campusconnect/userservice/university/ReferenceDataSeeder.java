package com.campusconnect.userservice.university;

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

import java.time.LocalDateTime;
import java.time.Year;

/**
 * Makes sure the configured departments and the recent batches exist, every time the service starts.
 *
 * <p>Safe to run again and again, and on several instances at the same moment:
 * <ul>
 *   <li>"upsert" inserts a department only if its code is missing;</li>
 *   <li>{@code setOnInsert} never overwrites an existing document, so if an admin deactivates a
 *       department, a restart doesn't switch it back on;</li>
 *   <li>if two instances insert the same code at once, the unique index lets one win and the other
 *       gets a {@link DuplicateKeyException}, which simply means "already there".</li>
 * </ul>
 */
@Slf4j
@Component
@RequiredArgsConstructor
class ReferenceDataSeeder implements ApplicationRunner {

    private final UniversityProperties properties;
    private final MongoTemplate mongoTemplate;

    @Override
    public void run(ApplicationArguments args) {
        properties.departments().forEach(department ->
                insertIfMissing(Department.class, department.code(), "name", department.name()));

        // The last N admission years, e.g. 2021-2026 in 2026, the same rule the Node app uses.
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
                .setOnInsert("created_at", LocalDateTime.now());
        try {
            mongoTemplate.upsert(Query.query(Criteria.where("code").is(code)), insertOnly, type);
        } catch (DuplicateKeyException alreadyInsertedByAnotherInstance) {
            // Nothing to do: the document exists, which is all we wanted.
        }
    }
}
