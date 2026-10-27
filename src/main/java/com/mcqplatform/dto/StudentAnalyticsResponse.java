package com.mcqplatform.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StudentAnalyticsResponse {
    private String studentName;
    private String username;
    private String email;
    private LocalDateTime memberSince;
    private String rankTier; // ELITE_SCHOLAR, PROFICIENT_LEARNER, RISING_TALENT, BEGINNER

    // Overall metrics
    private int totalTests;
    private int completedTests;
    private int totalQuestionsAttempted;
    private int totalCorrectAnswers;
    private double overallAccuracyPercentage;
    private double averageScorePerTest;

    // Difficulty Breakdown
    private int easyTotal;
    private int easyCorrect;
    private double easyAccuracy;

    private int mediumTotal;
    private int mediumCorrect;
    private double mediumAccuracy;

    private int hardTotal;
    private int hardCorrect;
    private double hardAccuracy;

    // Topic Performance Breakdown
    private List<TopicPerformanceDto> topicBreakdown;

    // Test History
    private List<SessionHistoryDto> testHistory;

    // Diagnostic Insights & Recommendations
    private List<String> strengths;
    private List<String> weaknesses;
    private List<String> recommendations;
}
