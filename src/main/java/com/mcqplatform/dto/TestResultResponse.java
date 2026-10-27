package com.mcqplatform.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TestResultResponse {
    private Long sessionId;
    private String studentName;
    private String topic;
    private Integer score;
    private Integer totalQuestions;
    private String status;
}
