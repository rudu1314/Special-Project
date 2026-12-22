import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';
import { FormsModule } from '@angular/forms';
import { saveProduct } from '../../../shared/products';

@Component({
  selector: 'app-products-editor',
  imports: [RouterLink, FormsModule],
  templateUrl: './products-editor.component.html',
  styleUrl: './products-editor.component.scss'
})
export class ProductsEditorComponent {
  name = '';
  category = '';
  channel: 'ecommerce' | 'retail' | '' = '';
  description = '';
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

  closeToast(): void {
    this.showToast = false;
  }
}
