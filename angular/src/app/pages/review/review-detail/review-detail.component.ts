import { Component } from '@angular/core';
import { Router } from '@angular/router';

@Component({
  selector: 'app-review-detail',
  imports: [],
  templateUrl: './review-detail.component.html',
  styleUrl: './review-detail.component.scss'
})
export class ReviewDetailComponent {
  approvalDialogOpen = false;

  constructor(private readonly router: Router) {}

  openApprovalDialog(): void {
    this.approvalDialogOpen = true;
  }

  closeApprovalDialog(): void {
    this.approvalDialogOpen = false;
  }

  confirmApproval(): void {
    this.approvalDialogOpen = false;
    void this.router.navigate(['/review']);
  }

  returnToList(): void {
    void this.router.navigate(['/review']);
  }
}
