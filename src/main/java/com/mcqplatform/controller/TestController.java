package com.mcqplatform.controller;

import com.mcqplatform.dto.*;
import com.mcqplatform.entity.Question;
import com.mcqplatform.service.AiQuestionService;
import com.mcqplatform.service.TestService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api")
@CrossOrigin(origins = "*")
@RequiredArgsConstructor
public class TestController {

    private final AiQuestionService aiQuestionService;
    private final TestService testService;

    @PostMapping("/chat/generate")
    public ResponseEntity<GenerateTopicResponse> generateQuestions(@RequestBody GenerateQuestionsRequest request) {
        int totalQuestions = (request.getTotalQuestions() != null && request.getTotalQuestions() > 0)
                ? Math.min(request.getTotalQuestions(), 100)
                : 10;

        GenerateTopicResponse response = aiQuestionService.generateAndSaveTopic(request.getTopic(), totalQuestions);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/test/questions/{sessionId}")
    public ResponseEntity<List<PublicQuestionDto>> getQuestionsForSession(@PathVariable Long sessionId) {
        List<PublicQuestionDto> questions = testService.getQuestionsForSession(sessionId);
        return ResponseEntity.ok(questions);
    }

    @GetMapping("/test/results/{sessionId}")
    public ResponseEntity<DetailedTestResultResponse> getDetailedResults(@PathVariable Long sessionId) {
        DetailedTestResultResponse results = testService.getDetailedResults(sessionId);
        return ResponseEntity.ok(results);
    }

    @PostMapping("/test/start")
    public ResponseEntity<StartTestResponse> startTest(@RequestBody StartTestRequest request) {
        StartTestResponse response = testService.startTest(request.getStudentName(), request.getTopic());
        return ResponseEntity.ok(response);
    }

    @PostMapping("/test/answer")
    public ResponseEntity<AnswerFeedbackResponse> submitAnswer(@RequestBody SubmitAnswerRequest request) {
        AnswerFeedbackResponse response = testService.submitAnswer(
                request.getSessionId(),
                request.getQuestionId(),
                request.getSelectedOption()
        );
        return ResponseEntity.ok(response);
    }

    @PostMapping("/test/submit")
    public ResponseEntity<TestResultResponse> submitTest(@RequestBody SubmitTestRequest request) {
        TestResultResponse response = testService.submitTest(request.getSessionId());
        return ResponseEntity.ok(response);
    }
}
