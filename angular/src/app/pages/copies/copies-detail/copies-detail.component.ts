import { Component, OnInit } from '@angular/core';
import { RouterLink } from '@angular/router';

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

interface ImportedCopy {
  title: string;
  sellingPoints?: string[];
  description: string;
}

@Component({
  selector: 'app-copies-detail',
  imports: [RouterLink],
  templateUrl: './copies-detail.component.html',
  styleUrl: './copies-detail.component.scss'
})
export class CopiesDetailComponent implements OnInit {
  rows: CopyListItem[] = [];
  selectedCopy: CopyListItem | null = null;

  private readonly rowsStorageKey = 'copies-detail-rows';
  private readonly pendingCopiesKey = 'pendingCopiesImport';

  ngOnInit(): void {
    const savedRows = sessionStorage.getItem(this.rowsStorageKey);
    if (savedRows !== null) {
      try {
        this.rows = JSON.parse(savedRows) as CopyListItem[];
      } catch {
        this.rows = this.createSampleRows();
      }
    } else {
      this.rows = this.createSampleRows();
    }

    const pendingCopies = sessionStorage.getItem(this.pendingCopiesKey);
    if (pendingCopies) {
      try {
        const importedCopies = JSON.parse(pendingCopies) as ImportedCopy[];
        this.rows = [
          ...this.rows,
          ...importedCopies.map(copy => this.createImportedRow(copy))
        ];
      } catch {
        // Ignore invalid pending data and keep the current table rows.
      }
      sessionStorage.removeItem(this.pendingCopiesKey);
    }

    this.saveRows();
  }

  clearTableForTest(): void {
    this.rows = [];
    this.selectedCopy = null;
    this.saveRows();
  }

  loadSampleData(): void {
    this.rows = this.createSampleRows();
    this.selectedCopy = null;
    this.saveRows();
  }

  openCopy(copy: CopyListItem): void {
    this.selectedCopy = copy;
  }

  closeCopyModal(): void {
    this.selectedCopy = null;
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
      sellingPoints: Array.isArray(copy.sellingPoints) ? copy.sellingPoints : [],
      description: copy.description ?? ''
    };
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
