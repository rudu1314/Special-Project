
package com.example.ABC.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.example.ABC.entity.Copy;
import com.example.ABC.entity.ReviewLog;
import com.example.ABC.repository.ReviewLogRepository;
import com.example.ABC.service.ReviewService;

@RestController
@RequestMapping("/api/copies")
@CrossOrigin(origins = "http://localhost:4200")
public class ReviewController {

    private final ReviewService reviewService;
    private final ReviewLogRepository reviewLogRepository;

    public ReviewController(
            ReviewService reviewService,
            ReviewLogRepository reviewLogRepository) {

        this.reviewService = reviewService;
        this.reviewLogRepository = reviewLogRepository;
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
    public ResponseEntity<List<ReviewLog>> getReviewLogs(
            @PathVariable("id") Long id) {

        List<ReviewLog> logs =
                reviewLogRepository.findByCopyId(id);

        return ResponseEntity.ok(logs);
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
