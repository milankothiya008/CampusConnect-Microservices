package com.campusconnect.userservice.university.controller;

import com.campusconnect.userservice.common.api.ApiResponse;
import com.campusconnect.userservice.university.dto.BatchResponse;
import com.campusconnect.userservice.university.dto.CreateBatchRequest;
import com.campusconnect.userservice.university.dto.UpdateBatchRequest;
import com.campusconnect.userservice.university.service.BatchService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class BatchController {

    private final BatchService batchService;

    @GetMapping("/api/v1/batches")
    public ApiResponse<List<BatchResponse>> listActive() {
        return ApiResponse.of("Batches loaded.", batchService.listActive());
    }

    @GetMapping("/api/v1/admin/batches")
    public ApiResponse<List<BatchResponse>> listAll() {
        return ApiResponse.of("Batches loaded.", batchService.listAll());
    }

    @PostMapping("/api/v1/admin/batches")
    public ResponseEntity<ApiResponse<BatchResponse>> create(@Valid @RequestBody CreateBatchRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.of("Batch created.", batchService.create(request)));
    }

    @PatchMapping("/api/v1/admin/batches/{code}")
    public ApiResponse<BatchResponse> update(@PathVariable String code, @Valid @RequestBody UpdateBatchRequest request) {
        return ApiResponse.of("Batch updated.", batchService.update(code, request));
    }
}
