import { Component, OnInit } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';

interface ReviewIssue {
  id: number;
  level: 'high' | 'medium';
  phrase: string;
  rule: string;
  reason: string;
  suggestion: string;
}

interface GeneratedCopyResponse {
  copyId: number;
  versionNo: number;
  title: string;
  bullets: string[];
  description: string;
}

interface CopySnapshot {
  title: string;
  points: string[];
  description: string;
}

@Component({
  selector: 'app-copies-create',
  standalone: true,
  imports: [RouterLink],
  templateUrl: './copies-create.component.html',
  styleUrl: './copies-create.component.scss',
})
export class CopiesCreateComponent implements OnInit {
  selectedProductId: number | null = null;
  selectedChannel = '';

  copyId: number | null = null;
  copyTitle = '';
  sellingPoints: string[] = [];
  description = '';
  version = 0;

  isGenerating = false;
  generationError = '';
  generationMessage = '';
  isComplianceChecked = false;

  isEditing = false;
  isSaving = false;
  showHistory = false;
  imageName = '';

  issues: ReviewIssue[] = [];

  private savedCopy: CopySnapshot = {
    title: '',
    points: [],
    description: '',
  };

  constructor(private readonly route: ActivatedRoute) {}

  ngOnInit(): void {
    const productIdParam = this.route.snapshot.queryParamMap.get('productId');

    const channelParam = this.route.snapshot.queryParamMap.get('channel');

    if (productIdParam) {
      const productId = Number(productIdParam);

      if (Number.isInteger(productId) && productId > 0) {
        this.selectedProductId = productId;
      }
    }

    this.selectedChannel = channelParam?.trim() ?? '';

    if (this.selectedProductId !== null && this.selectedChannel) {
      void this.generateCopy();
    } else {
      this.generationError = '網址需要包含有效的 productId 和 channel。';
    }
  }

  async generateCopy(): Promise<void> {
    this.generationError = '';
    this.generationMessage = '';

    if (this.selectedProductId === null) {
      this.generationError = '網址中找不到有效的商品 ID。';
      return;
    }

    if (!this.selectedChannel.trim()) {
      this.generationError = '網址中找不到目標通路。';
      return;
    }

    this.isGenerating = true;

    try {
      const response = await fetch('/backend/copies/generate', {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          Accept: 'application/json',
        },
        body: JSON.stringify({
          productId: this.selectedProductId,
          channel: this.selectedChannel,
        }),
      });

      const responseText = await response.text();

      if (!response.ok) {
        throw new Error(this.getErrorMessage(responseText, response.status));
      }

      const result = JSON.parse(responseText) as GeneratedCopyResponse;

      if (
        !result ||
        typeof result.title !== 'string' ||
        !Array.isArray(result.bullets) ||
        typeof result.description !== 'string'
      ) {
        throw new Error('後端回傳的文案格式不正確。');
      }

      this.copyId = result.copyId;
      this.version = result.versionNo;
      this.copyTitle = result.title;
      this.sellingPoints = [...result.bullets];
      this.description = result.description;

      this.savedCopy = this.createSnapshot();
      this.issues = [];
      this.isComplianceChecked = false;
      this.isEditing = false;
      this.generationMessage = '文案已生成，尚未執行法規檢核。';
    } catch (error) {
      this.generationError =
        error instanceof Error
          ? error.message
          : '生成文案時發生錯誤，請稍後再試。';
    } finally {
      this.isGenerating = false;
    }
  }

  beginEdit(): void {
    this.savedCopy = this.createSnapshot();
    this.isEditing = true;
  }

  updateTitle(value: string): void {
    this.copyTitle = value;
  }

  updatePoint(index: number, value: string): void {
    this.sellingPoints[index] = value;
  }

  updateDescription(value: string): void {
    this.description = value;
  }

  async saveNewVersion(): Promise<void> {
    if (
      this.isSaving ||
      this.copyId === null ||
      this.selectedProductId === null
    )
      return;
    if (
      !this.copyTitle.trim() ||
      !this.description.trim() ||
      this.sellingPoints.some((point) => !point.trim())
    ) {
      this.generationError = '請填寫標題、賣點和描述。';
      return;
    }

    this.isSaving = true;
    this.generationError = '';
    this.generationMessage = '';
    try {
      const response = await fetch(`/backend/copies/${this.copyId}`, {
        method: 'PUT',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          productId: this.selectedProductId,
          title: this.copyTitle.trim(),
          bullets: this.sellingPoints.map((point) => point.trim()),
          description: this.description.trim(),
        }),
      });
      const body = await response.text();
      if (!response.ok)
        throw new Error(this.getErrorMessage(body, response.status));
      const saved = JSON.parse(body) as { currentVersion: number };
      this.version = saved.currentVersion;
      this.copyTitle = this.copyTitle.trim();
      this.sellingPoints = this.sellingPoints.map((point) => point.trim());
      this.description = this.description.trim();
      this.savedCopy = this.createSnapshot();
      this.isEditing = false;
      this.generationMessage = '文案修改已儲存。';
    } catch (error) {
      this.generationError =
        error instanceof Error ? error.message : '儲存失敗。';
    } finally {
      this.isSaving = false;
    }
  }

  cancelEdit(): void {
    this.copyTitle = this.savedCopy.title;
    this.sellingPoints = [...this.savedCopy.points];
    this.description = this.savedCopy.description;
    this.isEditing = false;
  }

  toggleHistory(): void {
    this.showHistory = !this.showHistory;
  }

  applySuggestion(issueId: number): void {
    this.issues = this.issues.filter((issue) => issue.id !== issueId);
  }

  onImageSelected(event: Event): void {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0];

    if (!file) return;

    if (file.size > 5 * 1024 * 1024) {
      this.imageName = '檔案超過 5 MB，請重新選擇';
      input.value = '';
      return;
    }

    this.imageName = file.name;
  }

  private createSnapshot(): CopySnapshot {
    return {
      title: this.copyTitle,
      points: [...this.sellingPoints],
      description: this.description,
    };
  }

  private getErrorMessage(responseText: string, status: number): string {
    if (!responseText.trim()) {
      return `生成失敗（HTTP ${status}）。`;
    }

    try {
      const body = JSON.parse(responseText) as {
        message?: string;
        error?: string;
      };

      return body.message ?? body.error ?? `生成失敗（HTTP ${status}）。`;
    } catch {
      return responseText;
    }
  }
}
