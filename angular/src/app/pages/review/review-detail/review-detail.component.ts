
import { Component, OnInit } from '@angular/core';
import { Router, ActivatedRoute } from '@angular/router';
import { HttpClient } from '@angular/common/http';
import { AuthService } from '../../../services/auth.service';

interface CopyVersionApiResponse {
  copyId: number;
  productId: number;
  versionNo: number;
  title: string;
  bullets: string[];
  description: string;
}

@Component({
  selector: 'app-review-detail',
  imports: [],
  templateUrl: './review-detail.component.html',
  styleUrl: './review-detail.component.scss'
})
export class ReviewDetailComponent implements OnInit {

  approvalDialogOpen = false;
  returnDialogOpen = false;

  submitting = false;
  returnReason = '';

  copyId!: number;
  title = '';
  versionNo = 0;
  sellingPoints: string[] = [];
  description = '';
  loading = true;

  constructor(
    private readonly router: Router,
    private readonly route: ActivatedRoute,
    private readonly http: HttpClient,
    private readonly authService: AuthService
  ) {}

  ngOnInit(): void {
    this.copyId = Number(this.route.snapshot.paramMap.get('id'));

    if (!this.copyId || Number.isNaN(this.copyId)) {
      alert('文案 ID 不正確');
      void this.router.navigate(['/review']);
      return;
    }

    this.loadCopyDetail();
  }

  loadCopyDetail(): void {
    this.loading = true;

    this.http.get<CopyVersionApiResponse>(
      `http://localhost:8080/copies/${this.copyId}/current-version`
    ).subscribe({
      next: (data) => {
        this.title = data.title ?? '';
        this.versionNo = data.versionNo ?? 0;
        this.sellingPoints = data.bullets ?? [];
        this.description = data.description ?? '';
        this.loading = false;
      },
      error: (error) => {
        this.loading = false;
        console.error('讀取審核文案失敗：', error);
        alert('讀取文案資料失敗，請確認後端 API。');
      }
    });
  }

  openApprovalDialog(): void {
    this.approvalDialogOpen = true;
  }

  closeApprovalDialog(): void {
    if (this.submitting) return;
    this.approvalDialogOpen = false;
  }

  confirmApproval(): void {
    const user = this.authService.getUser();

    if (!user) {
      alert('請先登入審核人員帳號');
      void this.router.navigate(['/login']);
      return;
    }

    this.submitting = true;

    const request = {
      reviewerEmail: user.email,
      decision: 'APPROVED',
      comment: ''
    };

    this.http.post(
      `http://localhost:8080/api/copies/${this.copyId}/review`,
      request
    ).subscribe({
      next: () => {
        this.submitting = false;
        this.approvalDialogOpen = false;
        alert('文案已成功核准！');
        void this.router.navigate(['/review']);
      },
      error: (error) => {
        this.submitting = false;
        console.error('核准文案失敗：', error);

        const message = typeof error.error === 'string'
          ? error.error
          : '核准失敗，請確認文案狀態及審核權限。';

        alert(message);
      }
    });
  }

  // 開啟退回對話框
  openReturnDialog(): void {
    this.returnReason = '';
    this.returnDialogOpen = true;
  }

  // 關閉退回對話框
  closeReturnDialog(): void {
    if (this.submitting) return;
    this.returnDialogOpen = false;
    this.returnReason = '';
  }

  // 確認退回
  confirmReturn(): void {
    const user = this.authService.getUser();

    if (!user) {
      alert('請先登入審核人員帳號');
      void this.router.navigate(['/login']);
      return;
    }

    const reason = this.returnReason.trim();

    if (!reason) {
      alert('請填寫退回原因');
      return;
    }

    this.submitting = true;

    const request = {
      reviewerEmail: user.email,
      decision: 'REJECTED',
      comment: reason
    };

    this.http.post(
      `http://localhost:8080/api/copies/${this.copyId}/review`,
      request
    ).subscribe({
      next: () => {
        this.submitting = false;
        this.returnDialogOpen = false;
        alert('文案已成功退回！');
        void this.router.navigate(['/review']);
      },
      error: (error) => {
        this.submitting = false;
        console.error('退回文案失敗：', error);

        const message = typeof error.error === 'string'
          ? error.error
          : '退回失敗，請確認文案狀態及審核權限。';

        alert(message);
      }
    });
  }

  returnToList(): void {
    void this.router.navigate(['/review']);
  }
}
