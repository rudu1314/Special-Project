import { HttpClient } from '@angular/common/http';
import { Component, OnInit } from '@angular/core';
import { Router, RouterLink } from '@angular/router';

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

interface CategoryOption {
  id: number;
  code: string;
  name: string;
}

@Component({
  selector: 'app-products-editor',
  standalone: true,
  imports: [RouterLink],
  templateUrl: './products-editor.component.html',
  styleUrl: './products-editor.component.scss',
})
export class ProductsEditorComponent implements OnInit {
  private readonly apiUrl = 'http://localhost:8080/api/products';
  private readonly categoriesUrl = 'http://localhost:8080/api/v1/categories';

  /** 品類清單來自資料庫（categories 表），不再寫死 id。 */
  categories: CategoryOption[] = [];
  categoriesLoading = false;
  categoriesError = '';

  readonly maxSellingPoints = 5;
  readonly maxSellingPointLength = 50;

  productName = '';
  categoryId: number | null = null;
  channel = '';
  spec = '';
  ingredients = '';
  origin = '';
  sellingPoints: string[] = ['', ''];

  saved = false;
  showToast = false;
  saving = false;
  errorMessage = '';
  savedProduct: ProductResponse | null = null;

  constructor(
    private readonly http: HttpClient,
    private readonly router: Router,
  ) {}

  ngOnInit(): void {
    this.loadCategories();
  }

  loadCategories(): void {
    this.categoriesLoading = true;
    this.categoriesError = '';
    this.http.get<CategoryOption[]>(this.categoriesUrl).subscribe({
      next: (result) => {
        this.categories = result;
        this.categoriesLoading = false;
        if (result.length === 0) {
          this.categoriesError = '資料庫尚無啟用中的品類，請先在後台建立品類。';
        }
      },
      error: (error) => {
        console.error('讀取品類失敗：', error);
        this.categoriesLoading = false;
        this.categoriesError =
          error?.status === 0
            ? '連不上後端服務，品類清單載入失敗，請確認後端已啟動後重新整理。'
            : '品類清單載入失敗，請確認登入狀態後重新整理。';
      },
    });
  }

  get filledSellingPointCount(): number {
    return this.sellingPoints.filter((point) => point.trim()).length;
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
      i === index ? value : point,
    );
  }

  saveProduct(): void {
    if (this.saving || this.saved) return;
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
    if (this.filledSellingPointCount === 0) {
      this.errorMessage = '請至少填寫一點賣點';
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
        .map((point) => point.trim())
        .filter(Boolean),
    };

    this.saving = true;
    this.http.post<ProductResponse>(this.apiUrl, request).subscribe({
      next: (result) => {
      this.savedProduct = result;
      this.saved = true;
      this.saving = false;

      // 新增商品成功後，直接前往文案匯入頁
      void this.router.navigate(['/copies-import'], {
        queryParams: { productId: result.id },
      });
    },
      error: (error) => {
        console.error('新增商品失敗：', error);
        this.errorMessage =
          error?.status === 401 || error?.status === 403
            ? '登入失效，請重新登入後再儲存商品。'
            : error?.status === 0
              ? '連不上後端服務，請確認後端已啟動後再試一次。'
              : error.error?.message || '商品儲存失敗，請稍後再試一次。';
        this.saving = false;
      },
    });
  }

  closeToast(): void {
    this.showToast = false;
  }

  goToCreateCopy(): void {
    if (!this.savedProduct) return;
    void this.router.navigate(['/copies-import'], {
      queryParams: { productId: this.savedProduct.id },
    });
  }
}
