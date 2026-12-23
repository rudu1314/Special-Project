

import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { saveProduct } from '../../../shared/products';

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
  name = '';
  category = '';
  channel: 'ecommerce' | 'retail' | '' = '';
  description = '';
  readonly maxSellingPoints = 5;
  readonly maxSellingPointLength = 50;
  categories: CategoryOption[] = [];
  channels: string[] = [];
  categoryId: number | null = null;

  spec = '';
  ingredients = '';
  origin = '';
  sellingPoints: string[] = [''];

  loadingCategories = false;
  loadingChannels = false;
  saving = false;
  error = '';
  channelError = '';
  savedProduct: SavedProduct | null = null;
  private channelRequest = 0;

  constructor(private readonly router: Router) {}

  ngOnInit(): void {
    void this.loadCategories();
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

  async loadChannels(): Promise<void> {
    const request = ++this.channelRequest;
    this.channel = '';
    this.channels = [];
    this.channelError = '';
    this.loadingChannels = false;
    if (this.categoryId === null) return;
    this.loadingChannels = true;
    try {
      const response = await fetch(
        '/backend/templates?categoryId=' + this.categoryId,
      );
      if (!response.ok)
        throw new Error('讀取通路失敗（HTTP ' + response.status + '）。');
      const templates = (await response.json()) as TemplateOption[];
      if (request !== this.channelRequest) return;
      this.channels = [
        ...new Set(
          templates
            .filter((template) => template.enabled && template.channel?.trim())
            .map((template) => template.channel),
        ),
      ];
      if (!this.channels.length)
        this.channelError = '此類別尚無啟用中的通路模板。';
    } catch (error) {
      if (request === this.channelRequest) {
        this.channelError =
          error instanceof Error ? error.message : '無法讀取通路。';
      }
    } finally {
      if (request === this.channelRequest) this.loadingChannels = false;
    }
  }

  get categoryName(): string {
    return (
      this.categories.find((category) => category.id === this.categoryId)
        ?.name ?? ''
    );
  }

  saved = false;
  showToast = false;

  saveProduct(): void {
    if (this.name.trim() && this.channel) {
      const now = new Date();
      const pad = (n: number) => String(n).padStart(2, '0');
      saveProduct({
        name: this.name.trim(),
        category: this.category || '食品',
        channel: this.channel,
        channelLabel: this.channel === 'ecommerce' ? '電商' : '實體通路',
        creator: '我',
        updatedAt: `${now.getFullYear()}/${pad(now.getMonth() + 1)}/${pad(now.getDate())} ${pad(now.getHours())}:${pad(now.getMinutes())}`,
        sellingPoints: this.sellingPoints.map((point) => point.trim()).filter(Boolean),
        description: this.description.trim(),
      });
    }
    this.saved = true;
    this.showToast = true;

    setTimeout(() => {
      this.showToast = false;
    }, 3000);
  }

  get filledPoints(): string[] {
    return this.sellingPoints.map((point) => point.trim()).filter(Boolean);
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

  async saveProduct2(): Promise<void> {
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
