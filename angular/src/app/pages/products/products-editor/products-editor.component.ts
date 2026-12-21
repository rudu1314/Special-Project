import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';

@Component({
  selector: 'app-products-editor',
  imports: [RouterLink],
  templateUrl: './products-editor.component.html',
  styleUrl: './products-editor.component.scss'
})
export class ProductsEditorComponent {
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
