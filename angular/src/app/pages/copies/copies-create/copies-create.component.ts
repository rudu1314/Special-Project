import { Component, OnInit } from '@angular/core';
import { Router, RouterLink, ActivatedRoute } from '@angular/router';
import { HttpClient } from '@angular/common/http';

interface CopyVersionApiResponse {
  copyId: number;
  productId: number;
  versionNo: number;
  title: string;
  bullets: string[];
  description: string;
}

interface CopySaveResponse {
  id: number;
  currentVersion: number;
  status: string;
}

interface CopyCheckApiResponse {
  copyId: number;
  versionNo: number;
  status: string;
  highRiskCount: number;
  mediumRiskCount: number;
  lowRiskCount: number;
  findings: Array<{
    matchedText: string;
    riskLevel: string;
    reason: string;
    suggestion: string;
  }>;
}

@Component({
  selector: 'app-copies-create',
  standalone: true,
  imports: [RouterLink],
  templateUrl: './copies-create.component.html',
  styleUrl: './copies-create.component.scss',
})
export class CopiesCreateComponent implements OnInit {
  private readonly apiUrl = 'http://localhost:8080/copies';

  copyTitle = '台南青仁黑豆茶｜豆香濃';
  sellingPoints = [
    '醫師推薦，排毒養顏',
    '嚴選 台灣契作黑豆',
    '無咖啡因，睡前也能安心喝',
  ];
  description =
    '選用台南契作青仁黑豆，低溫焙炒後慢火烘焙，豆香濃郁、口感溫潤。每天一杯幫助消化，還能營養補給，是全家人最好的日常飲品。長輩喝了血管更暢通，手腳不再冰冷。';

  version = 1;
  copyId: number | null = null;
  productId: number | null = null;
  editCopyId: number | null = null;
  selectedChannel = '';
  copyStatus = 'DRAFT';

  isGenerating = false;
  isEditing = false;
  isSaving = false;
  checking = false;
  submitting = false;

  highRiskCount = 0;
  mediumRiskCount = 0;
  lowRiskCount = 0;

  private savedCopy = {
    title: this.copyTitle,
    points: [...this.sellingPoints],
    description: this.description,
  };

  constructor(
    private readonly http: HttpClient,
    private readonly route: ActivatedRoute,
    private readonly router: Router,
  ) {}

  get selectedProductId(): number | null {
    return this.productId;
  }

  ngOnInit(): void {
    const params = this.route.snapshot.queryParamMap;
    this.selectedChannel = params.get('channel') ?? '';

    // 編輯既有文案
    const editId = Number(params.get('edit'));
    if (editId > 0) {
      this.editCopyId = editId;
      this.loadCopyForEdit(editId);
      return;
    }

    // 新增文案：直接進入編輯模式
    const productId = Number(params.get('productId'));
    if (productId > 0) {
      this.productId = productId;
      this.isEditing = true;
    } else {
      console.error('新增文案時沒有取得商品 ID');
    }
  }

  loadCopyForEdit(id: number): void {
    this.http
      .get<CopyVersionApiResponse>(`${this.apiUrl}/${id}/current-version`)
      .subscribe({
        next: (data) => {
          this.productId = data.productId;
          this.copyId = data.copyId;
          this.copyTitle = data.title ?? '';
          this.sellingPoints = data.bullets ?? [];
          this.description = data.description ?? '';
          this.version = data.versionNo ?? 1;
          this.rememberSaved();
          this.isEditing = true;
        },
        error: (error) => {
          console.error('讀取文案失敗：', error);
          alert('讀取文案失敗，請確認後端 API。');
        },
      });
  }

  beginEdit(): void {
    this.rememberSaved();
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

  // 尚未建立就 POST，已建立就 PUT（產生新版本）
  saveNewVersion(): void {
    if (this.isSaving) return;

    if (this.productId === null) {
      alert('找不到商品資料，無法儲存');
      return;
    }
    if (!this.copyTitle.trim()) {
      alert('請輸入文案標題');
      return;
    }
    if (this.sellingPoints.some((point) => !point.trim())) {
      alert('請完整填寫所有賣點');
      return;
    }
    if (!this.description.trim()) {
      alert('請輸入文案描述');
      return;
    }

    const content = {
      productId: this.productId,
      title: this.copyTitle.trim(),
      bullets: this.sellingPoints.map((point) => point.trim()),
      description: this.description.trim(),
    };

    const isNew = this.copyId === null;
    const request$ = isNew
      ? this.http.post<CopySaveResponse>(this.apiUrl, {
          ...content,
          source: 'MANUAL',
        })
      : this.http.put<CopySaveResponse>(
          `${this.apiUrl}/${this.copyId}`,
          content,
        );

    this.isSaving = true;
    request$.subscribe({
      next: (data) => {
        this.isSaving = false;
        this.copyId = data.id;
        this.version = data.currentVersion;
        this.copyStatus = data.status;
        this.highRiskCount = 0;
        this.mediumRiskCount = 0;
        this.lowRiskCount = 0;
        this.rememberSaved();
        this.isEditing = false;
        alert('文案儲存成功！請進行法規檢核。');
      },
      error: (error) => {
        this.isSaving = false;
        console.error('儲存文案失敗：', error);
        alert(
          typeof error.error === 'string'
            ? error.error
            : '儲存文案失敗，請確認後端 API 及文案狀態。',
        );
      },
    });
  }

  checkCompliance(): void {
    if (this.copyId === null) {
      alert('請先儲存文案，再進行法規檢核。');
      return;
    }

    this.checking = true;
    this.http
      .post<CopyCheckApiResponse>(`${this.apiUrl}/${this.copyId}/check`, {})
      .subscribe({
        next: (data) => {
          this.checking = false;
          this.copyStatus = data.status;
          this.highRiskCount = data.highRiskCount;
          this.mediumRiskCount = data.mediumRiskCount;
          this.lowRiskCount = data.lowRiskCount;

          alert(
            data.highRiskCount > 0
              ? `檢核完成，但還有 ${data.highRiskCount} 個高風險項目，請修改後重新檢核。`
              : '檢核通過！現在可以送出審核。',
          );
        },
        error: (error) => {
          this.checking = false;
          console.error('法規檢核失敗：', error);
          alert('法規檢核失敗，請確認後端 API。');
        },
      });
  }

  submitForReview(): void {
    if (this.copyId === null || this.copyStatus !== 'CHECKED') {
      alert('請先完成法規檢核，確認通過後再送審。');
      return;
    }

    this.submitting = true;
    this.http
      .post<{ status: string }>(`${this.apiUrl}/${this.copyId}/submit`, {})
      .subscribe({
        next: (data) => {
          this.submitting = false;
          this.copyStatus = data.status;
          alert('文案已成功送出審核！');
          void this.router.navigate(['/copies']);
        },
        error: (error) => {
          this.submitting = false;
          console.error('送出審核失敗：', error);
          alert(
            typeof error.error === 'string'
              ? error.error
              : '送出審核失敗，請確認文案檢核狀態。',
          );
        },
      });
  }

  cancelEdit(): void {
    this.copyTitle = this.savedCopy.title;
    this.sellingPoints = [...this.savedCopy.points];
    this.description = this.savedCopy.description;
    this.isEditing = false;

    // 編輯退回文案，或尚未建立的新文案：回列表
    if (this.editCopyId !== null || this.copyId === null) {
      void this.router.navigate(['/copies']);
    }
  }

  private rememberSaved(): void {
    this.savedCopy = {
      title: this.copyTitle,
      points: [...this.sellingPoints],
      description: this.description,
    };
  }
}
