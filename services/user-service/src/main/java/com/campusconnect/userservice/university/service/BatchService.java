package com.campusconnect.userservice.university.service;

import com.campusconnect.userservice.audit.model.AuditAction;
import com.campusconnect.userservice.audit.model.AuditTargetType;
import com.campusconnect.userservice.audit.service.AuditLog;
import com.campusconnect.userservice.common.error.BusinessException;
import com.campusconnect.userservice.common.error.ErrorCode;
import com.campusconnect.userservice.university.dto.BatchResponse;
import com.campusconnect.userservice.university.dto.CreateBatchRequest;
import com.campusconnect.userservice.university.dto.UpdateBatchRequest;
import com.campusconnect.userservice.university.mapper.DepartmentBatchMapper;
import com.campusconnect.userservice.university.model.Batch;
import com.campusconnect.userservice.university.repository.BatchRepository;
import com.campusconnect.userservice.user.service.CurrentUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class BatchService {

    private final BatchRepository batches;
    private final DepartmentBatchMapper mapper;
    private final CurrentUserService currentUser;
    private final AuditLog auditLog;

    public List<BatchResponse> listActive() {
        return toResponses(batches.findByActiveTrueOrderByCodeAsc());
    }

    public List<BatchResponse> listAll() {
        return toResponses(batches.findAllByOrderByCodeAsc());
    }

    public BatchResponse create(CreateBatchRequest request) {
        String label = request.label();
        if (label == null || label.isBlank()) {
            label = "Batch 20" + request.code();
        }

        Batch batch = new Batch();
        batch.setCode(request.code());
        batch.setLabel(label);
        batch.setActive(true);
        try {
            batch = batches.insert(batch);
        } catch (DuplicateKeyException codeTaken) {
            throw new BusinessException(ErrorCode.BATCH_ALREADY_EXISTS);
        }
        auditLog.recordChange(currentUser.getCurrentUserId(), AuditAction.BATCH_CREATED,
                AuditTargetType.BATCH, batch.getCode(), null, describeForAudit(batch));
        return mapper.toResponse(batch);
    }

    public BatchResponse update(String code, UpdateBatchRequest request) {
        Batch batch = batches.findByCode(code).orElse(null);
        if (batch == null) {
            throw new BusinessException(ErrorCode.BATCH_NOT_FOUND);
        }

        String before = describeForAudit(batch);
        if (request.label() != null) {
            batch.setLabel(request.label());
        }
        if (request.active() != null) {
            batch.setActive(request.active());
        }
        batch = batches.save(batch);

        String after = describeForAudit(batch);
        if (!after.equals(before)) {
            auditLog.recordChange(currentUser.getCurrentUserId(), AuditAction.BATCH_UPDATED,
                    AuditTargetType.BATCH, batch.getCode(), before, after);
        }
        return mapper.toResponse(batch);
    }

    private List<BatchResponse> toResponses(List<Batch> found) {
        List<BatchResponse> responses = new ArrayList<>();
        for (Batch batch : found) {
            responses.add(mapper.toResponse(batch));
        }
        return responses;
    }

    private static String describeForAudit(Batch batch) {
        if (batch.isActive()) {
            return batch.getLabel() + ", active";
        }
        return batch.getLabel() + ", inactive";
    }
}
