package com.sqai.strategies.service;

import com.sqai.strategies.dto.StrategyCommentRequest;
import com.sqai.strategies.dto.StrategyCommentResponse;
import com.sqai.strategies.entity.StrategyComment;
import com.sqai.strategies.repository.StrategyCommentRepository;
import com.sqai.strategies.repository.StrategyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Date;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class StrategyCommentService {

    private final StrategyCommentRepository commentRepository;
    private final StrategyRepository strategyRepository;
    private final StrategyAuditService strategyAuditService;

    @Transactional
    public StrategyCommentResponse addComment(Long strategyId, StrategyCommentRequest request, String author) {
        if (!strategyRepository.existsById(strategyId)) {
            return null;
        }

        String content = request.getContent();
        if (content == null || content.isBlank()) {
            throw new IllegalArgumentException("El contenido del comentario no puede estar vacío");
        }
        if (content.length() > 2000) {
            throw new IllegalArgumentException("El comentario no puede superar los 2000 caracteres");
        }

        StrategyComment comment = new StrategyComment();
        comment.setStrategyId(strategyId);
        comment.setAuthor(author);
        comment.setContent(content);
        comment.setCreatedAt(new Date());

        comment = commentRepository.save(comment);

        strategyAuditService.record(strategyId, StrategyAuditService.COMMENT_ADDED,
                author, "Comentario agregado por " + author + " (id=" + comment.getId() + ")");

        return toResponse(comment);
    }

    public List<StrategyCommentResponse> listComments(Long strategyId) {
        return commentRepository.findByStrategyIdOrderByCreatedAtAsc(strategyId)
                .stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    private StrategyCommentResponse toResponse(StrategyComment comment) {
        StrategyCommentResponse resp = new StrategyCommentResponse();
        resp.setId(comment.getId());
        resp.setStrategyId(comment.getStrategyId());
        resp.setAuthor(comment.getAuthor());
        resp.setContent(comment.getContent());
        resp.setCreatedAt(comment.getCreatedAt());
        return resp;
    }
}
