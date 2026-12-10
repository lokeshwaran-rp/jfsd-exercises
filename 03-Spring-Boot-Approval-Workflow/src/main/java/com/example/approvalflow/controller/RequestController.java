package com.example.approvalflow.controller;

import com.example.approvalflow.common.ApiResponse;
import com.example.approvalflow.dto.ActorActionDto;
import com.example.approvalflow.dto.CreateRequestDto;
import com.example.approvalflow.dto.RequestDecisionDto;
import com.example.approvalflow.dto.RequestResponseDto;
import com.example.approvalflow.dto.SubmitRequestDto;
import com.example.approvalflow.dto.UpdateRequestDto;
import com.example.approvalflow.enums.RequestCategory;
import com.example.approvalflow.enums.RequestPriority;
import com.example.approvalflow.enums.RequestStatus;
import com.example.approvalflow.service.RequestService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/requests")
public class RequestController {

    private final RequestService requestService;

    public RequestController(RequestService requestService) {
        this.requestService = requestService;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<RequestResponseDto>> create(@Valid @RequestBody CreateRequestDto dto) {
        RequestResponseDto saved = requestService.create(dto);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Request created", saved));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<RequestResponseDto>>> getAll(
            @RequestParam(required = false) RequestStatus status,
            @RequestParam(required = false) RequestCategory category,
            @RequestParam(required = false) RequestPriority priority,
            @RequestParam(required = false) Boolean archived,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {
        return ResponseEntity.ok(ApiResponse.success(
                "Requests fetched",
                requestService.getAll(status, category, priority, archived, page, size)
        ));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<RequestResponseDto>> getById(@PathVariable String id) {
        return ResponseEntity.ok(ApiResponse.success("Request fetched", requestService.getById(id)));
    }

    @GetMapping("/by-user/{userId}")
    public ResponseEntity<ApiResponse<List<RequestResponseDto>>> getByUser(@PathVariable String userId) {
        return ResponseEntity.ok(ApiResponse.success(
                "User requests fetched",
                requestService.getByUser(userId)
        ));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<RequestResponseDto>> updateDraft(
            @PathVariable String id,
            @Valid @RequestBody UpdateRequestDto dto) {
        return ResponseEntity.ok(ApiResponse.success("Draft updated", requestService.updateDraft(id, dto)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<RequestResponseDto>> softDelete(
            @PathVariable String id,
            @RequestParam(required = false) String actorUserId) {
        return ResponseEntity.ok(ApiResponse.success(
                "Request soft-deleted",
                requestService.softDelete(id, actorUserId)
        ));
    }

    @PostMapping("/{id}/submit")
    public ResponseEntity<ApiResponse<RequestResponseDto>> submit(
            @PathVariable String id,
            @RequestBody(required = false) SubmitRequestDto dto) {
        return ResponseEntity.ok(ApiResponse.success("Request submitted", requestService.submit(id, dto)));
    }

    @PostMapping("/{id}/approve")
    public ResponseEntity<ApiResponse<RequestResponseDto>> approve(
            @PathVariable String id,
            @Valid @RequestBody RequestDecisionDto dto) {
        return ResponseEntity.ok(ApiResponse.success("Request approved", requestService.approve(id, dto)));
    }

    @PostMapping("/{id}/reject")
    public ResponseEntity<ApiResponse<RequestResponseDto>> reject(
            @PathVariable String id,
            @Valid @RequestBody RequestDecisionDto dto) {
        return ResponseEntity.ok(ApiResponse.success("Request rejected", requestService.reject(id, dto)));
    }

    @PostMapping("/{id}/escalate")
    public ResponseEntity<ApiResponse<RequestResponseDto>> escalate(
            @PathVariable String id,
            @RequestBody(required = false) ActorActionDto dto) {
        return ResponseEntity.ok(ApiResponse.success("Request escalated", requestService.escalate(id, dto)));
    }

    @PostMapping("/{id}/close")
    public ResponseEntity<ApiResponse<RequestResponseDto>> close(
            @PathVariable String id,
            @RequestBody(required = false) ActorActionDto dto) {
        return ResponseEntity.ok(ApiResponse.success("Request closed", requestService.close(id, dto)));
    }

    @PostMapping("/{id}/archive")
    public ResponseEntity<ApiResponse<RequestResponseDto>> archive(
            @PathVariable String id,
            @RequestBody(required = false) ActorActionDto dto) {
        return ResponseEntity.ok(ApiResponse.success("Request archived", requestService.archive(id, dto)));
    }
}
