import { Component, OnDestroy, OnInit, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';

interface CopyImportData {
  title: string;
  sellingPoints: string[];
  description: string;
}

interface CopyReviewResponse extends CopyImportData {
  copyId?: number;
  status?: string;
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
  productName = '';
  productCategory = '';
  productChannel = '';
  isLoadingProduct = false;
  productLoadError = '';

  ngOnInit(): void {
    const id = this.route.snapshot.queryParamMap.get('productId');
    if (!id || !Number.isFinite(Number(id))) {
      this.productLoadError = '請先從商品頁選擇商品。';
      return;
    }

    this.productId = Number(id);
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
  private readonly copiesApiUrl = 'http://localhost:8080/copies';

private async saveCopyToBackend(data: CopyImportData): Promise<void> {
  if (!this.productId) {
    throw new Error('找不到商品 ID，請先從商品頁選擇商品');
  }

  const response = await fetch(this.copiesApiUrl, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json'
    },
    body: JSON.stringify({
      productId: this.productId,
      source: 'IMPORT',
      title: data.title,
      bullets: data.sellingPoints,
      description: data.description
    })
  });

  await this.readResponse(response);
}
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
  const content = await file.text();

  const lines = content
    .replace(/^\uFEFF/, '')
    .replace(/\r\n/g, '\n')
    .split('\n');

  // 取得文案標題
  const titleLine = lines.find(line =>
    /^文案標題\s*[:：]/.test(line.trim())
  );

  const title = titleLine
    ? titleLine.trim().replace(/^文案標題\s*[:：]\s*/, '')
    : '';

  // 取得三點賣點
  const sellingPoints = ['', '', ''];

  const bulletStart = lines.findIndex(line =>
    /^三點賣點\s*[:：]?\s*$/.test(line.trim())
  );

  if (bulletStart >= 0) {
    for (let i = bulletStart + 1; i < lines.length; i++) {
      const line = lines[i].trim();

      if (/^商品描述\s*[:：]/.test(line)) break;

      const match = line.match(/^([1-3])[.、．]\s*(.*)$/);

      if (match) {
        sellingPoints[Number(match[1]) - 1] = match[2].trim();
      }
    }
  }

  // 取得商品描述
  const descriptionStart = lines.findIndex(line =>
    /^商品描述\s*[:：]/.test(line.trim())
  );

  let description = '';

  if (descriptionStart >= 0) {
    const firstLine = lines[descriptionStart]
      .trim()
      .replace(/^商品描述\s*[:：]\s*/, '');

    const descriptionLines = [firstLine];

    for (let i = descriptionStart + 1; i < lines.length; i++) {
      if (/^免責聲明\s*[:：]/.test(lines[i].trim())) break;
      descriptionLines.push(lines[i]);
    }

    description = descriptionLines.join('\n').trim();
  }

  return {
    title,
    sellingPoints,
    description
  };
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

  if (!this.productId) {
    this.importMessage = '找不到商品 ID，請先回到商品頁選擇商品';
    return;
  }

  const payload: CopyImportData = {
    title: this.copyTitle.trim(),
    sellingPoints: this.sellingPoints.map(point => point.trim()),
    description: this.description.trim()
  };

  const activeBatchFile = this.batchFiles.find(
    file => this.getBatchFileKey(file) === this.activeBatchFileKey
  );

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
    // 批次匯入
    if (this.batchFiles.length > 0) {
      const batchForm = new FormData();

      this.batchFiles.forEach(file => {
        batchForm.append('files', file, file.name);
      });

      const batchResponse = await fetch(`${this.apiBaseUrl}/batch`, {
        method: 'POST',
        body: batchForm
      });

      const batchData = await this.readResponse<CopyImportData[]>(batchResponse);

      if (!Array.isArray(batchData)) {
        throw new Error('批次匯入 API 回應格式不正確');
      }

      // 將每一份文案真正儲存到資料庫
      for (const data of batchData) {
        await this.saveCopyToBackend(data);
      }

      this.cancelGeneration();
      this.importMessage = `成功匯入並儲存 ${batchData.length} 份文案`;

      await this.router.navigateByUrl('/copies');
      return;
    }

    // 單筆匯入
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
      headers: {
        'Content-Type': 'application/json'
      },
      body: JSON.stringify(payload)
    });

    const result = await this.readResponse<CopyReviewResponse>(response);

    const copyData: CopyImportData = {
      ...payload,
      ...result
    };

    // 真正建立資料庫中的文案
    await this.saveCopyToBackend(copyData);

    this.cancelGeneration();
    this.importMessage = '文案已成功儲存';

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
