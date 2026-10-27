package com.mcqplatform.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TopicPerformanceDto {
    private String topic;
    private int testsTaken;
    private int totalQuestions;
    private int correctAnswers;
    private double accuracyPercentage;
    private String masteryLevel; // MASTER, PROFICIENT, NEEDS_IMPROVEMENT
}
