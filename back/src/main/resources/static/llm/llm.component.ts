import { CommonModule } from '@angular/common';
import { Component, HostListener } from '@angular/core';
import { FormsModule } from '@angular/forms';

type RiskLevel = 'HIGH' | 'MEDIUM' | 'HINT';
type Field = 'TITLE' | 'BULLET' | 'DESCRIPTION';

interface Finding {
  field: Field;
  bulletIndex: number | null;
  matchedText: string;
  start: number;
  end: number;
  riskLevel: RiskLevel;
  legalBasis: string;
  reason: string;
  suggestion: string | null;
}

interface CheckResult {
  hasIssues: boolean;
  submittable: boolean;
  summary: { high: number; medium: number; hint: number };
  findings: Finding[];
  disclaimer: string;
}

interface Segment { text: string; risk: RiskLevel | null; }

@Component({
  selector: 'app-llm',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './llm.component.html',
  styleUrl: './llm.component.scss',
})
export class LlmComponent {
  title = '天然酵素飲';
  bulletsText = '幫助排毒，身體更輕盈\n清爽酸甜，餐後一杯剛剛好';
  description = '每天一杯，有助降血壓，適合忙碌的上班族。';

  checking = false;
  result: CheckResult | null = null;
  error = '';
  importNote = '';
  submitted = { title: '', bullets: [] as string[], description: '' };

  readonly fieldLabel: Record<Field, string> = {
    TITLE: '標題', BULLET: '賣點', DESCRIPTION: '描述',
  };
  readonly riskLabel: Record<RiskLevel, string> = {
    HIGH: '高風險', MEDIUM: '中風險', HINT: '提示',
  };

  get bannerClass(): string {
    if (!this.result) return '';
    if (!this.result.hasIssues) return 'ok';
    return this.result.submittable ? 'warn' : 'bad';
  }

  get bannerIcon(): string {
    if (!this.result) return '';
    if (!this.result.hasIssues) return '✓';
    return this.result.submittable ? '!' : '✗';
  }

  get bannerText(): string {
    if (!this.result) return '';
    if (!this.result.hasIssues) return '未發現問題，可以送審';
    if (!this.result.submittable) return '有高風險詞句，不可送審。請先修正下方標紅的內容。';
    return '無高風險，可以送審，但有中低風險詞句，建議先修正。';
  }

  @HostListener('document:keydown', ['$event'])
  onKeydown(event: KeyboardEvent): void {
    if ((event.ctrlKey || event.metaKey) && event.key === 'Enter' && !this.checking) {
      void this.check();
    }
  }


  /** 匯入 .txt：支援「標題：/賣點：/描述：」標籤格式，賣點一行一點；
   *  沒有標籤時第一行當標題、- 或 • 開頭當賣點、其餘當描述。 */
  async importTxt(event: Event): Promise<void> {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0];
    input.value = '';
    if (!file) return;
    try {
      const parsed = this.parseCopyText(await file.text());
      if (!parsed.title && !parsed.bullets.length && !parsed.description) {
        this.importNote = '匯入失敗：檔案是空的，或讀不到文字內容。';
        return;
      }
      this.title = parsed.title;
      this.bulletsText = parsed.bullets.join('\n');
      this.description = parsed.description;
      this.importNote = `已匯入「${file.name}」：標題${parsed.title ? ' ✓' : '（無）'}、`
        + `賣點 ${parsed.bullets.length} 點、描述 ${parsed.description.length} 字。確認內容後按「開始檢核」。`;
    } catch {
      this.importNote = '匯入失敗：讀取檔案時發生錯誤，請確認是 .txt 文字檔。';
    }
  }

  private parseCopyText(text: string): { title: string; bullets: string[]; description: string } {
    const lines = text.replace(/^\uFEFF/, '').split(/\r?\n/);
    const out = { title: '', bullets: [] as string[], description: '' };
    const descLines: string[] = [];
    const labelRe = /^\s*(標題|賣點|描述)\s*[:：]\s*(.*)$/;
    const hasLabels = lines.some(l => labelRe.test(l));
    let section: string | null = null;
    for (const raw of lines) {
      const line = raw.trim();
      const m = line.match(labelRe);
      if (m) {
        section = m[1];
        if (m[2]) {
          if (section === '標題') out.title = m[2];
          else if (section === '賣點') out.bullets.push(m[2].replace(/^[-•·]\s*/, ''));
          else descLines.push(m[2]);
        }
        continue;
      }
      if (!line) continue;
      if (hasLabels) {
        if (section === '賣點') out.bullets.push(line.replace(/^[-•·]\s*/, ''));
        else if (section === '描述') descLines.push(line);
        else if (!out.title) out.title = line;
      } else if (!out.title) {
        out.title = line;
      } else if (/^[-•·]\s*/.test(line)) {
        out.bullets.push(line.replace(/^[-•·]\s*/, ''));
      } else {
        descLines.push(line);
      }
    }
    out.description = descLines.join('\n');
    return out;
  }

  fillClean(): void {
    this.title = '天然酵素飲';
    this.bulletsText = '清爽酸甜，餐後一杯剛剛好\n嚴選在地水果，低溫發酵';
    this.description = '以新鮮水果低溫發酵製成，口感清爽，適合日常飲用。';
  }

  // AI 限流（HTTP 503）自動重試：倒數等待額度恢復後重送，最多 2 次。
  private async fetchWithRateLimitRetry(url: string, init: RequestInit): Promise<Response> {
    for (let attempt = 0; ; attempt++) {
      const res = await fetch(url, init);
      if (res.status !== 503 || attempt >= 2) return res;
      for (let wait = 25; wait > 0; wait--) {
        this.error = `AI 額度忙碌中，${wait} 秒後自動重試檢核（第 ${attempt + 1} 次）…`;
        await new Promise((resolve) => setTimeout(resolve, 1000));
      }
      this.error = '';
    }
  }

  async check(): Promise<void> {
    const bullets = this.bulletsText.split('\n').map(s => s.trim()).filter(Boolean);
    this.submitted = { title: this.title, bullets, description: this.description };
    this.checking = true;
    this.error = '';
    this.result = null;
    try {
      const res = await this.fetchWithRateLimitRetry('/api/v1/compliance/check', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(this.submitted),
      });
      const data = await res.json().catch(() => ({}));
      if (!res.ok) {
        this.error = `檢核失敗（HTTP ${res.status}）：${data.message || '未知錯誤'}`;
        return;
      }
      this.result = data as CheckResult;
    } catch {
      this.error = '連不上後端，請確認應用程式有啟動。';
    } finally {
      this.checking = false;
    }
  }

  /** 依後端回傳的 start/end 切段，讓模板逐段標色。 */
  segments(text: string, field: Field, bulletIndex?: number): Segment[] {
    if (!this.result) return [{ text, risk: null }];
    const findings = this.result.findings
      .filter(f => f.field === field && (field !== 'BULLET' || f.bulletIndex === bulletIndex))
      .sort((a, b) => b.start - a.start);
    let segments: Segment[] = [{ text, risk: null }];
    for (const f of findings) {
      const next: Segment[] = [];
      let pos = 0;
      for (const seg of segments) {
        const segStart = pos;
        const segEnd = pos + seg.text.length;
        pos = segEnd;
        if (seg.risk || f.end <= segStart || f.start >= segEnd) {
          next.push(seg);
          continue;
        }
        const a = Math.max(f.start, segStart) - segStart;
        const b = Math.min(f.end, segEnd) - segStart;
        if (a > 0) next.push({ text: seg.text.slice(0, a), risk: null });
        next.push({ text: seg.text.slice(a, b), risk: f.riskLevel });
        if (b < seg.text.length) next.push({ text: seg.text.slice(b), risk: null });
      }
      segments = next;
    }
    return segments;
  }
}
