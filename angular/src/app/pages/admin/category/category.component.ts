import { CommonModule } from '@angular/common';
import { Component } from '@angular/core';
import { FormsModule } from '@angular/forms';

interface ProductCategory {
  name: string;
  code: string;
  summary: string;
  enabled: boolean;
}

@Component({
  selector: 'app-category',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './category.component.html',
  styleUrl: './category.component.scss'
})
export class CategoryComponent {
  showEditor = false;
  editingCode: string | null = null;
  draft: ProductCategory = this.emptyCategory();

  categories: ProductCategory[] = [
    {
      name: '食品',
      code: 'FOOD',
      summary: '依《食品安全衛生管理法》第 28 條，食品的標示、宣傳或廣告不得有不實、誇張或易生誤解的情形，且不得宣稱醫療效能。依衛福部「食品及相關產品標示宣傳廣告涉及不實誇張易生誤解或醫療效能認定準則」（113 年修正）。',
      enabled: true
    }
  ];

  openNewCategory(): void {
    this.editingCode = null;
    this.draft = this.emptyCategory();
    this.showEditor = true;
  }

  editCategory(category: ProductCategory): void {
    this.editingCode = category.code;
    this.draft = { ...category };
    this.showEditor = true;
  }

  saveCategory(): void {
    const name = this.draft.name.trim();
    const code = this.draft.code.trim().toUpperCase();
    if (!name || !code || !this.draft.summary.trim()) return;

    const updated = { ...this.draft, name, code, summary: this.draft.summary.trim() };
    if (this.editingCode) {
      this.categories = this.categories.map(category => category.code === this.editingCode ? updated : category);
    } else {
      this.categories = [...this.categories, updated];
    }
    this.showEditor = false;
  }

  private emptyCategory(): ProductCategory {
    return { name: '', code: '', summary: '', enabled: true };
  }
}
