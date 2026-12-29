package com.example.ABC.service;

import java.util.List;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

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
		// 在 matchType=REGEX 時驗證 REGEX 表示式，避免無效 regex
		validatePattern(request.matchType(), request.pattern());
		
		// 排除相同 ruleCode 的狀況
		if(complianceRuleRepository.existsByRuleCode(request.ruleCode())) {
			throw new BizException(
					RspCode.DUPLICATE_ERROR,
					"ruleCode already exists: "+ request.ruleCode());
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
		
		ComplianceRule savedRule = complianceRuleRepository.save(rule);
		return AppResponse.success(ToResponse(savedRule));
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
	
	
}
