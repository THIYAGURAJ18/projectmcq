package com.mcqplatform.dto;

import com.mcqplatform.entity.Question;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PublicQuestionDto {
    private Long id;
    private String topic;
    private String questionText;
    private String optionA;
    private String optionB;
    private String optionC;
    private String optionD;
    private String difficulty;

    public static PublicQuestionDto fromEntity(Question question) {
        return PublicQuestionDto.builder()
                .id(question.getId())
                .topic(question.getTopic())
                .questionText(question.getQuestionText())
                .optionA(question.getOptionA())
                .optionB(question.getOptionB())
                .optionC(question.getOptionC())
                .optionD(question.getOptionD())
                .difficulty(question.getDifficulty())
                .build();
    }
}
