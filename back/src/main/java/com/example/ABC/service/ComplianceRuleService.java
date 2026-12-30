package com.example.ABC.service;

import java.util.List;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.ABC.dto.ComplianceRuleResponse;
import com.example.ABC.dto.CreateComplianceRuleRequest;
import com.example.ABC.dto.UpdateComplianceRuleRequest;
import com.example.ABC.entity.Category;
import com.example.ABC.entity.ComplianceRule;
import com.example.ABC.exception.BizException;
import com.example.ABC.repository.CategoryRepository;
import com.example.ABC.repository.ComplianceRuleRepository;
import com.example.ABC.vo.AppResponse;
import com.example.ABC.vo.RspCode;

@Service
public class ComplianceRuleService {
	@Autowired ComplianceRuleRepository complianceRuleRepository;
	@Autowired CategoryRepository categoryRepository;
	@Autowired JdbcTemplate jdbcTemplate;
	
	// helper
	/** 正規化傳入的資料（轉大寫）*/
	private String normalizeCode(String value) {
		return value.trim().toUpperCase(java.util.Locale.ROOT);
	}
	
	/** 轉換 Response DTO 的方法 */
	private ComplianceRuleResponse ToResponse(ComplianceRule rule) {
	    return new ComplianceRuleResponse(
	            rule.getId(),
	            rule.getRuleCode(),
	            rule.getCategory().getId(),
	            rule.getMatchType(),
	            rule.getPattern(),
	            rule.getRiskLevel(),
	            rule.getLegalBasis(),
	            rule.getReason(),
	            rule.getSuggestion(),
	            rule.getEnabled()
	        );
	}
	
	/** 驗證方法 */
	private void validatePattern(String matchType, String pattern) {
		if(!"REGEX".equalsIgnoreCase(matchType)) return;
		
		if(pattern == null || pattern.isBlank()) {
			throw new BizException(
					RspCode.PARAM_ERROR,
					"REGEX 規則必須提供比對內容");
		}
		
		try {
			Pattern.compile(pattern);
		}catch(PatternSyntaxException ex) {
			throw new BizException(
					RspCode.PARAM_ERROR,
					"REGEX 格式錯誤：" + ex.getDescription());
		}
		
	}
	
	/** 檢查 DB 唯一鍵名稱的 helper */
	private boolean isRuleCodeConstraintViolation(Throwable error) {
	    Throwable current = error;

	    while (current != null) {
	        if (current instanceof org.hibernate.exception.ConstraintViolationException ex) {
	            return "uk_compliance_rules_code".equalsIgnoreCase(ex.getConstraintName());
	        }
	        current = current.getCause();
	    }

	    return false;
	}
	
	// 主要服務層方法
	
	/** 根據 categoryId 以及 enabled 的規則查詢功能<br> 
	 * 參數為 null 時代表不對該參數篩選，皆為空值等於 findAll*/
	@Transactional(readOnly = true)
	public AppResponse<List<ComplianceRuleResponse>> getRulesByFilter(Long categoryId, Boolean enabled){
		List<ComplianceRule> rules = complianceRuleRepository.findByFilter(categoryId, enabled);
	
		return AppResponse.success(rules.stream().map(rule -> {
			ComplianceRuleResponse rsp = ToResponse(rule);
			return rsp;
		}).collect(Collectors.toList()));
	}
	
	// TODO: 新增 rule 的功能
	/** 新增規則 */
	@Transactional
	public AppResponse<ComplianceRuleResponse> createRule(
			CreateComplianceRuleRequest request){
		// 先確認 request 沒有問題
		// 在 matchType=REGEX 時驗證 regex 表示式，避免無效 regex
		validatePattern(request.matchType(), request.pattern());
		
		// 排除相同 ruleCode 的狀況
		if(complianceRuleRepository.existsByRuleCode(request.ruleCode().trim())) {
			throw new BizException(
					RspCode.DUPLICATE_ERROR,
					"ruleCode 已經存在： "+ request.ruleCode());
		}
		
		// 確定 request 所設的 category 存在並且取出該資料
		Category category = categoryRepository.findById(request.categoryId()).
				orElseThrow(() -> new BizException(
						RspCode.NOT_FOUND,
						"Category not found:" + request.categoryId()));
		
		// 新增 ComplianceRule ，設定好資料後儲存至資料庫
		ComplianceRule rule = new ComplianceRule();
		rule.setRuleCode(request.ruleCode());
		rule.setCategory(category);
		rule.setMatchType(normalizeCode(request.matchType()));
		rule.setPattern(request.pattern());
		rule.setRiskLevel(normalizeCode(request.riskLevel()));
		rule.setLegalBasis(request.legalBasis());
		rule.setReason(request.reason());
		rule.setSuggestion(request.suggestion());
		// 預設ComplianceRule在剛建立時的 enabled 為 true，不需要另外設定。
		
		// 單筆新增加上 flush 機制來處裡兩個單筆請求同時通過檢查的情況，避免 PR 錯誤
		try {
			ComplianceRule savedRule = complianceRuleRepository.saveAndFlush(rule);
			return AppResponse.success(ToResponse(savedRule));
		}catch(DataIntegrityViolationException ex) {
			if(isRuleCodeConstraintViolation(ex)) {
				throw new BizException(
						RspCode.DUPLICATE_ERROR,
						"ruleCode 已經存在：" + request.ruleCode().trim());
			}
			throw ex;
		}
	}
	
	
	/** 啟用/停用規則 */
	@Transactional
	public AppResponse<ComplianceRuleResponse> updateRuleEnabled(
			Long id, Boolean enabled){
		ComplianceRule rule = complianceRuleRepository.findById(id).
				orElseThrow(() -> new BizException(RspCode.NOT_FOUND, "ComplianceRule not found: " + id));
		
		rule.setEnabled(enabled);
		ComplianceRule savedRule = complianceRuleRepository.save(rule);
		
		return AppResponse.success(ToResponse(savedRule));
	}
	
	/** 根據傳入的 request 編輯規則 */
	@Transactional
	public AppResponse<ComplianceRuleResponse> updateRule(
			Long id,
			UpdateComplianceRuleRequest request){
		// 在 matchType=REGEX 時驗證 REGEX 表示式，避免無效 regex
		validatePattern(request.matchType(), request.pattern());
		
		ComplianceRule rule = complianceRuleRepository.findById(id).
				orElseThrow(() -> new BizException(RspCode.NOT_FOUND, "ComplianceRule not found: " + id));
		
		// 根據 request 更新 rule 欄位
		// ruleCode 若已被其他規則使用，回傳重複錯誤
		if (complianceRuleRepository.existsByRuleCodeAndIdNot(
		        request.ruleCode(), id)) {
		    throw new BizException(
		            RspCode.DUPLICATE_ERROR,
		            "ruleCode already exists: " + request.ruleCode());
		}

		// 依 categoryId 查找分類
		Category category = categoryRepository.findById(request.categoryId())
		        .orElseThrow(() -> new BizException(
		                RspCode.NOT_FOUND,
		                "Category not found: " + request.categoryId()));

		// 將 request 欄位套用到既有 rule
		rule.setRuleCode(request.ruleCode());
		rule.setCategory(category);
		rule.setMatchType(normalizeCode(request.matchType()));
		rule.setPattern(request.pattern());
		rule.setRiskLevel(normalizeCode(request.riskLevel()));
		rule.setLegalBasis(request.legalBasis());
		rule.setReason(request.reason());
		rule.setSuggestion(request.suggestion());
		rule.setEnabled(request.enabled());
		
		
		ComplianceRule savedRule = complianceRuleRepository.save(rule);
		
		return AppResponse.success(ToResponse(savedRule));
		
	}
	
	/** 讓 CSV 批次新增方法<br> 
	 *  此功能目的在於確保匯入CSV時是整批成功或是整批失敗<br>
	 *  不會有只匯入一部分的狀況
	 *  */
	@Transactional
	public AppResponse<List<ComplianceRuleResponse>> createRules(
	        List<CreateComplianceRuleRequest> requests) {
		
		// 確認至少有一筆 request
	    if (requests == null || requests.isEmpty()) {
	        throw new BizException(RspCode.PARAM_ERROR, "請至少提供一筆規則");
	    }
	    
	    // 在 matchType=REGEX 時驗證 REGEX 表示式，避免無效 regex
	    requests.forEach(request -> validatePattern(request.matchType(), request.pattern()));
	    
	    List<String> ruleCodes = requests.stream()
	            .map(request -> request.ruleCode().trim())
	            .toList();

	    // 先擋同一份 CSV 裡的重複 ruleCode
	    if (ruleCodes.stream().distinct().count() != ruleCodes.size()) {
	        throw new BizException(
	                RspCode.DUPLICATE_ERROR,
	                "匯入資料含有重複的 ruleCode");
	    }

	    // 再擋資料庫裡已存在的 ruleCode
	    List<String> existingCodes = ruleCodes.stream()
	            .filter(complianceRuleRepository::existsByRuleCode)
	            .toList();

	    if (!existingCodes.isEmpty()) {
	        throw new BizException(
	                RspCode.DUPLICATE_ERROR,
	                "ruleCode 已存在：" + String.join(", ", existingCodes));
	    }

	    List<Long> categoryIds = requests.stream()
	            .map(CreateComplianceRuleRequest::categoryId)
	            .distinct()
	            .toList();
	    
	    // 品項檢查
	    var categories = categoryRepository.findAllById(categoryIds).stream()
	            .collect(java.util.stream.Collectors.toMap(Category::getId, category -> category));

	    if (categories.size() != categoryIds.size()) {
	        throw new BizException(RspCode.NOT_FOUND, "匯入資料包含不存在的品類");
	    }
	    
	    // 對 CSV 內資料的檢查後都沒問題，開始新增資料
	    List<ComplianceRule> rules = requests.stream()
	            .map(request -> {
	                ComplianceRule rule = new ComplianceRule();
	                rule.setRuleCode(request.ruleCode().trim());
	                rule.setCategory(categories.get(request.categoryId()));
	                rule.setMatchType(normalizeCode(request.matchType()));
	                rule.setPattern(request.pattern());
	                rule.setRiskLevel(normalizeCode(request.riskLevel()));
	                rule.setLegalBasis(request.legalBasis().trim());
	                rule.setReason(request.reason().trim());
	                rule.setSuggestion(request.suggestion());
	                rule.setEnabled(true);
	                return rule;
	            })
	            .toList();

	    try {
	        // flush 讓唯一鍵衝突在方法內發生，才能轉成一致的 API 錯誤
	        List<ComplianceRule> savedRules =
	                complianceRuleRepository.saveAllAndFlush(rules);

	        return AppResponse.success(
	                savedRules.stream().map(this::ToResponse).toList());
	    } catch (DataIntegrityViolationException ex) {
	        if (isRuleCodeConstraintViolation(ex)) {
	            throw new BizException(
	                    RspCode.DUPLICATE_ERROR,
	                    "匯入期間發現已存在的 ruleCode，整批資料未匯入");
	        }
	        throw ex;
	    }
	}
}
