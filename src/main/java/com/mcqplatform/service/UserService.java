package com.mcqplatform.service;

import com.mcqplatform.dto.*;
import com.mcqplatform.entity.Question;
import com.mcqplatform.entity.TestAnswer;
import com.mcqplatform.entity.TestSession;
import com.mcqplatform.entity.User;
import com.mcqplatform.repository.QuestionRepository;
import com.mcqplatform.repository.TestAnswerRepository;
import com.mcqplatform.repository.TestSessionRepository;
import com.mcqplatform.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final TestSessionRepository testSessionRepository;
    private final TestAnswerRepository testAnswerRepository;

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        if (request.getName() == null || request.getName().trim().isEmpty()) {
            return AuthResponse.builder().success(false).message("Full name is required.").build();
        }
        if (request.getUsername() == null || request.getUsername().trim().isEmpty()) {
            return AuthResponse.builder().success(false).message("Username is required.").build();
        }
        if (request.getEmail() == null || request.getEmail().trim().isEmpty()) {
            return AuthResponse.builder().success(false).message("Email is required.").build();
        }
        if (request.getPassword() == null || request.getPassword().length() < 6) {
            return AuthResponse.builder().success(false).message("Password must be at least 6 characters.").build();
        }

        String username = request.getUsername().trim();
        String email = request.getEmail().trim().toLowerCase();

        if (userRepository.existsByUsernameIgnoreCase(username)) {
            return AuthResponse.builder().success(false).message("Username already taken. Please choose another.").build();
        }
        if (userRepository.existsByEmailIgnoreCase(email)) {
            return AuthResponse.builder().success(false).message("Email already registered. Please log in.").build();
        }

        User user = User.builder()
                .name(request.getName().trim())
                .username(username)
                .email(email)
                .password(request.getPassword()) // Plain/standard representation for local testing
                .role("STUDENT")
                .createdAt(LocalDateTime.now())
                .build();

        User saved = userRepository.save(user);
        log.info("Registered new student: {} (@{})", saved.getName(), saved.getUsername());

        return AuthResponse.builder()
                .success(true)
                .message("Registration successful!")
                .id(saved.getId())
                .name(saved.getName())
                .username(saved.getUsername())
                .email(saved.getEmail())
                .role(saved.getRole())
                .build();
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        if (request.getUsernameOrEmail() == null || request.getUsernameOrEmail().trim().isEmpty()) {
            return AuthResponse.builder().success(false).message("Username or Email is required.").build();
        }
        if (request.getPassword() == null || request.getPassword().isEmpty()) {
            return AuthResponse.builder().success(false).message("Password is required.").build();
        }

        String input = request.getUsernameOrEmail().trim();
        Optional<User> userOpt = userRepository.findByUsernameIgnoreCase(input);
        if (userOpt.isEmpty()) {
            userOpt = userRepository.findByEmailIgnoreCase(input);
        }

        if (userOpt.isEmpty()) {
            return AuthResponse.builder().success(false).message("Invalid username/email or password.").build();
        }

        User user = userOpt.get();
        if (!user.getPassword().equals(request.getPassword())) {
            return AuthResponse.builder().success(false).message("Invalid username/email or password.").build();
        }

        log.info("User logged in successfully: @{}", user.getUsername());
        return AuthResponse.builder()
                .success(true)
                .message("Login successful!")
                .id(user.getId())
                .name(user.getName())
                .username(user.getUsername())
                .email(user.getEmail())
                .role(user.getRole())
                .build();
    }

    @Transactional(readOnly = true)
    public StudentAnalyticsResponse getStudentAnalytics(String identifier) {
        String cleanId = (identifier != null) ? identifier.trim() : "Student";

        // Try to match registered user
        Optional<User> userOpt = userRepository.findByUsernameIgnoreCase(cleanId);
        if (userOpt.isEmpty()) {
            userOpt = userRepository.findByEmailIgnoreCase(cleanId);
        }

        String displayName = userOpt.map(User::getName).orElse(cleanId);
        String username = userOpt.map(User::getUsername).orElse(cleanId);
        String email = userOpt.map(User::getEmail).orElse(cleanId.contains("@") ? cleanId : cleanId.toLowerCase() + "@student.edu");
        LocalDateTime memberSince = userOpt.map(User::getCreatedAt).orElse(LocalDateTime.now());

        // Find sessions matching studentName (check both username and displayName)
        List<TestSession> allSessions = testSessionRepository.findAll();
        List<TestSession> studentSessions = allSessions.stream()
                .filter(s -> s.getStudentName() != null && (
                        s.getStudentName().equalsIgnoreCase(cleanId) ||
                        s.getStudentName().equalsIgnoreCase(username) ||
                        s.getStudentName().equalsIgnoreCase(displayName)
                ))
                .sorted(Comparator.comparing(TestSession::getStartTime, Comparator.nullsLast(Comparator.reverseOrder())))
                .collect(Collectors.toList());

        int totalTests = studentSessions.size();
        int completedTests = (int) studentSessions.stream().filter(s -> "COMPLETED".equalsIgnoreCase(s.getStatus())).count();

        int totalQuestionsAttempted = 0;
        int totalCorrectAnswers = 0;

        int easyTotal = 0, easyCorrect = 0;
        int mediumTotal = 0, mediumCorrect = 0;
        int hardTotal = 0, hardCorrect = 0;

        Map<String, List<TestSession>> topicSessionMap = new HashMap<>();
        Map<String, Integer> topicTotalQuestions = new HashMap<>();
        Map<String, Integer> topicCorrectQuestions = new HashMap<>();

        List<SessionHistoryDto> historyList = new ArrayList<>();

        for (TestSession session : studentSessions) {
            List<TestAnswer> answers = testAnswerRepository.findBySessionId(session.getId());
            int sessionQuestions = answers.size();
            int sessionScore = session.getScore() != null ? session.getScore() : 0;
            if (sessionScore == 0 && sessionQuestions > 0) {
                sessionScore = (int) answers.stream().filter(a -> Boolean.TRUE.equals(a.getIsCorrect())).count();
            }

            totalQuestionsAttempted += sessionQuestions;
            totalCorrectAnswers += sessionScore;

            for (TestAnswer a : answers) {
                Question q = a.getQuestion();
                String diff = (q != null && q.getDifficulty() != null) ? q.getDifficulty().toUpperCase() : "MEDIUM";
                boolean isCorrect = Boolean.TRUE.equals(a.getIsCorrect());

                switch (diff) {
                    case "EASY":
                        easyTotal++;
                        if (isCorrect) easyCorrect++;
                        break;
                    case "HARD":
                        hardTotal++;
                        if (isCorrect) hardCorrect++;
                        break;
                    case "MEDIUM":
                    default:
                        mediumTotal++;
                        if (isCorrect) mediumCorrect++;
                        break;
                }
            }

            // Topic stats
            String topicName = (session.getTopic() != null && !session.getTopic().isBlank()) ? session.getTopic() : "General";
            topicSessionMap.computeIfAbsent(topicName, k -> new ArrayList<>()).add(session);
            topicTotalQuestions.put(topicName, topicTotalQuestions.getOrDefault(topicName, 0) + sessionQuestions);
            topicCorrectQuestions.put(topicName, topicCorrectQuestions.getOrDefault(topicName, 0) + sessionScore);

            // History DTO
            Double pct = sessionQuestions > 0 ? (sessionScore * 100.0 / sessionQuestions) : 0.0;
            pct = Math.round(pct * 10.0) / 10.0;

            Long durationSec = null;
            if (session.getStartTime() != null && session.getEndTime() != null) {
                durationSec = Duration.between(session.getStartTime(), session.getEndTime()).getSeconds();
            }

            historyList.add(SessionHistoryDto.builder()
                    .sessionId(session.getId())
                    .topic(topicName)
                    .score(sessionScore)
                    .totalQuestions(sessionQuestions)
                    .percentage(pct)
                    .status(session.getStatus())
                    .startTime(session.getStartTime())
                    .endTime(session.getEndTime())
                    .durationSeconds(durationSec)
                    .build());
        }

        double overallAccuracy = totalQuestionsAttempted > 0 ? (totalCorrectAnswers * 100.0 / totalQuestionsAttempted) : 0.0;
        overallAccuracy = Math.round(overallAccuracy * 10.0) / 10.0;

        double avgScore = totalTests > 0 ? (double) totalCorrectAnswers / totalTests : 0.0;
        avgScore = Math.round(avgScore * 10.0) / 10.0;

        double easyAcc = easyTotal > 0 ? Math.round((easyCorrect * 1000.0 / easyTotal)) / 10.0 : 0.0;
        double medAcc = mediumTotal > 0 ? Math.round((mediumCorrect * 1000.0 / mediumTotal)) / 10.0 : 0.0;
        double hardAcc = hardTotal > 0 ? Math.round((hardCorrect * 1000.0 / hardTotal)) / 10.0 : 0.0;

        // Topic breakdown list
        List<TopicPerformanceDto> topicBreakdown = new ArrayList<>();
        for (String topic : topicSessionMap.keySet()) {
            int countTests = topicSessionMap.get(topic).size();
            int qCount = topicTotalQuestions.getOrDefault(topic, 0);
            int cCount = topicCorrectQuestions.getOrDefault(topic, 0);
            double topAcc = qCount > 0 ? Math.round((cCount * 1000.0 / qCount)) / 10.0 : 0.0;

            String mastery = "NEEDS_IMPROVEMENT";
            if (topAcc >= 85.0 && countTests >= 1) {
                mastery = "MASTER";
            } else if (topAcc >= 65.0) {
                mastery = "PROFICIENT";
            }

            topicBreakdown.add(TopicPerformanceDto.builder()
                    .topic(topic)
                    .testsTaken(countTests)
                    .totalQuestions(qCount)
                    .correctAnswers(cCount)
                    .accuracyPercentage(topAcc)
                    .masteryLevel(mastery)
                    .build());
        }

        // Diagnostic Insights & Recommendations
        List<String> strengths = new ArrayList<>();
        List<String> weaknesses = new ArrayList<>();
        List<String> recommendations = new ArrayList<>();

        if (totalTests == 0) {
            strengths.add("Ready to begin your learning journey! Complete your first test to unlock personalized insights.");
            recommendations.add("Start with a topic of your interest (e.g. Science or Technology) with 5 to 10 questions.");
        } else {
            // Difficulty strengths/weaknesses
            if (easyTotal > 0 && easyAcc >= 80.0) {
                strengths.add(String.format("Rock-solid foundational concepts: %.1f%% accuracy on Easy questions.", easyAcc));
            }
            if (medAcc >= 70.0 && mediumTotal > 0) {
                strengths.add(String.format("Strong problem-solving capability: %.1f%% accuracy on Medium difficulty questions.", medAcc));
            }
            if (hardAcc >= 65.0 && hardTotal > 0) {
                strengths.add(String.format("High-order mastery: Excellent %.1f%% success rate on Hard questions.", hardAcc));
            } else if (hardTotal > 0 && hardAcc < 60.0) {
                weaknesses.add(String.format("Hard difficulty questions have a lower accuracy (%.1f%%). Practice higher-level application questions.", hardAcc));
                recommendations.add("Review the detailed explanations provided for missed Hard questions on the results page.");
            }

            // Topic strengths/weaknesses
            for (TopicPerformanceDto tp : topicBreakdown) {
                if (tp.getAccuracyPercentage() >= 80.0) {
                    strengths.add(String.format("Outstanding performance in '%s' with %.1f%% accuracy across %d test(s).",
                            tp.getTopic(), tp.getAccuracyPercentage(), tp.getTestsTaken()));
                } else if (tp.getAccuracyPercentage() < 60.0 && tp.getTotalQuestions() >= 5) {
                    weaknesses.add(String.format("Topic '%s' requires reinforcement (currently at %.1f%% accuracy).",
                            tp.getTopic(), tp.getAccuracyPercentage()));
                    recommendations.add(String.format("Generate targeted practice quizzes for '%s' to boost your score.", tp.getTopic()));
                }
            }

            if (overallAccuracy >= 80.0) {
                recommendations.add("Consistent high performer! Challenge yourself with advanced 20-30 question exams.");
            } else if (overallAccuracy >= 60.0) {
                recommendations.add("Good steady progress! Focus on converting medium-difficulty errors into correct answers.");
            } else {
                recommendations.add("Take regular short tests (5-10 questions) and carefully study the instant feedback on each option.");
            }
        }

        // Rank Tier
        String rankTier;
        if (totalTests >= 3 && overallAccuracy >= 85.0) {
            rankTier = "ELITE SCHOLAR";
        } else if (totalTests >= 2 && overallAccuracy >= 70.0) {
            rankTier = "PROFICIENT LEARNER";
        } else if (totalTests >= 1) {
            rankTier = "RISING TALENT";
        } else {
            rankTier = "NEW STUDENT";
        }

        return StudentAnalyticsResponse.builder()
                .studentName(displayName)
                .username(username)
                .email(email)
                .memberSince(memberSince)
                .rankTier(rankTier)
                .totalTests(totalTests)
                .completedTests(completedTests)
                .totalQuestionsAttempted(totalQuestionsAttempted)
                .totalCorrectAnswers(totalCorrectAnswers)
                .overallAccuracyPercentage(overallAccuracy)
                .averageScorePerTest(avgScore)
                .easyTotal(easyTotal)
                .easyCorrect(easyCorrect)
                .easyAccuracy(easyAcc)
                .mediumTotal(mediumTotal)
                .mediumCorrect(mediumCorrect)
                .mediumAccuracy(medAcc)
                .hardTotal(hardTotal)
                .hardCorrect(hardCorrect)
                .hardAccuracy(hardAcc)
                .topicBreakdown(topicBreakdown)
                .testHistory(historyList)
                .strengths(strengths)
                .weaknesses(weaknesses)
                .recommendations(recommendations)
                .build();
    }
}
