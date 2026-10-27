package com.mcqplatform.service;

import com.mcqplatform.dto.*;
import com.mcqplatform.entity.Question;
import com.mcqplatform.entity.TestAnswer;
import com.mcqplatform.entity.TestSession;
import com.mcqplatform.repository.QuestionRepository;
import com.mcqplatform.repository.TestAnswerRepository;
import com.mcqplatform.repository.TestSessionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
public class TestService {

    private final TestSessionRepository testSessionRepository;
    private final QuestionRepository questionRepository;
    private final TestAnswerRepository testAnswerRepository;

    @Transactional
    public StartTestResponse startTest(String studentName, String topic) {
        String name = (studentName != null && !studentName.isBlank()) ? studentName.trim() : "Student";
        String top = (topic != null && !topic.isBlank()) ? topic.trim() : "General Knowledge";

        TestSession session = TestSession.builder()
                .studentName(name)
                .topic(top)
                .startTime(LocalDateTime.now())
                .status("IN_PROGRESS")
                .score(0)
                .build();

        TestSession savedSession = testSessionRepository.save(session);
        log.info("Started new test session ID: {} for student '{}' on topic '{}'",
                savedSession.getId(), name, top);

        return StartTestResponse.builder()
                .sessionId(savedSession.getId())
                .studentName(savedSession.getStudentName())
                .topic(savedSession.getTopic())
                .status(savedSession.getStatus())
                .build();
    }

    @Transactional(readOnly = true)
    public List<PublicQuestionDto> getQuestionsForSession(Long sessionId) {
        if (sessionId == null) {
            throw new IllegalArgumentException("Session ID cannot be null.");
        }

        TestSession session = testSessionRepository.findById(sessionId)
                .orElseThrow(() -> new RuntimeException("TestSession not found with ID: " + sessionId));

        List<Question> questions = questionRepository.findByTopic(session.getTopic());
        log.info("Retrieved {} questions for session ID: {} on topic '{}'", questions.size(), sessionId, session.getTopic());
        return questions.stream()
                .map(PublicQuestionDto::fromEntity)
                .collect(Collectors.toList());
    }

    @Transactional
    public AnswerFeedbackResponse submitAnswer(Long sessionId, Long questionId, String selectedOption) {
        if (sessionId == null) {
            throw new IllegalArgumentException("Session ID cannot be null.");
        }
        if (questionId == null) {
            throw new IllegalArgumentException("Question ID cannot be null.");
        }

        TestSession session = testSessionRepository.findById(sessionId)
                .orElseThrow(() -> new RuntimeException("TestSession not found with ID: " + sessionId));

        Question question = questionRepository.findById(questionId)
                .orElseThrow(() -> new RuntimeException("Question not found with ID: " + questionId));

        boolean isCorrect = false;
        if (selectedOption != null && question.getCorrectOption() != null) {
            isCorrect = selectedOption.trim().equalsIgnoreCase(question.getCorrectOption().trim());
        }

        TestAnswer answer = TestAnswer.builder()
                .session(session)
                .question(question)
                .selectedOption(selectedOption)
                .isCorrect(isCorrect)
                .build();

        testAnswerRepository.save(answer);
        log.info("Recorded answer for session {}: question {}, selected '{}', isCorrect: {}",
                sessionId, questionId, selectedOption, isCorrect);

        return AnswerFeedbackResponse.builder()
                .correct(isCorrect)
                .correctOption(question.getCorrectOption())
                .reason(question.getReason())
                .build();
    }

    @Transactional
    public TestResultResponse submitTest(Long sessionId) {
        if (sessionId == null) {
            throw new IllegalArgumentException("Session ID cannot be null.");
        }

        TestSession session = testSessionRepository.findById(sessionId)
                .orElseThrow(() -> new RuntimeException("TestSession not found with ID: " + sessionId));

        List<TestAnswer> answers = testAnswerRepository.findBySessionId(sessionId);
        int totalQuestions = answers.size();
        int calculatedScore = (int) answers.stream()
                .filter(a -> Boolean.TRUE.equals(a.getIsCorrect()))
                .count();

        session.setScore(calculatedScore);
        session.setEndTime(LocalDateTime.now());
        session.setStatus("COMPLETED");

        TestSession updatedSession = testSessionRepository.save(session);
        log.info("Completed test session ID {}: Score {}/{}", sessionId, calculatedScore, totalQuestions);

        return TestResultResponse.builder()
                .sessionId(updatedSession.getId())
                .studentName(updatedSession.getStudentName())
                .topic(updatedSession.getTopic())
                .score(updatedSession.getScore())
                .totalQuestions(totalQuestions)
                .status(updatedSession.getStatus())
                .build();
    }

    @Transactional(readOnly = true)
    public DetailedTestResultResponse getDetailedResults(Long sessionId) {
        if (sessionId == null) {
            throw new IllegalArgumentException("Session ID cannot be null.");
        }

        TestSession session = testSessionRepository.findById(sessionId)
                .orElseThrow(() -> new RuntimeException("TestSession not found with ID: " + sessionId));

        List<TestAnswer> answers = testAnswerRepository.findBySessionId(sessionId);
        int totalQuestions = answers.size();
        int totalScore = session.getScore() != null ? session.getScore() : (int) answers.stream().filter(a -> Boolean.TRUE.equals(a.getIsCorrect())).count();

        int easyCorrect = 0, easyTotal = 0;
        int mediumCorrect = 0, mediumTotal = 0;
        int hardCorrect = 0, hardTotal = 0;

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

        double pct = totalQuestions > 0 ? (totalScore * 100.0 / totalQuestions) : 0.0;
        pct = Math.round(pct * 10.0) / 10.0;

        return DetailedTestResultResponse.builder()
                .sessionId(session.getId())
                .studentName(session.getStudentName())
                .topic(session.getTopic())
                .score(totalScore)
                .totalQuestions(totalQuestions)
                .percentage(pct)
                .status(session.getStatus())
                .easyCorrect(easyCorrect)
                .easyTotal(easyTotal)
                .mediumCorrect(mediumCorrect)
                .mediumTotal(mediumTotal)
                .hardCorrect(hardCorrect)
                .hardTotal(hardTotal)
                .build();
    }
}
