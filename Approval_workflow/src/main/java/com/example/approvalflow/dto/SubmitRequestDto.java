package com.example.approvalflow.dto;

public record SubmitRequestDto(
        String submittedByUserId,
        String reviewerUserId
) {}
