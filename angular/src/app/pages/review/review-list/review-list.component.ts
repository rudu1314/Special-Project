
import { Component, OnInit } from '@angular/core';
import { RouterLink } from '@angular/router';
import { HttpClient } from '@angular/common/http';

interface CopyApiResponse {
  id: number;
  productName: string;
  title: string;
  status: string;
  currentVersion: number;
}

@Component({
  selector: 'app-review-list',
  imports: [RouterLink],
  templateUrl: './review-list.component.html',
  styleUrl: './review-list.component.scss'
})
export class ReviewListComponent implements OnInit {

  rows: CopyApiResponse[] = [];

  private readonly apiUrl = 'http://localhost:8080/copies/list';

  constructor(private http: HttpClient) {}

  ngOnInit(): void {
    this.loadPendingReviews();
  }

  loadPendingReviews(): void {
    this.http.get<CopyApiResponse[]>(this.apiUrl).subscribe({
      next: (data) => {
        this.rows = data.filter(copy => copy.status === 'SUBMITTED');
        console.log('待審核文案：', this.rows);
      },
      error: (error) => {
        console.error('讀取待審核清單失敗：', error);
        alert('讀取待審核清單失敗，請確認後端是否啟動及登入權限。');
      }
    });
  }
}
