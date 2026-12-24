


import { Component, OnInit  } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { HttpClient } from '@angular/common/http';
import { FormsModule } from '@angular/forms';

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

interface CategoryOption {
  id: number;
  code: string;
  name: string;
}

interface TemplateOption {
  categoryId: number;
  channel: string;
  enabled: boolean;
}

interface SavedProduct {
  id: number;
  channel: string;
  }

@Component({
  selector: 'app-products-editor',
  standalone: true,
  imports: [FormsModule, RouterLink],
  templateUrl: './products-editor.component.html',
  styleUrl: './products-editor.component.scss',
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

  async loadCategories(): Promise<void> {
    this.loadingCategories = true;
    this.error = '';
    try {
      const response = await fetch('/api/v1/categories');
      if (!response.ok)
        throw new Error('讀取商品類別失敗（HTTP ' + response.status + '）。');
      this.categories = (await response.json()) as CategoryOption[];
      if (!this.categories.length) this.error = '目前沒有可用的商品類別。';
    } catch (error) {
      this.error =
        error instanceof Error ? error.message : '無法讀取商品類別。';
    } finally {
      this.loadingCategories = false;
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

  get completion(): number {
    const fields = [
      this.name,
      this.categoryName,
      this.channel,
      this.spec,
      this.ingredients,
      this.origin,
      this.filledPoints.length ? 'yes' : '',
    ];
    return Math.round(
      (fields.filter((value) => value.trim()).length / fields.length) * 100,
    );
  }

  addSellingPoint(): void {
    if (this.sellingPoints.length < this.maxSellingPoints)
      this.sellingPoints.push('');
  }

  removeSellingPoint(index: number): void {
    if (this.sellingPoints.length > 1) this.sellingPoints.splice(index, 1);
  }

  async saveProduct(): Promise<void> {
    if (this.saving || this.savedProduct) return;
    this.error = '';
    if (
      this.completion !== 100 ||
      this.categoryId === null ||
      !this.channels.includes(this.channel) ||
      this.filledPoints.length > this.maxSellingPoints
    ) {
      this.error = '請完成所有必填欄位，並至少填寫一點賣點。';
      return;
    }
    this.saving = true;
    try {
      const response = await fetch('/backend/products', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          name: this.name.trim(),
          categoryId: this.categoryId,
          spec: this.spec.trim(),
          ingredients: this.ingredients.trim(),
          origin: this.origin.trim(),
          sellingPoints: this.filledPoints,
          channel: this.channel,
        }),
      });
      if (!response.ok)
        throw new Error('商品儲存失敗（HTTP ' + response.status + '）。');
      const product = (await response.json()) as SavedProduct;
      if (!Number.isSafeInteger(product.id) || product.id <= 0) {
        throw new Error('後端未回傳有效的商品 ID，請先確認商品是否已建立。');
      }
      this.savedProduct = {
        id: product.id,
        channel: product.channel || this.channel,
      };
    } catch (error) {
      this.error = error instanceof Error ? error.message : '商品儲存失敗。';
    } finally {
      this.saving = false;
    }
  }

  goToGeneration(): void {
    if (!this.savedProduct) return;
    void this.router.navigate(['/copies-create'], {
      queryParams: {
        productId: this.savedProduct.id,
        channel: this.savedProduct.channel,
      },
    });
  }

  resetForm(): void {
    this.savedProduct = null;
    this.name = this.spec = this.ingredients = this.origin = '';
    this.categoryId = null;
    this.sellingPoints = [''];
    this.error = '';
    void this.loadChannels();
  }
}
