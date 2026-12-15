import { Component, OnDestroy } from '@angular/core';
import { RouterLink } from '@angular/router';

interface CopyImportData {
  title: string;
  sellingPoints: string[];
  description: string;
}

interface CopyReviewResponse extends CopyImportData {
  copyId?: number;
  status?: string;
}

@Component({
  selector: 'app-copies-import',
  imports: [RouterLink],
  templateUrl: './copies-import.component.html',
  styleUrl: './copies-import.component.scss'
})
export class CopiesImportComponent implements OnDestroy {
  activeTab: 'template' | 'import' = 'template';
  selectedTemplate = 'ecommerce-v1';
  copyTitle = '';
  sellingPoints = ['', '', ''];
  description = '';
  isGenerating = false;
  elapsedSeconds = 0;
  progress = 0;
  importMessage = '';

  private readonly apiBaseUrl = 'http://localhost:8080/api/copies-import';
  private elapsedTimer?: ReturnType<typeof setInterval>;
  private progressTimer?: ReturnType<typeof setInterval>;

  selectTab(tab: 'template' | 'import'): void {
    this.cancelGeneration();
    this.activeTab = tab;
  }

  updateTemplate(template: string): void {
    this.selectedTemplate = template;
  }

  updateCopyTitle(value: string): void {
    this.copyTitle = value;
  }

  updateSellingPoint(index: number, value: string): void {
    this.sellingPoints[index] = value;
  }

  updateDescription(value: string): void {
    this.description = value;
  }

  async importCopyFile(event: Event): Promise<void> {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0];
    this.importMessage = '';
    if (!file) return;

    if (!file.name.toLowerCase().endsWith('.txt')) {
      this.importMessage = '請選擇 .txt 檔案';
      input.value = '';
      return;
    }

    const formData = new FormData();
    formData.append('file', file);

    try {
      const response = await fetch(`${this.apiBaseUrl}/file`, {
        method: 'POST',
        body: formData
      });
      const result = await this.readResponse<CopyImportData>(response);

      if (!Array.isArray(result.sellingPoints)) {
        throw new Error('後端回應格式不正確，需包含 sellingPoints 陣列');
      }

      this.copyTitle = result.title ?? '';
      this.sellingPoints = [
        result.sellingPoints[0] ?? '',
        result.sellingPoints[1] ?? '',
        result.sellingPoints[2] ?? ''
      ];
      this.description = result.description ?? '';

      const missing: string[] = [];
      if (!this.copyTitle.trim()) missing.push('標題');
      this.sellingPoints.forEach((point, index) => {
        if (!point.trim()) missing.push(`賣點 ${index + 1}`);
      });
      if (!this.description.trim()) missing.push('描述');

      this.importMessage = missing.length
        ? `檔案已解析；以下欄位沒有內容：${missing.join('、')}`
        : '文案已由後端解析並帶入欄位';
    } catch (error) {
      this.importMessage = error instanceof Error
        ? error.message
        : '檔案上傳失敗，請確認後端服務與 API 回應格式';
    } finally {
      input.value = '';
    }
  }

  async submitForReview(): Promise<void> {
    this.importMessage = '';

    const payload: CopyImportData = {
      title: this.copyTitle.trim(),
      sellingPoints: this.sellingPoints.map(point => point.trim()),
      description: this.description.trim()
    };

    const missing: string[] = [];
    if (!payload.title) missing.push('標題');
    payload.sellingPoints.forEach((point, index) => {
      if (!point) missing.push(`賣點 ${index + 1}`);
    });
    if (!payload.description) missing.push('描述');

    if (missing.length) {
      this.importMessage = `請先填寫：${missing.join('、')}`;
      return;
    }

    this.isGenerating = true;
    this.elapsedSeconds = 0;
    this.progress = 4;
    this.elapsedTimer = setInterval(() => this.elapsedSeconds += 1, 1000);
    this.progressTimer = setInterval(() => {
      this.progress = Math.min(this.progress + 1.5, 92);
    }, 300);

    try {
      const response = await fetch(`${this.apiBaseUrl}/text`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(payload)
      });
      const result = await this.readResponse<CopyReviewResponse>(response);

      // 供目前的檢核畫面讀取；後續可改由 copyId 從資料庫載入。
      sessionStorage.setItem('importedCopy', JSON.stringify({ ...payload, ...result }));
      window.location.href = result.copyId
        ? `/copies-create?id=${encodeURIComponent(String(result.copyId))}`
        : '/copies-create';
    } catch (error) {
      this.importMessage = error instanceof Error
        ? error.message
        : '送出檢核失敗，請確認後端服務與 API 回應格式';
      this.cancelGeneration();
    }
  }

  private async readResponse<T>(response: Response): Promise<T> {
    const result = await response.json().catch(() => ({}));
    if (!response.ok) {
      const message = result?.message || `API 呼叫失敗（HTTP ${response.status}）`;
      throw new Error(message);
    }
    return result as T;
  }

  startGeneration(): void {
    if (this.isGenerating) return;

    this.isGenerating = true;
    this.elapsedSeconds = 0;
    this.progress = 4;
    this.elapsedTimer = setInterval(() => this.elapsedSeconds += 1, 1000);
    this.progressTimer = setInterval(() => {
      this.progress = Math.min(this.progress + 1.5, 92);
    }, 300);
  }

  cancelGeneration(): void {
    if (this.elapsedTimer) clearInterval(this.elapsedTimer);
    if (this.progressTimer) clearInterval(this.progressTimer);
    this.elapsedTimer = undefined;
    this.progressTimer = undefined;
    this.isGenerating = false;
    this.elapsedSeconds = 0;
    this.progress = 0;
  }

  ngOnDestroy(): void {
    this.cancelGeneration();
  }
}
