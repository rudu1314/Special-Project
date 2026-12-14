import { Component, OnDestroy } from '@angular/core';
import { RouterLink } from '@angular/router';

@Component({
  selector: 'app-copies-import',
  imports: [RouterLink],
  templateUrl: './copies-import.component.html',
  styleUrl: './copies-import.component.scss'
})
export class CopiesImportComponent implements OnDestroy {
  activeTab: 'template' | 'import' = 'template';
  selectedTemplate = 'ecommerce-v1';
  copyTitle = '';
  sellingPoints = ['', '', ''];
  description = '';
  isGenerating = false;
  elapsedSeconds = 0;
  progress = 0;

  private elapsedTimer?: ReturnType<typeof setInterval>;
  private progressTimer?: ReturnType<typeof setInterval>;

  selectTab(tab: 'template' | 'import'): void {
    this.cancelGeneration();
    this.activeTab = tab;
  }

  updateTemplate(template: string): void {
    this.selectedTemplate = template;
  }

  updateCopyTitle(value: string): void {
    this.copyTitle = value;
  }

  updateSellingPoint(index: number, value: string): void {
    this.sellingPoints[index] = value;
  }

  updateDescription(value: string): void {
    this.description = value;
  }

  importDescriptionFile(event: Event): void {
    const file = (event.target as HTMLInputElement).files?.[0];
    if (!file) return;

    const reader = new FileReader();
    reader.onload = () => this.description = String(reader.result ?? '');
    reader.readAsText(file);
  }

  startGeneration(): void {
    if (this.isGenerating) return;

    this.isGenerating = true;
    this.elapsedSeconds = 0;
    this.progress = 4;
    this.elapsedTimer = setInterval(() => this.elapsedSeconds += 1, 1000);
    this.progressTimer = setInterval(() => {
      this.progress = Math.min(this.progress + 1.5, 92);
    }, 300);
  }

  cancelGeneration(): void {
    if (this.elapsedTimer) clearInterval(this.elapsedTimer);
    if (this.progressTimer) clearInterval(this.progressTimer);
    this.elapsedTimer = undefined;
    this.progressTimer = undefined;
    this.isGenerating = false;
    this.elapsedSeconds = 0;
    this.progress = 0;
  }

  ngOnDestroy(): void {
    this.cancelGeneration();
  }
}



