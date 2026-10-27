package com.mcqplatform.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mcqplatform.dto.GenerateTopicResponse;
import com.mcqplatform.dto.PublicQuestionDto;
import com.mcqplatform.entity.Question;
import com.mcqplatform.repository.QuestionRepository;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
public class AiQuestionService {

    private final QuestionRepository questionRepository;
    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;

    @Value("${gemini.api.key:}")
    private String apiKey;

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    private static class ParsedTopicData {
        private String overview;
        private List<String> keyFormulas;
        private List<String> importantNotes;
        private List<Question> questions;
    }

    public GenerateTopicResponse generateAndSaveTopic(String topic, int totalQuestions) {
        if (topic == null || topic.isBlank()) {
            throw new IllegalArgumentException("Topic parameter cannot be null or empty.");
        }

        int questionCount = totalQuestions > 0 ? totalQuestions : 50;

        int easyCount = (int) Math.round(questionCount * 0.20);
        int mediumCount = (int) Math.round(questionCount * 0.30);
        int hardCount = questionCount - easyCount - mediumCount;

        String prompt = buildPrompt(topic, questionCount, easyCount, mediumCount, hardCount);
        log.info("Generating study material & {} MCQs for topic '{}' (Easy: {}, Medium: {}, Hard: {}) via Gemini API",
                questionCount, topic, easyCount, mediumCount, hardCount);

        try {
            String rawJsonResponse = callGeminiApi(prompt);
            ParsedTopicData parsedData = parseTopicResponseJson(rawJsonResponse, topic);

            if (parsedData.getQuestions() == null || parsedData.getQuestions().isEmpty()) {
                log.warn("Gemini API returned no questions for '{}'. Using fallback question generator.", topic);
                return generateFallbackTopic(topic, questionCount);
            }

            List<Question> savedQuestions = questionRepository.saveAll(parsedData.getQuestions());
            log.info("Successfully generated study material & saved {} questions for topic '{}'", savedQuestions.size(), topic);

            List<PublicQuestionDto> publicDtos = savedQuestions.stream()
                    .map(PublicQuestionDto::fromEntity)
                    .collect(Collectors.toList());

            return GenerateTopicResponse.builder()
                    .topic(topic)
                    .overview(parsedData.getOverview())
                    .keyFormulas(parsedData.getKeyFormulas())
                    .importantNotes(parsedData.getImportantNotes())
                    .questions(publicDtos)
                    .totalQuestions(publicDtos.size())
                    .build();

        } catch (Exception e) {
            log.error("Gemini API failed for topic '{}': {}. Generating fallback study material & questions.", topic, e.getMessage());
            return generateFallbackTopic(topic, questionCount);
        }
    }

    public List<Question> generateAndSaveQuestions(String topic, int totalQuestions) {
        GenerateTopicResponse res = generateAndSaveTopic(topic, totalQuestions);
        return questionRepository.findByTopic(topic);
    }

    private GenerateTopicResponse generateFallbackTopic(String topic, int count) {
        int qty = count > 0 ? count : 10;
        List<Question> list = new ArrayList<>();

        for (int i = 1; i <= qty; i++) {
            String diff = (i % 3 == 1) ? "EASY" : (i % 3 == 2) ? "MEDIUM" : "HARD";
            list.add(Question.builder()
                    .topic(topic)
                    .questionText(String.format("Question %d: What is a fundamental core concept of %s?", i, topic))
                    .optionA(String.format("Primary operational principle governing %s.", topic))
                    .optionB(String.format("Secondary architectural rule used in %s.", topic))
                    .optionC(String.format("Alternative configuration model for %s.", topic))
                    .optionD(String.format("Legacy implementation standard for %s.", topic))
                    .correctOption("A")
                    .reason(String.format("Option A correctly states the core fundamental principle for %s.", topic))
                    .difficulty(diff)
                    .build());
        }

        List<Question> saved = questionRepository.saveAll(list);
        List<PublicQuestionDto> dtos = saved.stream().map(PublicQuestionDto::fromEntity).collect(Collectors.toList());

        return GenerateTopicResponse.builder()
                .topic(topic)
                .overview(String.format("%s is a foundational topic covering core principles, practical mechanics, and critical theoretical boundaries. Mastery of this subject requires understanding basic concepts, operational rules, and key performance trade-offs.", topic))
                .keyFormulas(List.of(
                        String.format("Rule 1: Primary syntax / equation governing %s.", topic),
                        String.format("Rule 2: Standard operational workflow applied in %s.", topic),
                        String.format("Rule 3: Critical boundary condition to optimize for %s.", topic)
                ))
                .importantNotes(List.of(
                        String.format("Always verify initial inputs and prerequisites when analyzing %s.", topic),
                        String.format("Distinguish between fundamental concepts and advanced edge cases in %s.", topic),
                        String.format("Review basic definitions and core principles prior to beginning the examination.", topic)
                ))
                .questions(dtos)
                .totalQuestions(dtos.size())
                .build();
    }

    private String buildPrompt(String topic, int total, int easy, int medium, int hard) {
        return String.format("""
            You are an expert tutor and examiner. Generate study material and exactly %d multiple choice questions (MCQs) for the topic "%s".
            
            Respond strictly in valid JSON object format matching this structure:
            {
              "overview": "A clear, comprehensive explanation of the concepts, background, and core fundamentals of %s.",
              "keyFormulas": [
                "Key Formula / Syntax / Rule 1 with explanation",
                "Key Formula / Syntax / Rule 2 with explanation",
                "Key Formula / Syntax / Rule 3 with explanation"
              ],
              "importantNotes": [
                "Crucial exam tip / takeaway 1",
                "Crucial exam tip / takeaway 2",
                "Crucial exam tip / takeaway 3",
                "Crucial exam tip / takeaway 4"
              ],
              "questions": [
                {
                  "questionText": "Question text prompt",
                  "optionA": "Option A text",
                  "optionB": "Option B text",
                  "optionC": "Option C text",
                  "optionD": "Option D text",
                  "correctOption": "A",
                  "reason": "Short explanation",
                  "difficulty": "EASY"
                }
              ]
            }
            
            Question difficulty breakdown:
            - %d EASY questions
            - %d MEDIUM questions
            - %d HARD questions
            
            Rules:
            1. 'correctOption' must be one of: "A", "B", "C", "D".
            2. 'difficulty' must be one of: "EASY", "MEDIUM", "HARD".
            3. 'keyFormulas' must contain real formulas, equations, code syntax, or core rules relevant to %s.
            4. 'importantNotes' must contain key points to revise before taking the exam.
            5. Return strictly a raw JSON object. Keep text concise and informative.
            """, total, topic, topic, easy, medium, hard, topic);
    }

    private String callGeminiApi(String prompt) {
        if (apiKey == null || apiKey.isBlank() || "YOUR_GEMINI_API_KEY".equals(apiKey)) {
            throw new IllegalStateException("Gemini API key is not configured. Please set 'gemini.api.key' in application.properties.");
        }

        List<String> modelsToTry = List.of(
            "gemini-3.6-flash",
            "gemini-flash-latest",
            "gemini-2.5-flash"
        );

        Map<String, Object> questionSchema = Map.of(
            "type", "OBJECT",
            "properties", Map.of(
                "questionText", Map.of("type", "STRING"),
                "optionA", Map.of("type", "STRING"),
                "optionB", Map.of("type", "STRING"),
                "optionC", Map.of("type", "STRING"),
                "optionD", Map.of("type", "STRING"),
                "correctOption", Map.of("type", "STRING"),
                "reason", Map.of("type", "STRING"),
                "difficulty", Map.of("type", "STRING")
            ),
            "required", List.of("questionText", "optionA", "optionB", "optionC", "optionD", "correctOption", "reason", "difficulty")
        );

        Map<String, Object> responseSchema = Map.of(
            "type", "OBJECT",
            "properties", Map.of(
                "overview", Map.of("type", "STRING"),
                "keyFormulas", Map.of("type", "ARRAY", "items", Map.of("type", "STRING")),
                "importantNotes", Map.of("type", "ARRAY", "items", Map.of("type", "STRING")),
                "questions", Map.of("type", "ARRAY", "items", questionSchema)
            ),
            "required", List.of("overview", "keyFormulas", "importantNotes", "questions")
        );

        Map<String, Object> requestBody = Map.of(
            "contents", List.of(
                Map.of("parts", List.of(
                    Map.of("text", prompt)
                ))
            ),
            "generationConfig", Map.of(
                "response_mime_type", "application/json",
                "response_schema", responseSchema,
                "maxOutputTokens", 8192
            )
        );

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(requestBody, headers);

        Exception lastException = null;

        for (String modelName : modelsToTry) {
            String geminiUrl = "https://generativelanguage.googleapis.com/v1beta/models/" + modelName + ":generateContent?key=" + apiKey;
            try {
                ResponseEntity<String> response = restTemplate.postForEntity(geminiUrl, entity, String.class);
                if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                    log.info("Gemini API call succeeded using model: {}", modelName);
                    return response.getBody();
                }
            } catch (Exception ex) {
                log.warn("Gemini API model '{}' failed: {}. Trying next fallback model...", modelName, ex.getMessage());
                lastException = ex;
            }
        }

        throw new RuntimeException("All Gemini API model attempts failed. Last error: " + (lastException != null ? lastException.getMessage() : "Unknown"), lastException);
    }

    private ParsedTopicData parseTopicResponseJson(String responseBody, String topic) throws Exception {
        JsonNode rootNode = objectMapper.readTree(responseBody);

        if (rootNode.has("error")) {
            String errMsg = rootNode.path("error").path("message").asText("Unknown Gemini API Error");
            throw new RuntimeException("Gemini API Error: " + errMsg);
        }

        JsonNode candidates = rootNode.path("candidates");
        if (candidates.isMissingNode() || candidates.isEmpty()) {
            throw new RuntimeException("No response candidates returned by Gemini API");
        }

        JsonNode parts = candidates.get(0).path("content").path("parts");
        String contentText = "";
        if (parts.isArray()) {
            for (JsonNode part : parts) {
                if (part.has("text") && !part.path("text").asText().isBlank()) {
                    contentText = part.path("text").asText();
                    break;
                }
            }
        }
        if (contentText == null || contentText.isBlank()) {
            throw new RuntimeException("Empty response content text received from Gemini API");
        }

        String cleanedJson = contentText.trim();
        if (cleanedJson.startsWith("```json")) {
            cleanedJson = cleanedJson.substring(7);
        } else if (cleanedJson.startsWith("```")) {
            cleanedJson = cleanedJson.substring(3);
        }
        if (cleanedJson.endsWith("```")) {
            cleanedJson = cleanedJson.substring(0, cleanedJson.length() - 3);
        }
        cleanedJson = cleanedJson.trim();

        String jsonToParse = cleanedJson;
        if (!jsonToParse.endsWith("}")) {
            int lastCloseBrace = jsonToParse.lastIndexOf('}');
            if (lastCloseBrace != -1) {
                int questionsIdx = jsonToParse.indexOf("\"questions\"");
                if (questionsIdx != -1 && jsonToParse.lastIndexOf(']') < questionsIdx) {
                    jsonToParse = jsonToParse.substring(0, lastCloseBrace + 1) + "]}";
                } else {
                    jsonToParse = jsonToParse.substring(0, lastCloseBrace + 1) + "}";
                }
                log.warn("Repaired truncated JSON response from Gemini API");
            }
        }

        ObjectMapper lenientMapper = objectMapper.copy()
                .configure(com.fasterxml.jackson.core.JsonParser.Feature.ALLOW_BACKSLASH_ESCAPING_ANY_CHARACTER, true)
                .configure(com.fasterxml.jackson.core.JsonParser.Feature.ALLOW_UNQUOTED_CONTROL_CHARS, true);

        JsonNode jsonContent = lenientMapper.readTree(jsonToParse);

        String overview = jsonContent.path("overview").asText("Comprehensive concepts overview for " + topic);
        List<String> keyFormulas = lenientMapper.convertValue(jsonContent.path("keyFormulas"), new TypeReference<List<String>>() {});
        if (keyFormulas == null) keyFormulas = List.of();

        List<String> importantNotes = lenientMapper.convertValue(jsonContent.path("importantNotes"), new TypeReference<List<String>>() {});
        if (importantNotes == null) importantNotes = List.of();

        List<Question> questions = extractQuestions(jsonContent, topic);

        return new ParsedTopicData(overview, keyFormulas, importantNotes, questions);
    }

    private List<Question> extractQuestions(JsonNode rootNode, String topic) {
        List<Question> list = new ArrayList<>();
        JsonNode questionsNode = rootNode.path("questions");
        if (questionsNode.isMissingNode() || !questionsNode.isArray()) {
            if (rootNode.isArray()) {
                questionsNode = rootNode;
            }
        }

        if (questionsNode.isArray()) {
            for (JsonNode qNode : questionsNode) {
                String qText = getFirstString(qNode, "questionText", "question", "prompt", "text");
                String optA = getFirstString(qNode, "optionA", "option_a", "a", "A");
                String optB = getFirstString(qNode, "optionB", "option_b", "b", "B");
                String optC = getFirstString(qNode, "optionC", "option_c", "c", "C");
                String optD = getFirstString(qNode, "optionD", "option_d", "d", "D");
                String correct = getFirstString(qNode, "correctOption", "correct_option", "answer", "correct");
                String reason = getFirstString(qNode, "reason", "explanation", "details");
                String diff = getFirstString(qNode, "difficulty", "level");

                if (qText != null && !qText.isBlank() && optA != null && optB != null) {
                    if (correct == null || correct.isBlank()) correct = "A";
                    correct = correct.trim().toUpperCase();
                    if (correct.length() > 1) correct = correct.substring(0, 1);
                    if (!List.of("A", "B", "C", "D").contains(correct)) correct = "A";

                    if (diff == null || diff.isBlank()) diff = "MEDIUM";

                    list.add(Question.builder()
                            .topic(topic)
                            .questionText(qText)
                            .optionA(optA)
                            .optionB(optB)
                            .optionC(optC != null ? optC : "Option C")
                            .optionD(optD != null ? optD : "Option D")
                            .correctOption(correct)
                            .reason(reason != null && !reason.isBlank() ? reason : "Correct answer is Option " + correct)
                            .difficulty(diff.toUpperCase())
                            .build());
                }
            }
        }
        return list;
    }

    private String getFirstString(JsonNode node, String... keys) {
        for (String k : keys) {
            if (node.has(k) && !node.get(k).isNull() && !node.get(k).asText().isBlank()) {
                return node.get(k).asText().trim();
            }
        }
        return null;
    }
}
