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

interface TemplateOption {
  categoryId: number;
  channel: string;
  enabled: boolean;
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
  channels: string[] = [];
  channelsLoading = false;
  channelsError = '';
  private channelRequest = 0;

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
          this.channel = product.channel ?? '';
          const categoryName = product.categoryName || product.category;
          if (this.categoryId === null && categoryName) {
            this.pendingCategoryName = categoryName;
            this.resolveCategory();
          } else {
            this.loadChannels(this.channel);
          }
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
      this.loadChannels(this.channel);
    }
  }

  onCategoryChange(id: number | null): void {
    this.categoryId = id;
    this.loadChannels();
  }

  private loadChannels(preferredChannel = ''): void {
    const request = ++this.channelRequest;
    const categoryId = this.categoryId;
    this.channel = '';
    this.channels = [];
    this.channelsError = '';
    this.channelsLoading = false;
    if (categoryId === null) return;

    this.channelsLoading = true;
    this.http.get<TemplateOption[]>('/backend/templates', {
      params: { categoryId },
    }).subscribe({
      next: (templates) => {
        if (request !== this.channelRequest) return;
        this.channels = [...new Set(templates
          .filter((template) => template.enabled && template.categoryId === categoryId)
          .map((template) => template.channel?.trim())
          .filter((channel): channel is string => !!channel))];
        this.channel = this.channels.find(
          (channel) => channel.toUpperCase() === preferredChannel.trim().toUpperCase(),
        ) ?? '';
        this.channelsLoading = false;
        if (!this.channels.length) {
          this.channelsError = '此品類尚無啟用中的通路模板，請先至後台建立或啟用模板。';
        } else if (preferredChannel && !this.channel) {
          this.channelsError = '原通路的模板已停用，請重新選擇通路。';
        }
      },
      error: () => {
        if (request !== this.channelRequest) return;
        this.channelsLoading = false;
        this.channelsError = '無法載入通路模板，請重新選擇品類或稍後重試。';
      },
    });
  }

  channelLabel(channel: string): string {
    const labels: Record<string, string> = {
      WEBSITE: '電商網站',
      SOCIAL: '社群',
      ECOMMERCE: '電商',
      RETAIL: '實體通路',
    };
    return labels[channel.toUpperCase()] ?? channel;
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
    if (this.channelsLoading || !this.channels.includes(this.channel)) {
      this.errorMessage = '請選擇此品類有啟用模板的通路';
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
