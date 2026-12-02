package com.kpr.pip.aptitude.service;

import com.kpr.pip.aptitude.dto.request.BulkImportQuestionsRequest;
import com.kpr.pip.aptitude.dto.request.CreateQuestionRequest;
import com.kpr.pip.aptitude.dto.request.QuestionOptionRequest;
import com.kpr.pip.aptitude.dto.request.UpdateQuestionRequest;
import com.kpr.pip.aptitude.dto.response.AdminQuestionResponse;
import com.kpr.pip.aptitude.dto.response.BulkImportResponse;
import com.kpr.pip.aptitude.dto.response.PagedResponse;
import com.kpr.pip.aptitude.entity.Difficulty;
import com.kpr.pip.aptitude.entity.Question;
import com.kpr.pip.aptitude.entity.QuestionCategory;
import com.kpr.pip.aptitude.entity.QuestionOption;
import com.kpr.pip.aptitude.exception.BusinessRuleException;
import com.kpr.pip.aptitude.exception.FieldValidationException;
import com.kpr.pip.aptitude.exception.ResourceNotFoundException;
import com.kpr.pip.aptitude.repository.QuestionRepository;
import com.kpr.pip.aptitude.repository.TestQuestionRepository;
import com.kpr.pip.aptitude.security.AptitudeUserPrincipal;
import java.math.BigDecimal;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class QuestionBankService {

    private final QuestionRepository questionRepository;
    private final TestQuestionRepository testQuestionRepository;

    public QuestionBankService(
        QuestionRepository questionRepository,
        TestQuestionRepository testQuestionRepository
    ) {
        this.questionRepository = questionRepository;
        this.testQuestionRepository = testQuestionRepository;
    }

    @Transactional
    public AdminQuestionResponse createQuestion(CreateQuestionRequest request, AptitudeUserPrincipal principal) {
        List<QuestionOption> normalizedOptions = validateAndNormalizeOptions(
            request.options(),
            request.correctOptionIndex()
        );

        Question question = new Question();
        question.setTitle(request.title());
        question.setPrompt(request.prompt());
        question.setCategory(request.category());
        question.setDifficulty(request.difficulty());
        question.setOptions(normalizedOptions);
        question.setCorrectOptionIndex(request.correctOptionIndex());
        question.setExplanation(request.explanation());
        question.setMarks(request.marks() != null ? request.marks() : 1);
        question.setNegativeMarks(request.negativeMarks() != null ? request.negativeMarks() : BigDecimal.ZERO);
        question.setActive(true);
        question.setCreatedBy(principal.getId());

        return AdminQuestionResponse.from(questionRepository.save(question));
    }

    @Transactional(readOnly = true)
    public PagedResponse<AdminQuestionResponse> listQuestions(
        QuestionCategory category,
        Difficulty difficulty,
        Boolean active,
        int page,
        int size
    ) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(100, Math.max(1, size));
        Page<AdminQuestionResponse> result = questionRepository
            .findFiltered(category, difficulty, active, PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "createdAt")))
            .map(AdminQuestionResponse::from);
        return PagedResponse.from(result);
    }

    @Transactional
    public AdminQuestionResponse updateQuestion(UUID questionId, UpdateQuestionRequest request) {
        Question question = questionRepository.findById(questionId)
            .orElseThrow(() -> new ResourceNotFoundException(
                "QUESTION_NOT_FOUND",
                "Question Not Found",
                "Question not found: " + questionId
            ));

        List<QuestionOption> normalizedOptions = validateAndNormalizeOptions(
            request.options(),
            request.correctOptionIndex()
        );

        question.setTitle(request.title());
        question.setPrompt(request.prompt());
        question.setCategory(request.category());
        question.setDifficulty(request.difficulty());
        question.setOptions(normalizedOptions);
        question.setCorrectOptionIndex(request.correctOptionIndex());
        question.setExplanation(request.explanation());
        question.setMarks(request.marks() != null ? request.marks() : 1);
        question.setNegativeMarks(request.negativeMarks() != null ? request.negativeMarks() : BigDecimal.ZERO);
        if (request.active() != null) {
            question.setActive(request.active());
        }

        return AdminQuestionResponse.from(questionRepository.save(question));
    }

    @Transactional
    public void deleteQuestion(UUID questionId) {
        Question question = questionRepository.findById(questionId)
            .orElseThrow(() -> new ResourceNotFoundException(
                "QUESTION_NOT_FOUND",
                "Question Not Found",
                "Question not found: " + questionId
            ));

        if (testQuestionRepository.existsByQuestionId(questionId)) {
            question.setActive(false);
            questionRepository.save(question);
        } else {
            questionRepository.delete(question);
        }
    }

    @Transactional
    public BulkImportResponse bulkImport(BulkImportQuestionsRequest request, AptitudeUserPrincipal principal) {
        List<UUID> ids = request.questions().stream()
            .map(item -> createQuestion(item, principal).id())
            .toList();
        return new BulkImportResponse(ids.size(), ids);
    }

    private static List<QuestionOption> validateAndNormalizeOptions(
        List<QuestionOptionRequest> rawOptions,
        int correctOptionIndex
    ) {
        Set<Integer> seenIndices = new HashSet<>();
        for (QuestionOptionRequest opt : rawOptions) {
            if (!seenIndices.add(opt.index())) {
                throw new FieldValidationException("options", "Option indices must be unique.");
            }
        }
        for (int i = 0; i < rawOptions.size(); i++) {
            if (!seenIndices.contains(i)) {
                throw new FieldValidationException(
                    "options",
                    "Option indices must form a contiguous 0-based sequence 0.." + (rawOptions.size() - 1) + "."
                );
            }
        }
        if (correctOptionIndex < 0 || correctOptionIndex >= rawOptions.size()) {
            throw new BusinessRuleException(
                "INVALID_OPTION_INDEX",
                "Invalid Option Index",
                "correctOptionIndex must reference an option in range 0.." + (rawOptions.size() - 1) + "."
            );
        }
        return rawOptions.stream()
            .sorted(Comparator.comparingInt(QuestionOptionRequest::index))
            .map(opt -> new QuestionOption(opt.index(), opt.text()))
            .toList();
    }
}
