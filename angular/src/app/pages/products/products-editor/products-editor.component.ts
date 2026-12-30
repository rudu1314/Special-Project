import { HttpClient } from '@angular/common/http';
import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';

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
  imports: [RouterLink, FormsModule],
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
  productId: number | null = null;
  isLoading = false;
  categoryId: number | null = null;
  channel = '';
  spec = '';
  ingredients = '';
  origin = '';
  sellingPoints: string[] = ['', ''];

  showToast = false;
  saving = false;
  errorMessage = '';

  constructor(
    private readonly http: HttpClient,
    private readonly route: ActivatedRoute,
  ) {}

  ngOnInit(): void {
    this.loadCategories();
    const id = this.route.snapshot.paramMap.get('id');
    if (!id) return;
    this.productId = Number(id);
    this.isLoading = true;
    this.http
      .get<
        ProductResponse & { category?: string }
      >(`${this.apiUrl}/${this.productId}`)
      .subscribe({
        next: (product) => {
          this.productName = product.name;
          this.categoryId = product.categoryId ?? null;
          if (this.categoryId === null && product.category) {
            this.pendingCategoryName = product.category;
            this.resolveCategory();
          }
          this.channel = product.channel;
          this.spec = product.spec ?? '';
          this.ingredients = product.ingredients ?? '';
          this.origin = product.origin ?? '';
          this.sellingPoints = product.sellingPoints?.length
            ? [...product.sellingPoints]
            : [''];
          this.isLoading = false;
        },
        error: () => {
          this.errorMessage = '無法載入商品資料，請確認商品 ID 與後端服務。';
          this.isLoading = false;
        },
      });
  }

  private pendingCategoryName = '';

  private resolveCategory(): void {
    if (!this.pendingCategoryName) return;
    const category = this.categories.find(
      (item) => item.name === this.pendingCategoryName,
    );
    if (category) {
      this.categoryId = category.id;
      this.pendingCategoryName = '';
    }
  }

  loadCategories(): void {
    this.categoriesLoading = true;
    this.categoriesError = '';
    this.http.get<CategoryOption[]>(this.categoriesUrl).subscribe({
      next: (result) => {
        this.categories = result;
        this.resolveCategory();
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
    if (this.saving || this.isLoading) return;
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
    const category = this.categories.find(
      (item) => item.id === this.categoryId,
    );
    const saveRequest =
      this.productId === null
        ? this.http.post<ProductResponse>(this.apiUrl, request)
        : this.http.post<ProductResponse>(`${this.apiUrl}/edit`, {
            ...request,
            id: this.productId,
            category: category?.name,
          });
    saveRequest.subscribe({
      next: (result) => {
        this.productId = result.id;
        this.showToast = true;
        this.saving = false;
        setTimeout(() => this.closeToast(), 3000);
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

  get isSaving(): boolean {
    return this.saving;
  }

  closeToast(): void {
    this.showToast = false;
  }
}
