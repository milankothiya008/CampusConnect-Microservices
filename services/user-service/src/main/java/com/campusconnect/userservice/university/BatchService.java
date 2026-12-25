package com.campusconnect.userservice.university;

import com.campusconnect.userservice.audit.AuditAction;
import com.campusconnect.userservice.audit.AuditLog;
import com.campusconnect.userservice.audit.AuditTargetType;
import com.campusconnect.userservice.common.error.BusinessException;
import com.campusconnect.userservice.common.error.ErrorCode;
import com.campusconnect.userservice.university.dto.BatchResponse;
import com.campusconnect.userservice.university.dto.CreateBatchRequest;
import com.campusconnect.userservice.university.dto.UpdateBatchRequest;
import com.campusconnect.userservice.user.CurrentUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/** Batches: listed by everyone, managed by the admin (SRS R2.1). Same rules as {@link DepartmentService}. */
@Service
@RequiredArgsConstructor
public class BatchService {

    private final BatchRepository batches;
    private final ReferenceDataMapper mapper;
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

        Batch batch = Batch.create(request.code(), label);
        try {
            batch = batches.insert(batch);
        } catch (DuplicateKeyException codeTaken) {
            throw new BusinessException(ErrorCode.BATCH_ALREADY_EXISTS);
        }
        auditLog.recordChange(currentUser.getCurrentUserId(), AuditAction.BATCH_CREATED,
                AuditTargetType.BATCH, batch.getCode(), null, batch.describeState());
        return mapper.toResponse(batch);
    }

    public BatchResponse update(String code, UpdateBatchRequest request) {
        Batch batch = batches.findByCode(code).orElse(null);
        if (batch == null) {
            throw new BusinessException(ErrorCode.BATCH_NOT_FOUND);
        }

        String before = batch.describeState();
        batch.update(request.label(), request.active());
        batch = batches.save(batch);

        String after = batch.describeState();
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
}
