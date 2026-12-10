package com.studentrecords.dto;

import com.studentrecords.model.QuizQuestion;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Teacher form for one multiple-choice question. */
public class QuestionForm {

    @NotBlank(message = "Enter the question text.")
    @Size(max = 1000, message = "Question must be at most 1000 characters.")
    private String prompt;

    @NotBlank(message = "Enter option A.")
    @Size(max = 300, message = "Option A must be at most 300 characters.")
    private String optionA;

    @NotBlank(message = "Enter option B.")
    @Size(max = 300, message = "Option B must be at most 300 characters.")
    private String optionB;

    @NotBlank(message = "Enter option C.")
    @Size(max = 300, message = "Option C must be at most 300 characters.")
    private String optionC;

    @NotBlank(message = "Enter option D.")
    @Size(max = 300, message = "Option D must be at most 300 characters.")
    private String optionD;

    @NotBlank(message = "Choose the correct option.")
    @Pattern(regexp = "^(A|B|C|D)$", message = "Choose A, B, C or D.")
    private String correctOption = "A";

    @NotNull(message = "Enter the marks for this question.")
    @Min(value = 1, message = "Marks must be at least 1.")
    @Max(value = 100, message = "Marks must be at most 100.")
    private Integer marks = 1;

    public QuestionForm() {
    }

    public QuestionForm(QuizQuestion question) {
        this.prompt = question.getPrompt();
        this.optionA = question.getOptionA();
        this.optionB = question.getOptionB();
        this.optionC = question.getOptionC();
        this.optionD = question.getOptionD();
        this.correctOption = question.getCorrectOption();
        this.marks = question.getMarks();
    }

    public QuizQuestion toQuestion() {
        QuizQuestion question = new QuizQuestion();
        question.setPrompt(prompt.trim());
        question.setOptionA(optionA.trim());
        question.setOptionB(optionB.trim());
        question.setOptionC(optionC.trim());
        question.setOptionD(optionD.trim());
        question.setCorrectOption(correctOption.toUpperCase());
        question.setMarks(marks);
        return question;
    }

    public void applyTo(QuizQuestion question) {
        question.setPrompt(prompt.trim());
        question.setOptionA(optionA.trim());
        question.setOptionB(optionB.trim());
        question.setOptionC(optionC.trim());
        question.setOptionD(optionD.trim());
        question.setCorrectOption(correctOption.toUpperCase());
        question.setMarks(marks);
    }

    public String getPrompt() {
        return prompt;
    }

    public void setPrompt(String prompt) {
        this.prompt = prompt;
    }

    public String getOptionA() {
        return optionA;
    }

    public void setOptionA(String optionA) {
        this.optionA = optionA;
    }

    public String getOptionB() {
        return optionB;
    }

    public void setOptionB(String optionB) {
        this.optionB = optionB;
    }

    public String getOptionC() {
        return optionC;
    }

    public void setOptionC(String optionC) {
        this.optionC = optionC;
    }

    public String getOptionD() {
        return optionD;
    }

    public void setOptionD(String optionD) {
        this.optionD = optionD;
    }

    public String getCorrectOption() {
        return correctOption;
    }

    public void setCorrectOption(String correctOption) {
        this.correctOption = correctOption;
    }

    public Integer getMarks() {
        return marks;
    }

    public void setMarks(Integer marks) {
        this.marks = marks;
    }
}
