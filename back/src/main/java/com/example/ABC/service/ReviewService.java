
package com.example.ABC.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.ABC.entity.Copy;
import com.example.ABC.entity.ReviewLog;
import com.example.ABC.entity.User;
import com.example.ABC.repository.CopyRepository;
import com.example.ABC.repository.ReviewLogRepository;
import com.example.ABC.repository.UserRepository;

@Service
@Transactional
public class ReviewService {

    private final CopyRepository copyRepository;
    private final ReviewLogRepository reviewLogRepository;
    private final UserRepository userRepository;

    public ReviewService(
            CopyRepository copyRepository,
            ReviewLogRepository reviewLogRepository,
            UserRepository userRepository) {

        this.copyRepository = copyRepository;
        this.reviewLogRepository = reviewLogRepository;
        this.userRepository = userRepository;
    }

    // 主管審核商品文案
    public Copy reviewCopy(
            Long copyId,
            String reviewerEmail,
            String decision,
            String comment) {

        // 查詢商品文案
        Copy copy = copyRepository.findById(copyId)
                .orElseThrow(() ->
                        new RuntimeException("找不到商品文案"));

        // 只能審核已送審的文案
        if (!"SUBMITTED".equals(copy.getStatus())) {
            throw new IllegalStateException(
                    "只有已送審的文案才能進行審核");
        }

        // 檢查審核人員 Email
        if (reviewerEmail == null || reviewerEmail.isBlank()) {
            throw new IllegalArgumentException(
                    "審核人員不可為空");
        }

        // 從資料庫查詢審核人員
        User reviewer = userRepository.findByEmail(reviewerEmail)
                .orElseThrow(() ->
                        new RuntimeException("找不到審核人員"));

        // 確認是否具有審核角色
        if (!"REVIEWER".equals(reviewer.getRole())
                && !"ADMIN".equals(reviewer.getRole())) {

            throw new IllegalStateException(
                    "此使用者沒有主管審核權限");
        }

        // 檢查審核結果
        if (!"APPROVED".equals(decision)
                && !"REJECTED".equals(decision)) {

            throw new IllegalArgumentException(
                    "審核結果只能是 APPROVED 或 REJECTED");
        }

        // 退回時必須填寫原因
        if ("REJECTED".equals(decision)
                && (comment == null || comment.isBlank())) {

            throw new IllegalArgumentException(
                    "退回文案必須填寫退回原因");
        }

        // 更新文案狀態
        if ("APPROVED".equals(decision)) {
            copy.setStatus("APPROVED");
        } else {
            copy.setStatus("REJECTED");
        }

        // 建立審核紀錄
        ReviewLog log = new ReviewLog();

        log.setCopy(copy);
        log.setReviewer(reviewer);

        if ("APPROVED".equals(decision)) {
            log.setAction("APPROVE");
        } else {
            log.setAction("REJECT");
        }

        log.setComment(comment);

        // 儲存審核紀錄
        reviewLogRepository.save(log);

        // 儲存文案狀態
        return copyRepository.save(copy);
    }
}
