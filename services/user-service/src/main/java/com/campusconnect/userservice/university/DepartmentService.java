package com.campusconnect.userservice.university;

import com.campusconnect.userservice.audit.AuditAction;
import com.campusconnect.userservice.audit.AuditLog;
import com.campusconnect.userservice.audit.AuditTargetType;
import com.campusconnect.userservice.common.error.BusinessException;
import com.campusconnect.userservice.common.error.ErrorCode;
import com.campusconnect.userservice.university.dto.CreateDepartmentRequest;
import com.campusconnect.userservice.university.dto.DepartmentResponse;
import com.campusconnect.userservice.university.dto.UpdateDepartmentRequest;
import com.campusconnect.userservice.user.CurrentUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Departments: listed by everyone, managed by the admin (SRS R2.1). */
@Service
@RequiredArgsConstructor
public class DepartmentService {

    private final DepartmentRepository departments;
    private final ReferenceDataMapper mapper;
    private final CurrentUserService currentUser;
    private final AuditLog auditLog;

    /** The departments open for registration. */
    public List<DepartmentResponse> listActive() {
        return toResponses(departments.findByActiveTrueOrderByCodeAsc());
    }

    /** Every department, also the inactive ones (admin). */
    public List<DepartmentResponse> listAll() {
        return toResponses(departments.findAllByOrderByCodeAsc());
    }

    public DepartmentResponse create(CreateDepartmentRequest request) {
        Department department = Department.create(request.code(), request.name());
        try {
            department = departments.insert(department);
        } catch (DuplicateKeyException codeTaken) { // the unique index on code decides, even under a race
            throw new BusinessException(ErrorCode.DEPARTMENT_ALREADY_EXISTS);
        }
        auditLog.recordChange(currentUser.getCurrentUserId(), AuditAction.DEPARTMENT_CREATED,
                AuditTargetType.DEPARTMENT, department.getCode(), null, department.describeState());
        return mapper.toResponse(department);
    }

    /** Deactivating stops new registrations only: existing members keep their accounts (SRS R2.1). */
    public DepartmentResponse update(String code, UpdateDepartmentRequest request) {
        Department department = departments.findByCode(code.toUpperCase(Locale.ROOT)).orElse(null);
        if (department == null) {
            throw new BusinessException(ErrorCode.DEPARTMENT_NOT_FOUND);
        }

        String before = department.describeState();
        department.update(request.name(), request.active());
        department = departments.save(department);

        String after = department.describeState();
        if (!after.equals(before)) {
            auditLog.recordChange(currentUser.getCurrentUserId(), AuditAction.DEPARTMENT_UPDATED,
                    AuditTargetType.DEPARTMENT, department.getCode(), before, after);
        }
        return mapper.toResponse(department);
    }

    private List<DepartmentResponse> toResponses(List<Department> found) {
        List<DepartmentResponse> responses = new ArrayList<>();
        for (Department department : found) {
            responses.add(mapper.toResponse(department));
        }
        return responses;
    }
}
