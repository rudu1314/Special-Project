import { Component, OnDestroy, OnInit, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';

interface CopyImportData {
  title: string;
  sellingPoints: string[];
  description: string;
}

interface CopyReviewResponse {
  copyId: number;
  versionId: number;
  currentVersion: number;
  data: CopyImportData;
}

interface CopyImportEditResponse {
  fileName: string;
  content: string;
  data: CopyImportData;
}

interface ProductDetailsResponse {
  id: number;
  name: string;
  category: string;
  channel: string;
}

@Component({
  selector: 'app-copies-import',
  imports: [RouterLink],
  templateUrl: './copies-import.component.html',
  styleUrl: './copies-import.component.scss'
})
export class CopiesImportComponent implements OnInit, OnDestroy {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);
  private readonly productsApiUrl = 'http://localhost:8080/api/products';
  productId: number | null = null;
  productName = '台南青仁黑豆茶';
  productCategory = '食品';
  productChannel = '電商';
  isLoadingProduct = false;
  productLoadError = '';
  activeTab: 'template' | 'import' = 'template';
  selectedTemplate = 'ecommerce-v1';
  copyTitle = '';
  sellingPoints = ['', '', ''];
  description = '';
  isGenerating = false;
  elapsedSeconds = 0;
  progress = 0;
  importMessage = '';
  batchFiles: File[] = [];
  batchMessage = '';
  batchLoadingFile = '';
  batchSavingFile = '';
  activeBatchFileKey = '';
  batchFileMessages: Record<string, string> = {};

  private readonly apiBaseUrl = 'http://localhost:8080/api/copies-import';
  private elapsedTimer?: ReturnType<typeof setInterval>;
  private progressTimer?: ReturnType<typeof setInterval>;

  ngOnInit(): void {
    const routeId = this.route.snapshot.paramMap.get('id');
    if (!routeId) return;

    this.productId = Number(routeId);
    this.isLoadingProduct = true;
    this.http.get<ProductDetailsResponse>(`${this.productsApiUrl}/${this.productId}`).subscribe({
      next: product => {
        this.productName = product.name;
        this.productCategory = product.category;
        this.productChannel = product.channel;
        this.isLoadingProduct = false;
      },
      error: () => {
        this.productLoadError = '無法載入商品資料，請確認後端服務與商品 ID。';
        this.isLoadingProduct = false;
      }
    });
  }

  selectTab(tab: 'template' | 'import'): void {
    this.cancelGeneration();
    this.activeTab = tab;
  }

  updateTemplate(template: string): void {
    this.selectedTemplate = template;
  }

  updateCopyTitle(value: string): void {
    this.copyTitle = value;
    this.markActiveBatchFileDirty();
  }

  updateSellingPoint(index: number, value: string): void {
    this.sellingPoints[index] = value;
    this.markActiveBatchFileDirty();
  }

  updateDescription(value: string): void {
    this.description = value;
    this.markActiveBatchFileDirty();
  }

  areImportFieldsDisabled(): boolean {
    const waitingForBatchFileEdit = this.batchFiles.length > 1 && !this.activeBatchFileKey;
    return waitingForBatchFileEdit || !!this.batchLoadingFile || !!this.batchSavingFile;
  }

  selectBatchFiles(event: Event): void {
    const input = event.target as HTMLInputElement;
    const selectedFiles = Array.from(input.files ?? []);
    const txtFiles = selectedFiles.filter(file => file.name.toLowerCase().endsWith('.txt'));

    this.batchFiles = txtFiles;
    this.batchMessage = txtFiles.length !== selectedFiles.length
      ? '已略過非 .txt 檔案'
      : txtFiles.length === 1
        ? '已選擇 1 個 TXT 檔案；選擇兩個以上可檢視批次清單'
        : '';
    this.activeBatchFileKey = '';
    this.batchFileMessages = {};

    if (txtFiles.length === 0 && selectedFiles.length > 0) {
      this.batchMessage = '請選擇 .txt 檔案';
    }

    input.value = '';
  }

  clearBatchFiles(): void {
    this.batchFiles = [];
    this.batchMessage = '';
    this.batchLoadingFile = '';
    this.batchSavingFile = '';
    this.activeBatchFileKey = '';
    this.batchFileMessages = {};
  }

  removeBatchFile(file: File): void {
    const fileKey = this.getBatchFileKey(file);
    this.batchFiles = this.batchFiles.filter(batchFile => batchFile !== file);
    delete this.batchFileMessages[fileKey];
    if (this.activeBatchFileKey === fileKey) this.activeBatchFileKey = '';

    if (this.batchFiles.length <= 1) {
      this.batchMessage = this.batchFiles.length === 1
        ? '已選擇 1 個 TXT 檔案；選擇兩個以上可檢視批次清單'
        : '';
    }
  }

  getBatchFileKey(file: File): string {
    return `${file.name}-${file.lastModified}-${file.size}`;
  }

  isBatchFileDirty(file: File): boolean {
    const message = this.batchFileMessages[this.getBatchFileKey(file)] ?? '';
    return message === '有未保存的修改' || message.startsWith('保存失敗：');
  }

  isBatchFileError(file: File): boolean {
    const message = this.batchFileMessages[this.getBatchFileKey(file)] ?? '';
    return message.includes('失敗') || message.includes('錯誤');
  }

  async editBatchFile(file: File): Promise<void> {
    const fileKey = this.getBatchFileKey(file);
    this.batchLoadingFile = fileKey;
    this.activeBatchFileKey = '';
    this.batchFileMessages[fileKey] = '';
    this.importMessage = '';

    try {
      const result = await this.parseCopyFile(file);

      this.copyTitle = result.title ?? '';
      this.sellingPoints = [
        result.sellingPoints[0] ?? '',
        result.sellingPoints[1] ?? '',
        result.sellingPoints[2] ?? ''
      ];
      this.description = result.description ?? '';
      this.activeBatchFileKey = fileKey;
      this.batchFileMessages[fileKey] = '已帶入左側欄位';
    } catch (error) {
      this.batchFileMessages[fileKey] = error instanceof Error
        ? error.message
        : '檔案解析失敗，請確認後端服務';
    } finally {
      this.batchLoadingFile = '';
    }
  }

  async saveBatchFile(file: File): Promise<void> {
    const fileKey = this.getBatchFileKey(file);
    if (this.activeBatchFileKey !== fileKey) return;

    this.batchSavingFile = fileKey;
    this.batchFileMessages[fileKey] = '保存中…';

    const formData = new FormData();
    formData.append('file', file);
    formData.append('data', new Blob([JSON.stringify({
      title: this.copyTitle.trim(),
      sellingPoints: this.sellingPoints.map(point => point.trim()),
      description: this.description.trim()
    })], { type: 'application/json' }));

    try {
      const response = await fetch(`${this.apiBaseUrl}/edit`, {
        method: 'POST',
        body: formData
      });
      const result = await this.readResponse<CopyImportEditResponse>(response);
      if (!result.content) throw new Error('後端沒有回傳更新後的 TXT 內容');

      const updatedFile = new File([result.content], result.fileName || file.name, {
        type: 'text/plain;charset=utf-8',
        lastModified: Date.now()
      });
      const index = this.batchFiles.indexOf(file);
      if (index >= 0) {
        this.batchFiles = this.batchFiles.map((batchFile, batchIndex) =>
          batchIndex === index ? updatedFile : batchFile
        );
      }

      const updatedKey = this.getBatchFileKey(updatedFile);
      delete this.batchFileMessages[fileKey];
      this.activeBatchFileKey = updatedKey;
      this.batchFileMessages[updatedKey] = '已保存至暫存檔';
    } catch (error) {
      const message = error instanceof Error ? error.message : '請確認後端服務';
      this.batchFileMessages[fileKey] = `保存失敗：${message}（修改未保存）`;
    } finally {
      this.batchSavingFile = '';
    }
  }

  private markActiveBatchFileDirty(): void {
    if (this.activeBatchFileKey) {
      this.batchFileMessages[this.activeBatchFileKey] = '有未保存的修改';
    }
  }

  private async parseCopyFile(file: File): Promise<CopyImportData> {
    const formData = new FormData();
    formData.append('file', file);

    const fileUrl = new URL(`${this.apiBaseUrl}/file`);
    const response = await fetch(fileUrl, {
      method: 'POST',
      body: formData
    });
    const result = await this.readResponse<CopyImportData>(response);
    if (!Array.isArray(result.sellingPoints)) {
      throw new Error('後端回應格式不正確，需包含 sellingPoints 陣列');
    }
    return result;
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

    try {
      const result = await this.parseCopyFile(file);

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

    let payload: CopyImportData = {
      title: this.copyTitle.trim(),
      sellingPoints: this.sellingPoints.map(point => point.trim()),
      description: this.description.trim()
    };

    const activeBatchFile = this.batchFiles.find(file => this.getBatchFileKey(file) === this.activeBatchFileKey);
    if (activeBatchFile && this.isBatchFileDirty(activeBatchFile)) {
      this.importMessage = '請先保存目前修改，再進行檢核';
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
      if (this.batchFiles.length > 0) {
        const batchForm = new FormData();
        this.batchFiles.forEach(file => batchForm.append('files', file, file.name));

        const batchUrl = new URL(`${this.apiBaseUrl}/batch`);
        if (this.productId !== null) batchUrl.searchParams.set('productId', String(this.productId));
        const batchResponse = await fetch(batchUrl, {
          method: 'POST',
          body: batchForm
        });
        const batchResults = await this.readResponse<CopyReviewResponse[]>(batchResponse);
        if (!Array.isArray(batchResults) || batchResults.some(result => !result?.data || !Array.isArray(result.data.sellingPoints))) {
          throw new Error('批次匯入 API 回應格式不正確');
        }

        const batchData = batchResults.map(result => result.data);
        sessionStorage.setItem('pendingCopiesImport', JSON.stringify(batchData));
        await this.router.navigateByUrl('/copies');
        return;
      }

      const missing: string[] = [];
      if (!payload.title) missing.push('標題');
      payload.sellingPoints.forEach((point, index) => {
        if (!point) missing.push(`賣點 ${index + 1}`);
      });
      if (!payload.description) missing.push('描述');
      if (missing.length) {
        this.importMessage = `請先填寫：${missing.join('、')}`;
        this.cancelGeneration();
        return;
      }

      const response = await fetch(`${this.apiBaseUrl}/text`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ ...payload, productId: this.productId })
      });
      const result = await this.readResponse<CopyReviewResponse>(response);

      if (!result.data || !Array.isArray(result.data.sellingPoints)) {
        throw new Error('文案匯入 API 回應格式不正確');
      }
      sessionStorage.setItem('pendingCopiesImport', JSON.stringify([result.data]));
      await this.router.navigateByUrl('/copies');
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
