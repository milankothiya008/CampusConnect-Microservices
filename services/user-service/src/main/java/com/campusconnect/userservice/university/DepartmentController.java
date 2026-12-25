package com.campusconnect.userservice.university;

import com.campusconnect.userservice.common.api.ApiResponse;
import com.campusconnect.userservice.university.dto.CreateDepartmentRequest;
import com.campusconnect.userservice.university.dto.DepartmentResponse;
import com.campusconnect.userservice.university.dto.UpdateDepartmentRequest;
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

/**
 * {@code /api/v1/departments}: any signed-in user. {@code /api/v1/admin/departments}: the admin only
 * (SecurityConfig). Departments are found by code, the id every service uses (F01 D4).
 */
@RestController
@RequiredArgsConstructor
public class DepartmentController {

    private final DepartmentService departmentService;

    @GetMapping("/api/v1/departments")
    public ApiResponse<List<DepartmentResponse>> listActive() {
        return ApiResponse.of("Departments loaded.", departmentService.listActive());
    }

    @GetMapping("/api/v1/admin/departments")
    public ApiResponse<List<DepartmentResponse>> listAll() {
        return ApiResponse.of("Departments loaded.", departmentService.listAll());
    }

    @PostMapping("/api/v1/admin/departments")
    public ResponseEntity<ApiResponse<DepartmentResponse>> create(@Valid @RequestBody CreateDepartmentRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.of("Department created.", departmentService.create(request)));
    }

    @PatchMapping("/api/v1/admin/departments/{code}")
    public ApiResponse<DepartmentResponse> update(@PathVariable String code,
                                                  @Valid @RequestBody UpdateDepartmentRequest request) {
        return ApiResponse.of("Department updated.", departmentService.update(code, request));
    }
}
