import { Component, OnInit } from '@angular/core';
import { RouterLink } from '@angular/router';
import { HttpClient } from '@angular/common/http';

interface CopyListItem {
  id: number;
  productName: string;
  title: string;
  status: string;
  version: string;
  high: number;
  medium: number;
  hints: number;
  passed: boolean;
  updatedAt: string;
  sellingPoints: string[];
  description: string;
  highlight?: boolean;
}

// 後端 /copies/list 回傳的資料格式
interface CopyApiResponse {
  id: number;
  productName: string;
  title: string | null;
  status: string;
  currentVersion: number;
  sellingPoints?: string[] | null;
  description?: string | null;
  updatedAt?: string | null;
}
interface CopyVersionApiResponse {
  copyId: number;
  productId: number;
  versionNo: number;
  title: string;
  bullets: string[];
  description: string;
}
interface RejectionReasonApiResponse {
  comment: string;
  createdAt: string;
}
interface ImportedCopy {
  title: string;
  sellingPoints?: string[];
  description: string;
}

@Component({
  selector: 'app-copies-detail',
  imports: [RouterLink],
  templateUrl: './copies-detail.component.html',
  styleUrl: './copies-detail.component.scss',
})
export class CopiesDetailComponent implements OnInit {
  rows: CopyListItem[] = [];
  selectedCopy: CopyListItem | null = null;

  // 分頁設定
  currentPage = 1;
  readonly pageSize = 10;
  isLoading = false;
  loadError = '';
  rejectionReason = '';
  rejectionLoading = false;
  rejectionError = '';
  submittingCopyId: number | null = null;

  private readonly apiUrl = 'http://localhost:8080/copies/list';
  private readonly copiesApiUrl = 'http://localhost:8080/api/copies';
  private readonly rowsStorageKey = 'copies-detail-rows';
  private readonly pendingCopiesKey = 'pendingCopiesImport';

  constructor(private http: HttpClient) {}

  // 狀態篩選
  statusFilter = '全部';

  // 篩選後的文案
  get filteredRows(): CopyListItem[] {
    if (this.statusFilter === '全部') {
      return this.rows;
    }

    return this.rows.filter((row) => row.status === this.statusFilter);
  }

  // 目前頁面要顯示的文案
  get paginatedRows(): CopyListItem[] {
    const start = (this.currentPage - 1) * this.pageSize;
    return this.filteredRows.slice(start, start + this.pageSize);
  }

  // 總頁數
  get totalPages(): number {
    return Math.max(1, Math.ceil(this.filteredRows.length / this.pageSize));
  }

  // 目前顯示的第一筆
  get pageStart(): number {
    return this.filteredRows.length === 0
      ? 0
      : (this.currentPage - 1) * this.pageSize + 1;
  }

  // 目前顯示的最後一筆
  get pageEnd(): number {
    return Math.min(this.currentPage * this.pageSize, this.filteredRows.length);
  }

  // 切換狀態時回到第一頁
  onStatusFilterChange(event: Event): void {
    const select = event.target as HTMLSelectElement;
    this.statusFilter = select.value;
    this.currentPage = 1;
  }

  // 上一頁
  previousPage(): void {
    if (this.currentPage > 1) {
      this.currentPage--;
    }
  }

  // 下一頁
  nextPage(): void {
    if (this.currentPage < this.totalPages) {
      this.currentPage++;
    }
  }
  ngOnInit(): void {
    this.loadCopies();
  }

  // 從後端資料庫讀取文案清單
  loadCopies(): void {
    this.http.get<CopyApiResponse[]>(this.apiUrl).subscribe({
      next: (data) => {
        this.rows = data.map((copy) => this.mapApiCopy(copy));
        this.currentPage = 1;
        // 保留原本匯入功能的暫存資料
        const pendingCopies = sessionStorage.getItem(this.pendingCopiesKey);

        if (pendingCopies) {
          try {
            const importedCopies = JSON.parse(pendingCopies) as ImportedCopy[];

            this.rows = [
              ...this.rows,
              ...importedCopies.map((copy) => this.createImportedRow(copy)),
            ];
          } catch {
            console.error('匯入暫存資料格式錯誤');
          }

          sessionStorage.removeItem(this.pendingCopiesKey);
        }

        this.saveRows();

        console.log('成功取得文案資料：', this.rows);
      },
      error: (error) => {
        console.error('讀取文案清單失敗：', error);
        alert('讀取文案清單失敗，請確認後端是否啟動，以及登入權限是否正確。');
      },
    });
  }

  // 將後端資料轉換成前端表格需要的格式
  private mapApiCopy(copy: CopyApiResponse): CopyListItem {
    const statusMap: Record<string, string> = {
      APPROVED: '已核准',
      CHECKED: '已檢核',
      DRAFT: '草稿',
      SUBMITTED: '審核中',
      REJECTED: '已退回',
    };

    const displayStatus = statusMap[copy.status] ?? copy.status;

    return {
      id: copy.id,
      productName: copy.productName ?? '',
      title: copy.title ?? '',
      status: displayStatus,
      version: `v${copy.currentVersion}`,
      high: 0,
      medium: 0,
      hints: 0,
      passed: copy.status === 'APPROVED' || copy.status === 'CHECKED',
      updatedAt: copy.updatedAt ? this.formatDateTime(copy.updatedAt) : '—',
      sellingPoints: [],
      description: '',
    };
  }

  loadDatabaseData(): void {
    this.isLoading = true;
    this.loadError = '';

    this.http.get<CopyApiResponse[]>(this.copiesApiUrl).subscribe({
      next: (copies) => {
        this.rows = copies.map((copy) => ({
          id: copy.id,
          productName: copy.productName ?? '',
          title: copy.title ?? '',
          status: this.displayStatus(copy.status),
          version: `v${copy.currentVersion}`,
          high: 0,
          medium: 0,
          hints: 0,
          passed: copy.status === 'APPROVED' || copy.status === 'CHECKED',
          updatedAt: copy.updatedAt ? this.formatDateTime(copy.updatedAt) : '',
          sellingPoints: copy.sellingPoints ?? [],
          description: copy.description ?? '',
          isDatabaseRecord: true,
        }));
        this.currentPage = 1;
        this.selectedCopy = null;
        this.isLoading = false;
        sessionStorage.removeItem(this.rowsStorageKey);
      },
      error: () => {
        this.loadError = '無法載入資料庫文案，請確認後端服務正在執行。';
        this.isLoading = false;
      },
    });
  }

  private displayStatus(status: string): string {
    const statusMap: Record<string, string> = {
      APPROVED: '已核准',
      CHECKED: '已檢核',
      DRAFT: '草稿',
      SUBMITTED: '審核中',
      REJECTED: '已退回',
    };

    return statusMap[status] ?? status;
  }

  private formatDateTime(value: string): string {
    const date = new Date(value);
    if (Number.isNaN(date.getTime())) return value;

    return new Intl.DateTimeFormat('zh-TW', {
      year: 'numeric',
      month: '2-digit',
      day: '2-digit',
      hour: '2-digit',
      minute: '2-digit',
      hourCycle: 'h23',
    }).format(date);
  }

  clearTableForTest(): void {
    this.rows = [];
    this.selectedCopy = null;
    this.saveRows();
  }

  // 載入假資料，僅供前端測試
  loadSampleData(): void {
    this.rows = this.createSampleRows();
    this.selectedCopy = null;
    this.saveRows();
  }

  openCopy(copy: CopyListItem): void {
    // 先開啟視窗，顯示目前清單資料
    this.selectedCopy = copy;

    // 重設退回理由資料
    this.rejectionReason = '';
    this.rejectionLoading = false;
    this.rejectionError = '';

    // 如果文案已退回，取得主管留下的退回理由
    if (copy.status === '已退回') {
      this.rejectionLoading = true;

      this.http
        .get<RejectionReasonApiResponse>(
          `http://localhost:8080/api/copies/${copy.id}/rejection-reason`,
        )
        .subscribe({
          next: (data) => {
            if (this.selectedCopy?.id !== copy.id) return;

            this.rejectionReason = data.comment ?? '';
            this.rejectionLoading = false;
          },
          error: (error) => {
            if (this.selectedCopy?.id !== copy.id) return;

            console.error('取得退回理由失敗：', error);
            this.rejectionError =
              '無法取得退回理由，請確認登入帳號及文案權限。';
            this.rejectionLoading = false;
          },
        });
    }

    // 從後端取得文案的最新版本詳細資料
    this.http
      .get<CopyVersionApiResponse>(
        `http://localhost:8080/copies/${copy.id}/current-version`,
      )
      .subscribe({
        next: (data) => {
          this.selectedCopy = {
            ...copy,
            title: data.title ?? copy.title,
            version: `v${data.versionNo}`,
            sellingPoints: data.bullets ?? [],
            description: data.description ?? '',
          };

          console.log('成功取得文案詳細資料：', data);
        },
        error: (error) => {
          console.error('讀取文案詳細資料失敗：', error);
          alert('讀取文案詳細資料失敗，請查看後端 API。');
        },
      });
  }

  exportCopy(format: 'txt' | 'csv'): void {
    if (!this.selectedCopy) {
      return;
    }

    const copyId = this.selectedCopy.id;

    this.http
      .get(`http://localhost:8080/api/copies/${copyId}/export/${format}`, {
        responseType: 'blob',
      })
      .subscribe({
        next: (blob) => {
          const url = window.URL.createObjectURL(blob);
          const link = document.createElement('a');

          link.href = url;
          link.download = `copy-${copyId}.${format}`;

          document.body.appendChild(link);
          link.click();
          document.body.removeChild(link);

          window.URL.revokeObjectURL(url);
        },
        error: (error) => {
          console.error('文案匯出失敗：', error);
          alert('文案匯出失敗，請確認文案是否已核准。');
        },
      });
  }
  // 將已檢核的文案送交主管審核
  submitCopy(copy: CopyListItem): void {
    if (copy.status !== '已檢核') {
      return;
    }

    if (!confirm(`確定要送出「${copy.title}」進行主管審核嗎？`)) {
      return;
    }

    this.submittingCopyId = copy.id;

    this.http
      .post(`http://localhost:8080/copies/${copy.id}/submit`, {})
      .subscribe({
        next: () => {
          copy.status = '審核中';
          this.submittingCopyId = null;

          alert('文案已成功送出審核！');

          this.loadCopies();
          this.closeCopyModal();
        },
        error: (error) => {
          console.error('文案送審失敗：', error);

          this.submittingCopyId = null;

          alert(
            error.error?.message || '送審失敗，請確認文案檢核結果及後端服務。',
          );
        },
      });
  }
  closeCopyModal(): void {
    this.selectedCopy = null;
    this.rejectionReason = '';
    this.rejectionLoading = false;
    this.rejectionError = '';
  }

  private createImportedRow(copy: ImportedCopy): CopyListItem {
    return {
      id: Date.now() + Math.floor(Math.random() * 100000),
      productName: '',
      title: copy.title ?? '',
      status: '',
      version: '',
      high: 0,
      medium: 0,
      hints: 0,
      passed: false,
      updatedAt: '',
      sellingPoints: Array.isArray(copy.sellingPoints)
        ? copy.sellingPoints
        : [],
      description: copy.description ?? '',
    };
  }

  private saveRows(): void {
    sessionStorage.setItem(this.rowsStorageKey, JSON.stringify(this.rows));
  }

  private createSampleRows(): CopyListItem[] {
    return [
      {
        id: 1,
        productName: '台南青仁黑豆茶',
        title: '台南青仁黑豆茶｜豆香溫潤，每天一杯好自在',
        status: '已核准',
        version: 'v4',
        high: 0,
        medium: 0,
        hints: 0,
        passed: true,
        updatedAt: '2026/12/07 15:38',
        sellingPoints: ['台南契作黑豆', '低溫烘焙，豆香溫潤'],
        description:
          '選用台南契作青仁黑豆，低溫焙炒後慢火烘焙，豆香濃郁、口感溫潤。',
      },
      {
        id: 2,
        productName: '台南青仁黑豆茶',
        title: '台南青仁黑豆茶｜低溫烘焙濃郁豆香',
        status: '已檢核',
        version: 'v1',
        high: 0,
        medium: 0,
        hints: 0,
        passed: true,
        updatedAt: '2026/12/07 15:37',
        sellingPoints: ['嚴選台灣黑豆'],
        description: '低溫烘焙，呈現黑豆自然香氣。',
      },
      {
        id: 3,
        productName: '雙纖綠茶',
        title: '冷泡烏龍茶包',
        status: '已檢核',
        version: 'v3',
        high: 0,
        medium: 0,
        hints: 0,
        passed: true,
        updatedAt: '2026/12/02 14:43',
        sellingPoints: ['清爽回甘'],
        description: '適合冷泡的日常茶飲。',
      },
      {
        id: 4,
        productName: '雙纖綠茶',
        title: '冷泡烏龍茶包',
        status: '已檢核',
        version: 'v2',
        high: 3,
        medium: 0,
        hints: 0,
        passed: false,
        updatedAt: '2026/12/02 09:35',
        sellingPoints: ['清爽回甘'],
        description: '適合冷泡的日常茶飲。',
      },
      {
        id: 5,
        productName: '雙纖綠茶',
        title: '雙纖綠茶 600ml 清新回甘的台灣綠茶飲品',
        status: '已核准',
        version: 'v2',
        high: 0,
        medium: 2,
        hints: 1,
        passed: false,
        updatedAt: '2026/12/02 09:14',
        sellingPoints: ['清新回甘'],
        description: '台灣綠茶飲品，清爽順口。',
      },
      {
        id: 6,
        productName: '雙纖綠茶',
        title: '雙纖綠茶 醫師推薦 No.1',
        status: '已檢核',
        version: 'v2',
        high: 4,
        medium: 5,
        hints: 5,
        passed: false,
        updatedAt: '2026/12/01 17:04',
        sellingPoints: ['醫師推薦'],
        description: '綠茶風味飲品。',
        highlight: true,
      },
    ];
  }
}
