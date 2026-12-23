import { Component, OnInit, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { HttpClient } from '@angular/common/http';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';

interface ProductDetails {
  id: number;
  name: string;
  category: string;
  channel: string;
  spec: string | null;
  ingredients: string | null;
  origin: string | null;
  sellingPoints: string[] | null;
}

@Component({
  selector: 'app-products-editor',
  imports: [RouterLink, FormsModule],
  templateUrl: './products-editor.component.html',
  styleUrl: './products-editor.component.scss'
})
export class ProductsEditorComponent implements OnInit {
  private readonly http = inject(HttpClient);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly apiBaseUrl = 'http://localhost:8080/api/products';
  productId: number | null = null;
  productName = '';
  category = '';
  channel = '';
  spec = '';
  origin = '';
  ingredients = '';
  isLoading = false;
  isSaving = false;
  errorMessage = '';
  readonly maxSellingPoints = 5;
  readonly maxSellingPointLength = 50;
  sellingPoints: string[] = ['', ''];

  get filledSellingPointCount(): number {
    return this.sellingPoints.filter(point => point.trim().length > 0).length;
  }

  addSellingPoint(): void {
    if (this.sellingPoints.length < this.maxSellingPoints) {
      this.sellingPoints = [...this.sellingPoints, ''];
    }
  }

  removeSellingPoint(index: number): void {
    if (this.sellingPoints.length > 1) {
      this.sellingPoints = this.sellingPoints.filter((_, i) => i !== index);
    }
  }

  updateSellingPoint(index: number, value: string): void {
    this.sellingPoints = this.sellingPoints.map((point, i) =>
      i === index ? value : point
    );
  }

  saved = false;
  showToast = false;

  ngOnInit(): void {
    const id = this.route.snapshot.paramMap.get('id');
    if (!id) return;

    this.productId = Number(id);
    this.isLoading = true;
    this.http.get<ProductDetails>(`${this.apiBaseUrl}/${this.productId}`).subscribe({
      next: product => {
        this.productName = product.name;
        this.category = product.category;
        this.channel = product.channel;
        this.spec = product.spec ?? '';
        this.origin = product.origin ?? '';
        this.ingredients = product.ingredients ?? '';
        this.sellingPoints = product.sellingPoints?.length ? [...product.sellingPoints] : [''];
        this.isLoading = false;
      },
      error: () => {
        this.errorMessage = '無法載入商品資料，請確認後端服務與商品 ID。';
        this.isLoading = false;
      }
    });
  }

  saveProduct(): void {
    if (!this.productName.trim() || !this.category || !this.channel) {
      this.errorMessage = '請填寫品名、品類與目標通路。';
      return;
    }

    this.isSaving = true;
    this.errorMessage = '';
    const payload = {
      name: this.productName,
      category: this.category,
      channel: this.channel,
      spec: this.spec,
      origin: this.origin,
      ingredients: this.ingredients,
      sellingPoints: this.sellingPoints.filter(point => point.trim())
    };
    const saveRequest = this.productId === null
      ? this.http.post<ProductDetails>(`${this.apiBaseUrl}/create`, payload)
      : this.http.post<ProductDetails>(`${this.apiBaseUrl}/edit`, { ...payload, id: this.productId });

    saveRequest.subscribe({
      next: product => {
        this.productId = product.id;
        this.isSaving = false;
        this.saved = true;
        this.showToast = true;
        setTimeout(() => this.showToast = false, 3000);
      },
      error: () => {
        this.isSaving = false;
        this.errorMessage = '商品儲存失敗，請確認登入狀態與後端服務。';
      }
    });
  }

  closeToast(): void {
    this.showToast = false;
  }
}
