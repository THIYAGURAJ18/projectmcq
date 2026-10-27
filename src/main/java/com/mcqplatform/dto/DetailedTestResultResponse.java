package com.mcqplatform.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DetailedTestResultResponse {
    private Long sessionId;
    private String studentName;
    private String topic;
    private Integer score;
    private Integer totalQuestions;
    private Double percentage;
    private String status;

    private Integer easyCorrect;
    private Integer easyTotal;
    private Integer mediumCorrect;
    private Integer mediumTotal;
    private Integer hardCorrect;
    private Integer hardTotal;
}
