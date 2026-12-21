import { CommonModule } from '@angular/common';
import { Component } from '@angular/core';
import { FormsModule } from '@angular/forms';

type RuleLevel = '白名單' | '提醒' | '警示';

interface Rule {
  code: string;
  content: string;
  type: '關鍵字' | '片語';
  level: RuleLevel;
  basis: string;
  enabled: boolean;
  category: string;
}

@Component({
  selector: 'app-rules',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './rules.component.html',
  styleUrl: './rules.component.scss'
})
export class RulesComponent {
  categories = ['全部品類', '食品', '保養品', '醫療器材', '一般商品'];
  selectedCategory = '食品';
  searchText = '';
  showEditor = false;
  editingCode: string | null = null;
  draft: Rule = this.emptyRule();

  rules: Rule[] = [
    { code: 'FD-ALW-001', content: '幫助消化', type: '關鍵字', level: '白名單', basis: '準則第 4 條附件一', enabled: true, category: '食品' },
    { code: 'FD-ALW-002', content: '促進新陳代謝', type: '關鍵字', level: '白名單', basis: '準則第 4 條附件一', enabled: true, category: '食品' },
    { code: 'FD-ALW-003', content: '使排便順暢', type: '關鍵字', level: '白名單', basis: '準則第 4 條附件一', enabled: true, category: '食品' },
    { code: 'FD-ALW-004', content: '調整體質', type: '關鍵字', level: '白名單', basis: '準則第 4 條附件一', enabled: true, category: '食品' },
    { code: 'FD-ALW-005', content: '營養補給', type: '關鍵字', level: '白名單', basis: '準則第 4 條附件一', enabled: true, category: '食品' },
    { code: 'FD-ALW-006', content: '青春美麗', type: '關鍵字', level: '白名單', basis: '準則第 4 條附件一', enabled: true, category: '食品' },
    { code: 'FD-ALW-007', content: '調節生理機能', type: '關鍵字', level: '白名單', basis: '準則第 4 條附件一', enabled: true, category: '食品' },
    { code: 'FD-ALW-008', content: '維持健康', type: '關鍵字', level: '提醒', basis: '準則第 4 條', enabled: true, category: '食品' },
    { code: 'FD-WRN-009', content: '改善疾病', type: '關鍵字', level: '警示', basis: '食品安全衛生管理法', enabled: true, category: '食品' },
    { code: 'FD-ALW-010', content: '促進健康', type: '片語', level: '白名單', basis: '準則第 4 條附件一', enabled: false, category: '食品' },
    { code: 'BC-ALW-001', content: '保濕潤澤', type: '關鍵字', level: '白名單', basis: '化粧品相關規定', enabled: true, category: '保養品' },
    { code: 'MD-WRN-001', content: '治療疼痛', type: '關鍵字', level: '警示', basis: '醫療器材管理法', enabled: true, category: '醫療器材' }
  ];

  get filteredRules(): Rule[] {
    const query = this.searchText.trim().toLocaleLowerCase();
    return this.rules.filter(rule =>
      (this.selectedCategory === '全部品類' || rule.category === this.selectedCategory) &&
      (!query || `${rule.code} ${rule.content} ${rule.basis}`.toLocaleLowerCase().includes(query))
    );
  }

  openNewRule(): void {
    this.editingCode = null;
    this.draft = this.emptyRule();
    this.draft.category = this.selectedCategory === '全部品類' ? '食品' : this.selectedCategory;
    this.showEditor = true;
  }

  editRule(rule: Rule): void {
    this.editingCode = rule.code;
    this.draft = { ...rule };
    this.showEditor = true;
  }

  saveRule(): void {
    if (!this.draft.content.trim() || !this.draft.basis.trim()) return;
    if (this.editingCode) {
      this.rules = this.rules.map(rule => rule.code === this.editingCode ? { ...this.draft } : rule);
    } else {
      const prefix = this.categoryPrefix(this.draft.category);
      const levelCode = this.draft.level === '白名單' ? 'ALW' : this.draft.level === '提醒' ? 'WRN' : 'BLK';
      const nextNumber = this.rules.filter(rule => rule.category === this.draft.category).length + 1;
      const code = `${prefix}-${levelCode}-${String(nextNumber).padStart(3, '0')}`;
      this.rules = [{ ...this.draft, code }, ...this.rules];
    }
    this.showEditor = false;
  }

  onCsvSelected(event: Event): void {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0];
    if (!file) return;

    const reader = new FileReader();
    reader.onload = () => {
      const lines = String(reader.result ?? '').replace(/^\uFEFF/, '').split(/\r?\n/).filter(Boolean);
      const imported: Rule[] = lines.slice(1).map((line, index) => {
        const [category, content, type, level, basis, enabled] = line.split(',').map(value => value.trim());
        return {
          code: `${this.categoryPrefix(category)}-CSV-${String(index + 1).padStart(3, '0')}`,
          content,
          type: (type === '片語' ? '片語' : '關鍵字') as Rule['type'],
          level: (['白名單', '提醒', '警示'].includes(level) ? level : '白名單') as RuleLevel,
          basis: basis || 'CSV 匯入',
          enabled: enabled !== '停用',
          category: this.categories.includes(category) && category !== '全部品類' ? category : this.selectedCategory
        };
      }).filter(rule => rule.content);

      this.rules = [...imported, ...this.rules];
    };
    reader.readAsText(file);
    input.value = '';
  }

  private categoryPrefix(category: string): string {
    if (category === '食品') return 'FD';
    if (category === '保養品') return 'BC';
    if (category === '醫療器材') return 'MD';
    return 'GE';
  }

  private emptyRule(): Rule {
    return { code: '', content: '', type: '關鍵字', level: '白名單', basis: '', enabled: true, category: '食品' };
  }
}
