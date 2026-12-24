import { Component, OnInit } from '@angular/core';
import { Router, RouterLink, ActivatedRoute } from '@angular/router';
import { HttpClient } from '@angular/common/http';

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
  }
interface CopyVersionApiResponse {
  copyId: number;
  productId: number;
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

interface CopyUpdateResponse {
  id: number;
  currentVersion: number;
  status: string;
}
interface CopyCreateResponse {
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

  copyTitle = '台南青仁黑豆茶｜豆香濃';
  sellingPoints = [
    '醫師推薦，排毒養顏',
    '嚴選 台灣契作黑豆',
    '無咖啡因，睡前也能安心喝'
  ];
  description = '選用台南契作青仁黑豆，低溫焙炒後慢火烘焙，豆香濃郁、口感溫潤。每天一杯幫助消化，還能營養補給，是全家人最好的日常飲品。長輩喝了血管更暢通，手腳不再冰冷。';

  version = 1;
copyId: number | null = null;
productId: number | null = null;
editCopyId: number | null = null;

  loading = false;
  saving = false;
  copyStatus = 'DRAFT';

  checking = false;
  submitting = false;

  highRiskCount = 0;
  mediumRiskCount = 0;
  lowRiskCount = 0;
  private savedCopy = {
    title: this.copyTitle,
    points: [...this.sellingPoints],
    description: this.description
  };

  isEditing = false;
  isSaving = false;
  showHistory = false;
  imageName = '';

  constructor(
    private readonly http: HttpClient,
    private readonly route: ActivatedRoute,
    private readonly router: Router
  ) {}

 ngOnInit(): void {

  // 編輯既有文案
  const editId = Number(this.route.snapshot.queryParamMap.get('edit'));

  if (editId && !Number.isNaN(editId)) {
    this.editCopyId = editId;
    this.loadCopyForEdit(editId);
    return;
  }

  // 新增文案：從網址取得商品 ID
  const productId = Number(
    this.route.snapshot.queryParamMap.get('productId')
  );

  if (productId && !Number.isNaN(productId)) {
    this.productId = productId;
    console.log('新增文案使用的商品 ID：', this.productId);
  } else {
    console.error('新增文案時沒有取得商品 ID');
  }
}

  // 讀取退回文案的最新版本
  loadCopyForEdit(id: number): void {
    this.loading = true;

    this.http.get<CopyVersionApiResponse>(
      `http://localhost:8080/copies/${id}/current-version`
    ).subscribe({
      next: (data) => {
        this.productId = data.productId;
        this.copyId = data.copyId;
        this.copyTitle = data.title ?? '';
        this.sellingPoints = data.bullets ?? [];
        this.description = data.description ?? '';
        this.version = data.versionNo ?? 1;

        this.savedCopy = {
          title: this.copyTitle,
          points: [...this.sellingPoints],
          description: this.description
        };

        // 進入頁面後直接開啟編輯模式
        this.isEditing = true;
        this.loading = false;

        console.log('成功載入待修改文案：', data);
      },
      error: (error) => {
        this.loading = false;
        console.error('讀取文案失敗：', error);
        alert('讀取文案失敗，請確認後端 API。');
      }
    });
  }

  issues: ReviewIssue[] = [
    {
      id: 1,
      level: 'high',
      phrase: '穩定血壓',
      rule: '準則第 5 條第 1 款',
      reason: '宣稱改善血壓，涉及改善疾病症狀，屬醫療效能',
      suggestion: '改為描述風味或食用情境，例如「清爽好入口，適合日常搭配」'
    },
    {
      id: 2,
      level: 'medium',
      phrase: '醫師推薦',
      rule: '準則第 4 條第 1 項第 2 款',
      reason: '以醫事人員推薦暗示功效，易生誤解',
      suggestion: '刪除推薦用語'
    },
    {
      id: 3,
      level: 'medium',
      phrase: '排毒',
      rule: '準則第 4 條第 1 項',
      reason: '可能暗示產品具有身體調理或療效',
      suggestion: '改以具體風味與原料特色描述'
    },
    {
      id: 4,
      level: 'high',
      phrase: '血管更暢通',
      rule: '準則第 5 條第 1 款',
      reason: '涉及生理機能及醫療效能宣稱',
      suggestion: '改為描述飲用感受，避免保證身體效果'
    }
  ];

  beginEdit(): void {
    this.savedCopy = {
      title: this.copyTitle,
      points: [...this.sellingPoints],
      description: this.description
    };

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

  // 儲存修改後的新版本
  saveNewVersion(): void {
    if (!this.copyTitle.trim()) {
      alert('請輸入文案標題');
      return;
    }

    if (this.sellingPoints.some(point => !point.trim())) {
      alert('請完整填寫所有賣點');
      return;
    }

    if (!this.description.trim()) {
      alert('請輸入文案描述');
      return;
    }

    // 修改既有退回文案：呼叫後端 PUT API
    if (this.editCopyId !== null) {
      if (this.productId === null) {
        alert('找不到商品資料，無法儲存');
        return;
      }

      this.saving = true;

      const request = {
        productId: this.productId,
        title: this.copyTitle.trim(),
        bullets: this.sellingPoints.map(point => point.trim()),
        description: this.description.trim()
      };

      this.http.put<CopyUpdateResponse>(
        `http://localhost:8080/copies/${this.editCopyId}`,
        request
      ).subscribe({
        next: (data) => {
          this.saving = false;

          this.version = data.currentVersion;

          this.savedCopy = {
            title: this.copyTitle,
            points: [...this.sellingPoints],
            description: this.description
          };

          this.isEditing = false;
          this.copyStatus = data.status;

          this.highRiskCount = 0;
          this.mediumRiskCount = 0;
          this.lowRiskCount = 0;

          alert('文案修改成功！已建立新版本，請重新檢核。');
        },
        error: (error) => {
          this.saving = false;
          console.error('修改文案失敗：', error);

          const message = typeof error.error === 'string'
            ? error.error
            : '修改文案失敗，請確認後端 API 及文案狀態。';

          alert(message);
        }
      });

      return;
    }

    // 保留原本沒有指定 ID 時的前端測試行為
    // 新增文案：呼叫後端 POST API
this.saving = true;

const request = {
  productId: this.productId,
  source: 'MANUAL',
  title: this.copyTitle.trim(),
  bullets: this.sellingPoints.map(point => point.trim()),
  description: this.description.trim()
};

this.http.post<CopyCreateResponse>(
  'http://localhost:8080/copies',
  request
).subscribe({
  next: (data) => {
    this.saving = false;

    this.copyId = data.id;
    this.version = data.currentVersion;
    this.copyStatus = data.status;
    this.savedCopy = {
      title: this.copyTitle,
      points: [...this.sellingPoints],
      description: this.description
    };

    this.isEditing = false;

    alert('文案新增成功！');

    void this.router.navigate(['/copies']);
  },
  error: (error) => {
    this.saving = false;
    console.error('新增文案失敗：', error);
    alert('新增文案失敗，請確認商品資料及後端 API。');
  }
});
  }
// 執行法規檢核
checkCompliance(): void {
  if (this.copyId === null) {
    alert('請先儲存文案，再進行法規檢核。');
    return;
  }

  this.checking = true;

  this.http.post<CopyCheckApiResponse>(
    `http://localhost:8080/copies/${this.copyId}/check`,
    {}
  ).subscribe({
    next: (data) => {
      this.checking = false;

      this.copyStatus = data.status;
      this.highRiskCount = data.highRiskCount;
      this.mediumRiskCount = data.mediumRiskCount;
      this.lowRiskCount = data.lowRiskCount;

      if (data.highRiskCount > 0) {
        alert(`檢核完成，但還有 ${data.highRiskCount} 個高風險項目，請修改後重新檢核。`);
      } else {
        alert('檢核通過！現在可以送出審核。');
      }
    },
    error: (error) => {
      this.checking = false;
      console.error('法規檢核失敗：', error);
      alert('法規檢核失敗，請確認後端 API。');
    }
  });
}

// 送出主管審核
submitForReview(): void {
  if (this.copyId === null) {
    alert('找不到文案 ID。');
    return;
  }

  if (this.copyStatus !== 'CHECKED') {
    alert('請先完成法規檢核，確認通過後再送審。');
    return;
  }

  this.submitting = true;

  this.http.post<any>(
    `http://localhost:8080/copies/${this.copyId}/submit`,
    {}
  ).subscribe({
    next: (data) => {
      this.submitting = false;
      this.copyStatus = data.status;

      alert('文案已成功送出審核！');

      void this.router.navigate(['/copies']);
    },
    error: (error) => {
      this.submitting = false;
      console.error('送出審核失敗：', error);

      const message = typeof error.error === 'string'
        ? error.error
        : '送出審核失敗，請確認文案檢核狀態。';

      alert(message);
    }
  });
}
  cancelEdit(): void {
    this.copyTitle = this.savedCopy.title;
    this.sellingPoints = [...this.savedCopy.points];
    this.description = this.savedCopy.description;
    this.isEditing = false;

    if (this.editCopyId !== null) {
      void this.router.navigate(['/copies']);
    }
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
