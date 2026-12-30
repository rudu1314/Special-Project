
import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { HttpClient } from '@angular/common/http';
import { MatChipsModule } from '@angular/material/chips';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatPaginatorModule } from '@angular/material/paginator';
import { MatNativeDateModule } from '@angular/material/core';
import { MatDatepickerModule } from '@angular/material/datepicker';
import { MatIconModule } from '@angular/material/icon';
import { MatTableModule, MatTableDataSource } from '@angular/material/table';

interface ProductResponse {
  id: number;
  name: string;
  categoryId: number;
  categoryName: string;
  spec: string;
  ingredients: string;
  origin: string;
  sellingPoints: string[];
  channel: string;
  createdByName: string;
  updatedAt: string | null;
}

@Component({
  selector: 'app-products-list',
  imports: [
    CommonModule,
    FormsModule,
    RouterLink,
    MatTableModule,
    MatChipsModule,
    MatButtonModule,
    MatFormFieldModule,
    MatInputModule,
    MatPaginatorModule,
    MatDatepickerModule,
    MatNativeDateModule,
    MatIconModule
  ],
  templateUrl: './products-list.component.html',
  styleUrl: './products-list.component.scss'
})
export class ProductsListComponent implements OnInit {

  private readonly apiUrl = 'http://localhost:8080/api/products';

  products: ProductResponse[] = [];
  loading = false;
  errorMessage = '';

  constructor(
    private readonly http: HttpClient,
    private readonly router: Router
  ) {}

  ngOnInit(): void {
    this.loadProducts();
  }

  loadProducts(): void {
    this.loading = true;
    this.errorMessage = '';

    this.http.get<ProductResponse[]>(this.apiUrl).subscribe({
      next: (result) => {
        this.products = result;
        this.loading = false;
      },
      error: (error) => {
        console.error('讀取商品列表失敗：', error);
        // 連線/登入錯誤與「資料庫真的沒有商品」分開顯示，不用空清單誤導
        if (error?.status === 0) {
          this.errorMessage = '連不上後端服務（http://localhost:8080），請確認後端已啟動。';
        } else if (error?.status === 401 || error?.status === 403) {
          this.errorMessage = '登入已失效或權限不足，請重新登入後再試。';
        } else {
          this.errorMessage = `讀取商品資料失敗（HTTP ${error?.status ?? '未知'}），請稍後再試。`;
        }
        this.loading = false;
      }
    });
  }

  getChannelName(channel: string): string {
    switch (channel) {
      case 'ECOMMERCE':
        return '電商';
      case 'RETAIL':
        return '實體通路';
      default:
        return channel;
    }
  }
getFormattedDate(date: string | null): string {
  if (!date) {
    return '尚無更新紀錄';
  }

  const parsedDate = new Date(date);

  if (Number.isNaN(parsedDate.getTime())) {
    return '時間格式錯誤';
  }

  return parsedDate.toLocaleString('zh-TW', {
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
    hour12: false
  });
}
  createCopy(productId: number): void {
    this.router.navigate(['/copies-import'], {
      queryParams: { productId }
    });
  }
  editProduct(productId: number): void {
  this.router.navigate(['/products-editor'], {
    queryParams: { id: productId }
  });
}
}
