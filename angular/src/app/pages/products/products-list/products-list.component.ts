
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
import { PRODUCTS } from '../../../shared/products';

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
        this.errorMessage = '讀取商品資料失敗，請確認後端服務及登入狀態。';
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

  createCopy(productId: number): void {
    this.router.navigate(['/copies-import'], {
      queryParams: { productId }
    });
  }
}
