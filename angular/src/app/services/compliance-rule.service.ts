import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';

export interface ComplianceRuleResponse {
  id: number;
  ruleCode: string;
  categoryId: number;
  matchType: string;
  pattern: string | null;
  riskLevel: string;
  legalBasis: string;
  reason: string;
  suggestion: string | null;
  enabled: boolean;
}

export interface RuleCategory {
  id: number;
  code: string;
  name: string;
}

export type RuleInput = Omit<ComplianceRuleResponse, 'id' | 'enabled'>;
export interface ApiResponse<T> {
  code: number;
  message: string;
  data: T | null;
}

@Injectable({ providedIn: 'root' })
export class ComplianceRuleService {
  private readonly url = '/api/v1/rules';

  constructor(private http: HttpClient) {}

  categories(): Observable<RuleCategory[]> {
    return this.http.get<RuleCategory[]>('/api/v1/categories');
  }

  // 查詢（對應 GET /api/v1/rules）
  list(categoryId?: number, enabled?: boolean): Observable<ApiResponse<ComplianceRuleResponse[]>> {
    let params = new HttpParams();
    if (categoryId !== undefined) params = params.set('categoryId', categoryId);
    if (enabled !== undefined) params = params.set('enabled', enabled);
    return this.http.get<ApiResponse<ComplianceRuleResponse[]>>(this.url, { params });
  }

  // 新增（對應 POST /api/v1/rules）
  create(rule: RuleInput): Observable<ApiResponse<ComplianceRuleResponse>> {
    return this.http.post<ApiResponse<ComplianceRuleResponse>>(this.url, rule);
  }

  // 批次新增 （對應 POST /api/v1/rules/batch）
  createBatch( rules: RuleInput[],): Observable<ApiResponse<ComplianceRuleResponse[]>> {
  return this.http.post<ApiResponse<ComplianceRuleResponse[]>>(
    `${this.url}/batch`,
    rules,
  );
}

  // 修改（對應 PUT /api/v1/rules?id=...）
  update(id: number, rule: RuleInput & { enabled: boolean }): Observable<ApiResponse<ComplianceRuleResponse>> {
    return this.http.put<ApiResponse<ComplianceRuleResponse>>(this.url, rule, { params: { id } });
  }

  // 修改啟用狀態（對應 PATCH /api/v1/rules?id=...）
  setEnabled(id: number, enabled: boolean): Observable<ApiResponse<ComplianceRuleResponse>> {
    return this.http.patch<ApiResponse<ComplianceRuleResponse>>(this.url, { enabled }, { params: { id } });
  }
}
