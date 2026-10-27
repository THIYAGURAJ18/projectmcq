package com.mcqplatform.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SessionHistoryDto {
    private Long sessionId;
    private String topic;
    private Integer score;
    private Integer totalQuestions;
    private Double percentage;
    private String status;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private Long durationSeconds;
}
