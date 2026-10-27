package com.mcqplatform.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GenerateTopicResponse {
    private String topic;
    private Integer totalQuestions;
    private String overview;
    private List<String> keyFormulas;
    private List<String> importantNotes;
    private List<PublicQuestionDto> questions;
}
