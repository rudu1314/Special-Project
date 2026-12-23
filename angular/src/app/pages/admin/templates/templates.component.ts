import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';

interface CopyTemplate {
  id: number;
  categoryId: number;
  categoryCode: string;
  categoryName: string;
  channel: string;
  brandGuide: string;
  templateBody: string;
  fewShotExamples: string[] | null;
  version: number;
  enabled: boolean;
}

interface CopyTemplateVersion {
  id: number;
  templateId: number;
  categoryId: number;
  categoryCode: string;
  categoryName: string;
  versionNo: number;
  channel: string;
  brandGuide: string;
  templateBody: string;
  fewShotExamples: string[] | null;
  createdAt: string;
}

interface TemplateForm {
  categoryId: number | null;
  channel: string;
  brandGuide: string;
  templateBody: string;
  fewShotExamplesText: string;
  enabled: boolean;
}

interface SaveTemplateRequest {
  categoryId: number;
  channel: string;
  brandGuide: string;
  templateBody: string;
  fewShotExamples: string[];
  enabled?: boolean;
}

@Component({
  selector: 'app-templates',
  standalone: true,
  imports: [FormsModule],
  templateUrl: './templates.component.html',
  styleUrl: './templates.component.scss',
})
export class TemplatesComponent implements OnInit {
  templates: CopyTemplate[] = [];

  isLoading = false;
  isSaving = false;
  errorMessage = '';

  showForm = false;
  editingTemplateId: number | null = null;

  showHistory = false;
  historyTemplate: CopyTemplate | null = null;
  templateVersions: CopyTemplateVersion[] = [];
  isLoadingHistory = false;
  historyError = '';

  draft: TemplateForm = this.emptyForm();

  ngOnInit(): void {
    void this.loadTemplates();
  }

  async loadTemplates(): Promise<void> {
    this.isLoading = true;
    this.errorMessage = '';

    try {
      const response = await fetch('/backend/templates');

      if (!response.ok) {
        throw new Error(`讀取模板失敗：HTTP ${response.status}`);
      }

      this.templates = (await response.json()) as CopyTemplate[];
    } catch (error) {
      this.errorMessage =
        error instanceof Error ? error.message : '讀取模板時發生錯誤';
    } finally {
      this.isLoading = false;
    }
  }

  async openHistory(template: CopyTemplate): Promise<void> {
    this.historyTemplate = template;
    this.templateVersions = [];
    this.historyError = '';
    this.showHistory = true;
    this.isLoadingHistory = true;

    try {
      const response = await fetch(
        `/backend/templates/${template.id}/versions`,
      );

      if (!response.ok) {
        throw new Error(`讀取版本紀錄失敗：HTTP ${response.status}`);
      }

      this.templateVersions =
        (await response.json()) as CopyTemplateVersion[];
    } catch (error) {
      this.historyError =
        error instanceof Error ? error.message : '讀取版本紀錄時發生錯誤';
    } finally {
      this.isLoadingHistory = false;
    }
  }

  closeHistory(): void {
    this.showHistory = false;
    this.historyTemplate = null;
    this.templateVersions = [];
    this.historyError = '';
  }

  formatDateTime(value: string): string {
    const date = new Date(value);

    if (Number.isNaN(date.getTime())) {
      return value;
    }

    return date.toLocaleString('zh-TW', { hour12: false });
  }

  openCreateForm(): void {
    this.editingTemplateId = null;
    this.draft = this.emptyForm();
    this.errorMessage = '';
    this.showForm = true;
  }

  openEditForm(template: CopyTemplate): void {
    this.editingTemplateId = template.id;
    this.draft = {
      categoryId: template.categoryId,
      channel: template.channel,
      brandGuide: template.brandGuide ?? '',
      templateBody: template.templateBody,
      fewShotExamplesText: (template.fewShotExamples ?? []).join('\n'),
      enabled: template.enabled,
    };
    this.errorMessage = '';
    this.showForm = true;
  }

  cancelForm(): void {
    this.showForm = false;
    this.editingTemplateId = null;
    this.errorMessage = '';
  }

  async saveTemplate(): Promise<void> {
    const categoryId = this.draft.categoryId;

    if (
      categoryId === null ||
      !Number.isInteger(categoryId) ||
      categoryId <= 0 ||
      !this.draft.channel.trim() ||
      !this.draft.templateBody.trim()
    ) {
      this.errorMessage = '請填寫有效的類別 ID、通路和模板內容。';
      return;
    }

    const requestBody: SaveTemplateRequest = {
      categoryId,
      channel: this.draft.channel.trim(),
      brandGuide: this.draft.brandGuide.trim(),
      templateBody: this.draft.templateBody.trim(),
      fewShotExamples: this.draft.fewShotExamplesText
        .split(/\r?\n/)
        .map((example) => example.trim())
        .filter((example) => example.length > 0),
    };

    const isEditing = this.editingTemplateId !== null;

    if (isEditing) {
      requestBody.enabled = this.draft.enabled;
    }

    const url = isEditing
      ? `/backend/templates/${this.editingTemplateId}`
      : '/backend/templates';

    this.isSaving = true;
    this.errorMessage = '';

    try {
      const response = await fetch(url, {
        method: isEditing ? 'PUT' : 'POST',
        headers: {
          'Content-Type': 'application/json',
          Accept: 'application/json',
        },
        body: JSON.stringify(requestBody),
      });

      const responseText = await response.text();

      if (!response.ok) {
        throw new Error(
          responseText || `儲存模板失敗：HTTP ${response.status}`,
        );
      }

      this.cancelForm();
      await this.loadTemplates();
    } catch (error) {
      this.errorMessage =
        error instanceof Error ? error.message : '儲存模板時發生錯誤';
    } finally {
      this.isSaving = false;
    }
  }

  async toggleEnabled(template: CopyTemplate): Promise<void> {
    if (this.isSaving) return;

    const requestBody = {
      categoryId: template.categoryId,
      channel: template.channel,
      brandGuide: template.brandGuide,
      templateBody: template.templateBody,
      fewShotExamples: template.fewShotExamples,
      enabled: !template.enabled,
    };

    this.isSaving = true;
    this.errorMessage = '';

    try {
      const response = await fetch(`/backend/templates/${template.id}`, {
        method: 'PUT',
        headers: {
          'Content-Type': 'application/json',
          Accept: 'application/json',
        },
        body: JSON.stringify(requestBody),
      });

      const responseText = await response.text();

      if (!response.ok) {
        throw new Error(
          responseText || `更新模板狀態失敗：HTTP ${response.status}`,
        );
      }

      await this.loadTemplates();
    } catch (error) {
      this.errorMessage =
        error instanceof Error ? error.message : '更新模板狀態時發生錯誤';
    } finally {
      this.isSaving = false;
    }
  }

  private emptyForm(): TemplateForm {
    return {
      categoryId: null,
      channel: '',
      brandGuide: '',
      templateBody: '',
      fewShotExamplesText: '',
      enabled: true,
    };
  }
}
