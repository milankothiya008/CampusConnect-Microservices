package com.campusconnect.userservice.university;

import com.campusconnect.userservice.common.error.BusinessException;
import com.campusconnect.userservice.common.error.ErrorCode;
import com.campusconnect.userservice.university.email.UniversityIdentity;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** Checks an email-derived identity against the departments and batches that are currently open. */
@Service
@RequiredArgsConstructor
public class ReferenceDataService {

    private final DepartmentRepository departments;
    private final BatchRepository batches;

    public void requireActive(UniversityIdentity identity) {
        if (!departments.existsByCodeAndActiveTrue(identity.departmentCode())) {
            throw new BusinessException(ErrorCode.DEPARTMENT_NOT_ACTIVE,
                    "Department " + identity.departmentCode() + " is not open for registration.");
        }
        if (identity.batchCode() != null && !batches.existsByCodeAndActiveTrue(identity.batchCode())) {
            throw new BusinessException(ErrorCode.BATCH_NOT_ACTIVE,
                    "Batch 20" + identity.batchCode() + " is not open for registration.");
        }
    }
}
