package com.campusconnect.userservice.university.service;

import com.campusconnect.userservice.audit.model.AuditAction;
import com.campusconnect.userservice.audit.model.AuditTargetType;
import com.campusconnect.userservice.audit.service.AuditLog;
import com.campusconnect.userservice.common.error.BusinessException;
import com.campusconnect.userservice.common.error.ErrorCode;
import com.campusconnect.userservice.university.dto.CreateDepartmentRequest;
import com.campusconnect.userservice.university.dto.DepartmentResponse;
import com.campusconnect.userservice.university.dto.UpdateDepartmentRequest;
import com.campusconnect.userservice.university.mapper.DepartmentBatchMapper;
import com.campusconnect.userservice.university.model.Department;
import com.campusconnect.userservice.university.repository.DepartmentRepository;
import com.campusconnect.userservice.user.service.CurrentUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class DepartmentService {

    private final DepartmentRepository departments;
    private final DepartmentBatchMapper mapper;
    private final CurrentUserService currentUser;
    private final AuditLog auditLog;

    public List<DepartmentResponse> listActive() {
        return toResponses(departments.findByActiveTrueOrderByCodeAsc());
    }

    public List<DepartmentResponse> listAll() {
        return toResponses(departments.findAllByOrderByCodeAsc());
    }

    public DepartmentResponse create(CreateDepartmentRequest request) {
        Department department = new Department();
        department.setCode(request.code());
        department.setName(request.name());
        department.setActive(true);
        try {
            department = departments.insert(department);
        } catch (DuplicateKeyException codeTaken) {
            throw new BusinessException(ErrorCode.DEPARTMENT_ALREADY_EXISTS);
        }
        auditLog.recordChange(currentUser.getCurrentUserId(), AuditAction.DEPARTMENT_CREATED,
                AuditTargetType.DEPARTMENT, department.getCode(), null, describeForAudit(department));
        return mapper.toResponse(department);
    }

    public DepartmentResponse update(String code, UpdateDepartmentRequest request) {
        Department department = departments.findByCode(code.toUpperCase(Locale.ROOT)).orElse(null);
        if (department == null) {
            throw new BusinessException(ErrorCode.DEPARTMENT_NOT_FOUND);
        }

        String before = describeForAudit(department);
        if (request.name() != null) {
            department.setName(request.name());
        }
        if (request.active() != null) {
            department.setActive(request.active());
        }
        department = departments.save(department);

        String after = describeForAudit(department);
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

    private static String describeForAudit(Department department) {
        if (department.isActive()) {
            return department.getName() + ", active";
        }
        return department.getName() + ", inactive";
    }
}
