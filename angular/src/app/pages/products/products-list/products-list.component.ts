import { Component, OnInit, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { MatChipsModule } from '@angular/material/chips';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatPaginatorModule, MatPaginator, PageEvent } from '@angular/material/paginator';
import { MatNativeDateModule } from '@angular/material/core';
import { MatDatepickerModule } from '@angular/material/datepicker';
import { MatIconModule } from '@angular/material/icon';
import { MatTableModule, MatTableDataSource } from '@angular/material/table';


interface ProductRow {
  id: number;
  name: string;
  category: string;
  channel: string;
  createdBy: string;
  updatedAt: string;
  isDatabaseRecord?: boolean;
}

interface ProductApiResponse {
  id: number;
  name: string;
  category: string;
  channel: string;
  createdBy: string;
}

@Component({
  selector: 'app-products-list',
  imports: [CommonModule,
    FormsModule,
    RouterLink, MatTableModule,
    MatChipsModule,
    MatButtonModule,
    MatFormFieldModule,
    MatInputModule,
    MatPaginatorModule,
    MatDatepickerModule,
    MatNativeDateModule,
    MatIconModule],
  templateUrl: './products-list.component.html',
  styleUrl: './products-list.component.scss'
})
export class ProductsListComponent implements OnInit {
  private readonly http = inject(HttpClient);
  private readonly productsApiUrl = 'http://localhost:8080/api/products';
  rows: ProductRow[] = [];
  showingDatabaseData = false;
  isLoading = false;
  loadError = '';

  ngOnInit(): void {
    this.loadSampleData();
  }

  loadSampleData(): void {
    this.rows = [{
      id: 1,
      name: '雙韻綠茶',
      category: '食品',
      channel: '電商',
      createdBy: '採購小王',
      updatedAt: '2026/12/01 17:00'
    }];
    this.showingDatabaseData = false;
    this.loadError = '';
  }

  loadDatabaseData(): void {
    this.isLoading = true;
    this.loadError = '';
    this.http.get<ProductApiResponse[]>(this.productsApiUrl).subscribe({
      next: products => {
        this.rows = products.map(product => ({
          ...product,
          updatedAt: '—',
          isDatabaseRecord: true
        }));
        this.showingDatabaseData = true;
        this.isLoading = false;
      },
      error: () => {
        this.loadError = '無法載入資料庫商品，請確認後端服務正在執行。';
        this.isLoading = false;
      }
    });
  }
}


