
package com.example.ABC.controller;

import java.util.List;
import java.time.LocalDateTime;

import org.springframework.security.core.Authentication;
import com.example.ABC.repository.CopyRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.example.ABC.dto.ReviewLogResponse;
import com.example.ABC.entity.Copy;

import com.example.ABC.repository.ReviewLogRepository;
import com.example.ABC.service.ReviewService;

@RestController
@RequestMapping("/api/copies")
@CrossOrigin(origins = "http://localhost:4200")
public class ReviewController {

    private final ReviewService reviewService;
    private final ReviewLogRepository reviewLogRepository;
    private final CopyRepository copyRepository;
    public ReviewController(
            ReviewService reviewService,
            ReviewLogRepository reviewLogRepository,
            CopyRepository copyRepository) {

        this.reviewService = reviewService;
        this.reviewLogRepository = reviewLogRepository;
        this.copyRepository = copyRepository;
    }

    // 主管核准或退回文案
    @PostMapping("/{id}/review")
    public ResponseEntity<Copy> reviewCopy(
            @PathVariable("id") Long id,
            @RequestBody ReviewRequest request) {

        Copy copy = reviewService.reviewCopy(
                id,
                request.getReviewerEmail(),
                request.getDecision(),
                request.getComment()
        );

        return ResponseEntity.ok(copy);
    }

    // 查詢指定文案的審核紀錄
    @GetMapping("/{id}/reviews")
    public ResponseEntity<List<ReviewLogResponse>> getReviewLogs(
            @PathVariable("id") Long id) {

        List<ReviewLogResponse> responses =
                reviewLogRepository.findByCopyId(id)
                        .stream()
                        .map(log -> {
                            ReviewLogResponse response =
                                    new ReviewLogResponse();

                            response.setId(log.getId());
                            response.setAction(log.getAction());
                            response.setComment(log.getComment());
                            response.setCreatedAt(log.getCreatedAt());

                            if (log.getReviewer() != null) {
                                response.setReviewerName(
                                        log.getReviewer().getName());

                                response.setReviewerEmail(
                                        log.getReviewer().getEmail());
                            }

                            return response;
                        })
                        .toList();

        return ResponseEntity.ok(responses);
    }
 // 員工查詢自己文案最近一次的退回理由
    @GetMapping("/{id}/rejection-reason")
    public ResponseEntity<?> getRejectionReason(
            @PathVariable("id") Long id,
            Authentication authentication) {

        if (authentication == null
                || !authentication.isAuthenticated()
                || "anonymousUser".equals(authentication.getName())) {
            return ResponseEntity.status(401).body("登入失效，請重新登入。");
        }
        // 取得目前登入者的 Email
        String email = authentication.getName();

        // 確認文案是否屬於目前登入者
     // 確認文案是否存在
        if (!copyRepository.existsById(id)) {
            return ResponseEntity.notFound().build();
        }

        // 取得最近一次退回紀錄
        return reviewLogRepository
                .findTopByCopyIdAndActionOrderByCreatedAtDesc(id, "REJECT")
                .map(log -> ResponseEntity.ok(
                        new RejectionReasonResponse(
                                log.getComment(),
                                log.getCreatedAt()
                        )
                ))
                .orElse(ResponseEntity.notFound().build());
    }

    // 員工專用退回理由回傳資料
    public record RejectionReasonResponse(
            String comment,
            LocalDateTime createdAt) {
    }
    // 接收審核資料
    public static class ReviewRequest {

        private String reviewerEmail;
        private String decision;
        private String comment;

        public String getReviewerEmail() {
            return reviewerEmail;
        }

        public void setReviewerEmail(String reviewerEmail) {
            this.reviewerEmail = reviewerEmail;
        }

        public String getDecision() {
            return decision;
        }

        public void setDecision(String decision) {
            this.decision = decision;
        }

        public String getComment() {
            return comment;
        }

        public void setComment(String comment) {
            this.comment = comment;
        }
    }
}
