
import { Component, OnInit } from '@angular/core';
import { RouterLink, ActivatedRoute } from '@angular/router';
import { HttpClient } from '@angular/common/http';
import { DatePipe } from '@angular/common';

interface CopyVersionApiResponse {
  copyId: number;
  productId: number;
  versionNo: number;
  title: string;
  bullets: string[];
  description: string;
  createdAt: string;
}
interface CopyHistoryOption {
  id: number;
  productName: string;
  title: string;
}

interface CopyVersion {
  id: number;
  createdAt: string;
  title: string;
  points: string[];
  description: string;

  // FR-10：該版本的法規檢核結果
  checkStatus?: string;
  highRiskCount?: number;
  mediumRiskCount?: number;
  lowRiskCount?: number;
}

// 後端審核紀錄 DTO
interface ReviewLogApiResponse {
  id: number;
  action: string;
  comment: string;
  createdAt: string;
  reviewerName: string;
  reviewerEmail: string;
}

@Component({
  selector: 'app-copies-history',
  imports: [RouterLink, DatePipe],
  templateUrl: './copies-history.component.html',
  styleUrl: './copies-history.component.scss'
})
export class CopiesHistoryComponent implements OnInit {

  copyId: number | null = null;
  currentVersion = 0;
  selectedVersions: number[] = [];
  copyOptions: CopyHistoryOption[] = [];
  versions: CopyVersion[] = [];

  loading = false;
  errorMessage = '';

  // 審核紀錄
  reviewLogs: ReviewLogApiResponse[] = [];
  reviewLoading = false;
  reviewErrorMessage = '';

  constructor(
    private readonly http: HttpClient,
    private readonly route: ActivatedRoute
  ) {}

  ngOnInit(): void {
  const queryId = Number(
    this.route.snapshot.queryParamMap.get('copyId')
  );

  this.http.get<CopyHistoryOption[]>(
    'http://localhost:8080/copies/list'
  ).subscribe({
    next: (data) => {
      this.copyOptions = data;

      if (queryId && !Number.isNaN(queryId)) {
        this.selectCopy(queryId);
      } else if (this.copyOptions.length > 0) {
        this.selectCopy(this.copyOptions[0].id);
      } else {
        this.errorMessage = '目前沒有可查看的商品文案。';
      }
    },
    error: (error) => {
      this.errorMessage = '取得商品文案清單失敗。';
      console.error(error);
    }
  });
}
selectCopy(id: number): void {
  this.copyId = id;

  this.versions = [];
  this.reviewLogs = [];
  this.selectedVersions = [];

  this.errorMessage = '';
  this.reviewErrorMessage = '';

  this.loadVersions(id);
  this.loadReviewLogs(id);
}
  // 從後端取得所有版本
  loadVersions(id: number): void {
    this.loading = true;
    this.errorMessage = '';

    this.http.get<CopyVersionApiResponse[]>(
      `http://localhost:8080/copies/${id}/versions`
    ).subscribe({
      next: (data) => {
        this.versions = data.map(version => ({
  id: version.versionNo,
  createdAt: version.createdAt,
  title: version.title ?? '',
  points: version.bullets ?? [],
  description: version.description ?? ''
}));

// 逐一取得每個版本的法規檢核結果
this.versions.forEach(version => {
  this.http.get<any>(
    `http://localhost:8080/copies/${id}/versions/${version.id}/check`
  ).subscribe({
    next: (result) => {
      version.checkStatus = result.status;
      version.highRiskCount = result.highRiskCount;
      version.mediumRiskCount = result.mediumRiskCount;
      version.lowRiskCount = result.lowRiskCount;
    },
    error: (error) => {
      console.error(
        `取得第 ${version.id} 版檢核結果失敗：`,
        error
      );
    }
  });
});
        this.currentVersion = Math.max(
          0,
          ...this.versions.map(version => version.id)
        );

        // 預設選取最新兩個版本
        const latestVersions = [...this.versions]
          .sort((a, b) => b.id - a.id)
          .slice(0, 2);

        this.selectedVersions = latestVersions
          .map(version => version.id)
          .sort((a, b) => a - b);

        this.loading = false;

        console.log('成功取得版本紀錄：', data);
      },
      error: (error) => {
        this.loading = false;
        this.errorMessage = '取得版本紀錄失敗，請確認後端 API。';

        console.error('取得版本紀錄失敗：', error);
      }
    });
  }

  // 從後端取得審核紀錄
  loadReviewLogs(id: number): void {
    this.reviewLoading = true;
    this.reviewErrorMessage = '';

    this.http.get<ReviewLogApiResponse[]>(
      `http://localhost:8080/api/copies/${id}/reviews`
    ).subscribe({
      next: (data) => {
        this.reviewLogs = data;
        this.reviewLoading = false;

        console.log('成功取得審核紀錄：', data);
      },
      error: (error) => {
        this.reviewLoading = false;
        this.reviewErrorMessage = '取得審核紀錄失敗，請確認登入權限。';

        console.error('取得審核紀錄失敗：', error);
      }
    });
  }

  isSelected(id: number): boolean {
    return this.selectedVersions.includes(id);
  }

  toggleVersion(id: number): void {
    if (this.isSelected(id)) {
      this.selectedVersions = this.selectedVersions.filter(
        versionId => versionId !== id
      );
      return;
    }

    if (this.selectedVersions.length === 2) return;

    this.selectedVersions = [
      ...this.selectedVersions,
      id
    ].sort((a, b) => a - b);
  }

  get selectedVersionDetails(): CopyVersion[] {
    return this.selectedVersions
      .map(id => this.versions.find(version => version.id === id)!)
      .filter(Boolean);
  }
}
