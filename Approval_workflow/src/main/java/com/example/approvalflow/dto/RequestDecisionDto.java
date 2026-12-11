package com.example.approvalflow.dto;

import jakarta.validation.constraints.NotBlank;

public record RequestDecisionDto(
        @NotBlank(message = "Reviewer user ID is required")
        String reviewerUserId,
        String reason
) {}
