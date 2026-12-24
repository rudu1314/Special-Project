import { CommonModule } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { ApiResponse, ComplianceRuleResponse, ComplianceRuleService, RuleCategory, RuleInput } from '../../../services/compliance-rule.service';

@Component({
  selector: 'app-rules',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './rules.component.html',
  styleUrl: './rules.component.scss'
})

export class RulesComponent implements OnInit {
  // 類型與風險等級定義
  readonly matchTypes = ['KEYWORD', 'REGEX', 'SEMANTIC'];
  readonly levels = ['ALLOW', 'HINT', 'MEDIUM', 'HIGH'];
  readonly typeLabels: Record<string, string> = { KEYWORD: '關鍵字', REGEX: '正規表示式', SEMANTIC: '語意' };
  readonly levelLabels: Record<string, string> = { ALLOW: '允許', HINT: '提醒', MEDIUM: '中風險', HIGH: '高風險' };

  categories: RuleCategory[] = [];
  rules: ComplianceRuleResponse[] = [];
  selectedCategory: number | null = null;
  selectedEnabled = '';
  searchText = '';
  showEditor = false;
  editingId: number | null = null;
  draft = this.emptyRule();
  loading = false;
  busy = false;
  error = '';
  notice = '';

  constructor(private api: ComplianceRuleService) {}

  ngOnInit(): void {
    void this.load();
  }

  // 載入規則與類別
  async load(): Promise<void> {
    this.loading = true;
    this.error = '';
    try {
      const [categories, response] = await Promise.all([
        firstValueFrom(this.api.categories()), firstValueFrom(this.api.list())
      ]);
      this.categories = categories;
      this.rules = this.unwrap(response);
    } catch (error) {
      this.error = this.errorMessage(error);
    } finally {
      this.loading = false;
    }
  }

  // 根據篩選條件取得規則列表
  get filteredRules(): ComplianceRuleResponse[] {
    const query = this.searchText.trim().toLocaleLowerCase();
    return this.rules.filter(rule =>
      (this.selectedCategory === null || rule.categoryId === this.selectedCategory) &&
      (!this.selectedEnabled || rule.enabled === (this.selectedEnabled === 'true')) &&
      (!query || [rule.ruleCode, rule.pattern, rule.legalBasis, rule.reason].join(' ').toLocaleLowerCase().includes(query))
    );
  }

  categoryName(id: number): string {
    return this.categories.find(category => category.id === id)?.name ?? '類別 ' + id;
  }

  // 開啟新增與編輯表單
  openNewRule(): void {
    this.editingId = null;
    this.draft = this.emptyRule();
    this.draft.categoryId = this.selectedCategory ?? this.categories[0]?.id ?? 0;
    this.error = '';
    this.showEditor = true;
  }

  editRule(rule: ComplianceRuleResponse): void {
    this.editingId = rule.id;
    this.draft = { ...rule, pattern: rule.pattern ?? '', suggestion: rule.suggestion ?? '' };
    this.error = '';
    this.showEditor = true;
  }

  // 表單欄位驗證
  get valid(): boolean {
    return !!(this.draft.ruleCode.trim() && this.draft.ruleCode.trim().length <= 50 &&
      this.draft.categoryId && this.draft.pattern.trim() && this.draft.legalBasis.trim() &&
      this.draft.reason.trim() && this.matchTypes.includes(this.draft.matchType) && this.levels.includes(this.draft.riskLevel));
  }

  // 儲存新增與編輯結果
  async saveRule(): Promise<void> {
    if (!this.valid || this.busy) return;
    this.busy = true;
    this.error = '';
    this.notice = '';
    const input: RuleInput = {
      ruleCode: this.draft.ruleCode.trim(), categoryId: this.draft.categoryId,
      matchType: this.draft.matchType, pattern: this.draft.pattern.trim(),
      riskLevel: this.draft.riskLevel, legalBasis: this.draft.legalBasis.trim(),
      reason: this.draft.reason.trim(), suggestion: this.draft.suggestion.trim()
    };
    try {
      const response = this.editingId === null
        ? await firstValueFrom(this.api.create(input))
        : await firstValueFrom(this.api.update(this.editingId, { ...input, enabled: this.draft.enabled }));
      const saved = this.unwrap(response);
      this.rules = this.editingId === null ? [saved, ...this.rules] : this.rules.map(rule => rule.id === saved.id ? saved : rule);
      this.showEditor = false;
      this.notice = '規則已儲存';
    } catch (error) {
      this.error = this.errorMessage(error);
    } finally {
      this.busy = false;
    }
  }

  // 啟用或停用規則
  async toggleRule(rule: ComplianceRuleResponse): Promise<void> {
    if (this.busy) return;
    this.busy = true;
    this.error = '';
    this.notice = '';
    try {
      const saved = this.unwrap(await firstValueFrom(this.api.setEnabled(rule.id, !rule.enabled)));
      this.rules = this.rules.map(item => item.id === saved.id ? saved : item);
      this.notice = saved.enabled ? '規則已啟用' : '規則已停用';
    } catch (error) {
      this.error = this.errorMessage(error);
    } finally {
      this.busy = false;
    }
  }

  // 匯入 CSV 規則
  async onCsvSelected(event: Event): Promise<void> {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0];
    input.value = '';
    if (!file || this.busy) return;
    this.error = '';
    this.notice = '';
    this.busy = true;
    let count = 0;
    try {
      const rows = this.parseCsv((await file.text()).replace(/^\uFEFF/, ''));
      const header = rows.shift()?.map(value => value.trim());
      const expected = ['ruleCode', 'categoryCode', 'matchType', 'pattern', 'riskLevel', 'legalBasis', 'reason', 'suggestion'];
      if (!header || expected.some((name, index) => header[index] !== name)) throw new Error('CSV 欄位標題格式不正確');
      const inputs = rows.map((row, index): RuleInput => {
        const [ruleCode, categoryCode, matchType, pattern, riskLevel, legalBasis, reason, suggestion = ''] = row.map(value => value.trim());
        const category = this.categories.find(item => item.code === categoryCode);
        if (!ruleCode || ruleCode.length > 50 || !category || !this.matchTypes.includes(matchType) ||
          !pattern || !this.levels.includes(riskLevel) || !legalBasis || !reason) throw new Error('CSV 第 ' + (index + 2) + ' 列資料不完整或格式錯誤');
        return { ruleCode, categoryId: category.id, matchType, pattern, riskLevel, legalBasis, reason, suggestion };
      });
      for (const item of inputs) {
        const saved = this.unwrap(await firstValueFrom(this.api.create(item)));
        this.rules = [saved, ...this.rules];
        count++;
      }
      this.notice = '已匯入 ' + count + ' 筆規則';
    } catch (error) {
      this.error = '已匯入 ' + count + ' 筆。' + this.errorMessage(error);
    } finally {
      this.busy = false;
    }
  }

  private parseCsv(text: string): string[][] {
    const rows: string[][] = [];
    let row: string[] = [], field = '', quoted = false;
    for (let i = 0; i < text.length; i++) {
      const char = text[i];
      if (char === '"') {
        if (quoted && text[i + 1] === '"') { field += '"'; i++; }
        else quoted = !quoted;
      } else if (!quoted && char === ',') { row.push(field); field = ''; }
      else if (!quoted && (char === '\n' || char === '\r')) {
        if (char === '\r' && text[i + 1] === '\n') i++;
        row.push(field);
        if (row.some(value => value.trim())) rows.push(row);
        row = []; field = '';
      } else field += char;
    }
    if (quoted) throw new Error('CSV 引號未正確結束');
    row.push(field);
    if (row.some(value => value.trim())) rows.push(row);
    return rows;
  }

  private unwrap<T>(response: ApiResponse<T>): T {
    if (response.code !== 200 || response.data === null) throw new Error(response.message || '操作失敗');
    return response.data;
  }

  private errorMessage(error: unknown): string {
    const detail = error as { error?: { message?: string }; message?: string; status?: number };
    return detail?.error?.message || (detail?.status === 0 ? '無法連線至後端，請稍後重試' : detail?.message || '操作失敗');
  }

  private emptyRule() {
    return { ruleCode: '', categoryId: 0, matchType: 'KEYWORD', pattern: '', riskLevel: 'HINT',
      legalBasis: '', reason: '', suggestion: '', enabled: true };
  }
}
