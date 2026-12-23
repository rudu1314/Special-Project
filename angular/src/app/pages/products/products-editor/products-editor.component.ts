
import { Component } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { HttpClient } from '@angular/common/http';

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
  selector: 'app-products-editor',
  imports: [RouterLink],
  templateUrl: './products-editor.component.html',
  styleUrl: './products-editor.component.scss'
})
export class ProductsEditorComponent {

  private readonly apiUrl = 'http://localhost:8080/api/products';

  constructor(
    private http: HttpClient,
    private router: Router
  ) {}

  readonly maxSellingPoints = 5;
  readonly maxSellingPointLength = 50;

  sellingPoints: string[] = ['', ''];

  // 商品欄位
  productName = '';
  categoryId: number | null = null;
  channel = '';
  spec = '';
  ingredients = '';
  origin = '';

  // 儲存狀態
  saved = false;
  showToast = false;
  saving = false;
  errorMessage = '';

  // 後端回傳的商品資料
  savedProduct: ProductResponse | null = null;

  get filledSellingPointCount(): number {
    return this.sellingPoints.filter(
      point => point.trim().length > 0
    ).length;
  }

  addSellingPoint(): void {
    if (this.sellingPoints.length < this.maxSellingPoints) {
      this.sellingPoints = [...this.sellingPoints, ''];
    }
  }

  removeSellingPoint(index: number): void {
    if (this.sellingPoints.length > 1) {
      this.sellingPoints = this.sellingPoints.filter(
        (_, i) => i !== index
      );
    }
  }

  updateSellingPoint(index: number, value: string): void {
    this.sellingPoints = this.sellingPoints.map(
      (point, i) => i === index ? value : point
    );
  }

  saveProduct(): void {

    this.errorMessage = '';

    if (!this.productName.trim()) {
      this.errorMessage = '請輸入商品名稱';
      return;
    }

    if (this.categoryId === null) {
      this.errorMessage = '請選擇商品分類';
      return;
    }

    if (!this.channel) {
      this.errorMessage = '請選擇銷售通路';
      return;
    }

    const request = {
      name: this.productName.trim(),
      categoryId: this.categoryId,
      channel: this.channel,
      spec: this.spec.trim(),
      ingredients: this.ingredients.trim(),
      origin: this.origin.trim(),
      sellingPoints: this.sellingPoints
        .map(point => point.trim())
        .filter(point => point.length > 0)
    };

    this.saving = true;

    this.http.post<ProductResponse>(this.apiUrl, request)
      .subscribe({
        next: (result) => {
          this.savedProduct = result;
          this.saved = true;
          this.showToast = true;
          this.saving = false;

          setTimeout(() => {
            this.showToast = false;
          }, 3000);
        },
        error: (error) => {
          console.error('新增商品失敗：', error);

          this.errorMessage =
            error.error?.message || '商品儲存失敗，請確認登入狀態及後端服務。';

          this.saving = false;
        }
      });
  }

  goToCreateCopy(): void {
    if (!this.savedProduct) {
      return;
    }

    this.router.navigate(['/copies-import'], {
      queryParams: {
        productId: this.savedProduct.id
      }
    });
  }

  closeToast(): void {
    this.showToast = false;
  }
}
