import { Component, OnInit, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Router, RouterLink } from '@angular/router';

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
  isDatabaseRecord?: boolean;
}

interface ImportedCopy {
  title: string;
  sellingPoints?: string[];
  description: string;
}

interface CopyApiResponse {
  id: number;
  productName: string;
  title: string | null;
  status: string;
  currentVersion: number;
  sellingPoints: string[];
  description: string | null;
  updatedAt: string | null;
}

@Component({
  selector: 'app-copies-detail',
  imports: [RouterLink],
  templateUrl: './copies-detail.component.html',
  styleUrl: './copies-detail.component.scss'
})
export class CopiesDetailComponent implements OnInit {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  private readonly copiesApiUrl = 'http://localhost:8080/api/copies';
  rows: CopyListItem[] = [];
  selectedCopy: CopyListItem | null = null;
  isLoading = false;
  loadError = '';

  private readonly rowsStorageKey = 'copies-detail-rows';
  private readonly pendingCopiesKey = 'pendingCopiesImport';

  ngOnInit(): void {
    this.loadDatabaseData();
  }

  loadDatabaseData(): void {
    this.isLoading = true;
    this.loadError = '';
    this.http.get<CopyApiResponse[]>(this.copiesApiUrl).subscribe({
      next: copies => {
        this.rows = copies.map(copy => ({
          id: copy.id,
          productName: copy.productName,
          title: copy.title ?? '',
          status: this.displayStatus(copy.status),
          version: `v${copy.currentVersion}`,
          high: 0,
          medium: 0,
          hints: 0,
          passed: false,
          updatedAt: copy.updatedAt ? this.formatDateTime(copy.updatedAt) : '',
          sellingPoints: copy.sellingPoints ?? [],
          description: copy.description ?? '',
          isDatabaseRecord: true
        }));
        this.selectedCopy = null;
        this.isLoading = false;
        sessionStorage.removeItem(this.rowsStorageKey);
      },
      error: () => {
        this.loadError = '無法載入資料庫文案，請確認後端服務正在執行。';
        this.isLoading = false;
      }
    });
  }

  loadSampleData(): void {
    this.rows = this.createSampleRows();
    this.selectedCopy = null;
    this.saveRows();
  }

  openCopy(copy: CopyListItem): void {
    if (copy.isDatabaseRecord) {
      void this.router.navigate(['/copies', copy.id, 'create']);
      return;
    }
    void this.router.navigate(['/copies-create']);
  }

  closeCopyModal(): void {
    this.selectedCopy = null;
  }

  private displayStatus(status: string): string {
    switch (status) {
      case 'APPROVED': return '已核准';
      case 'CHECKED': return '已檢核';
      case 'SUBMITTED': return '已送審';
      case 'REJECTED': return '已退回';
      case 'DRAFT': return '草稿';
      default: return status;
    }
  }

  private formatDateTime(value: string): string {
    const date = new Date(value);
    if (Number.isNaN(date.getTime())) return value;
    return new Intl.DateTimeFormat('zh-TW', {
      year: 'numeric', month: '2-digit', day: '2-digit',
      hour: '2-digit', minute: '2-digit', hourCycle: 'h23'
    }).format(date);
  }

  private saveRows(): void {
    sessionStorage.setItem(this.rowsStorageKey, JSON.stringify(this.rows));
  }

  private createSampleRows(): CopyListItem[] {
    return [
      {
        id: 1, productName: '台南青仁黑豆茶', title: '台南青仁黑豆茶｜豆香溫潤，每天一杯好自在',
        status: '已核准', version: 'v4', high: 0, medium: 0, hints: 0, passed: true,
        updatedAt: '2026/12/07 15:38', sellingPoints: ['台南契作黑豆', '低溫烘焙，豆香溫潤'],
        description: '選用台南契作青仁黑豆，低溫焙炒後慢火烘焙，豆香濃郁、口感溫潤。'
      },
      {
        id: 2, productName: '台南青仁黑豆茶', title: '台南青仁黑豆茶｜低溫烘焙濃郁豆香',
        status: '已檢核', version: 'v1', high: 0, medium: 0, hints: 0, passed: true,
        updatedAt: '2026/12/07 15:37', sellingPoints: ['嚴選台灣黑豆'],
        description: '低溫烘焙，呈現黑豆自然香氣。'
      },
      {
        id: 3, productName: '雙纖綠茶', title: '冷泡烏龍茶包',
        status: '已檢核', version: 'v3', high: 0, medium: 0, hints: 0, passed: true,
        updatedAt: '2026/12/02 14:43', sellingPoints: ['清爽回甘'], description: '適合冷泡的日常茶飲。'
      },
      {
        id: 4, productName: '雙纖綠茶', title: '冷泡烏龍茶包',
        status: '已檢核', version: 'v2', high: 3, medium: 0, hints: 0, passed: false,
        updatedAt: '2026/12/02 09:35', sellingPoints: ['清爽回甘'], description: '適合冷泡的日常茶飲。'
      },
      {
        id: 5, productName: '雙纖綠茶', title: '雙纖綠茶 600ml 清新回甘的台灣綠茶飲品',
        status: '已核准', version: 'v2', high: 0, medium: 2, hints: 1, passed: false,
        updatedAt: '2026/12/02 09:14', sellingPoints: ['清新回甘'], description: '台灣綠茶飲品，清爽順口。'
      },
      {
        id: 6, productName: '雙纖綠茶', title: '雙纖綠茶 醫師推薦 No.1',
        status: '已檢核', version: 'v2', high: 4, medium: 5, hints: 5, passed: false,
        updatedAt: '2026/12/01 17:04', sellingPoints: ['醫師推薦'], description: '綠茶風味飲品。', highlight: true
      }
    ];
  }
}
