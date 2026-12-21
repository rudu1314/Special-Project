import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';

interface ReviewIssue {
  id: number;
  level: 'high' | 'medium';
  phrase: string;
  rule: string;
  reason: string;
  suggestion: string;
}

@Component({
  selector: 'app-copies-create',
  imports: [RouterLink],
  templateUrl: './copies-create.component.html',
  styleUrl: './copies-create.component.scss'
})
export class CopiesCreateComponent {
  copyTitle = '台南青仁黑豆茶｜豆香濃';
  sellingPoints = ['醫師推薦，排毒養顏', '嚴選 台灣契作黑豆', '無咖啡因，睡前也能安心喝'];
  description = '選用台南契作青仁黑豆，低溫焙炒後慢火烘焙，豆香濃郁、口感溫潤。每天一杯幫助消化，還能營養補給，是全家人最好的日常飲品。長輩喝了血管更暢通，手腳不再冰冷。';
  version = 1;
  private savedCopy = { title: this.copyTitle, points: [...this.sellingPoints], description: this.description };
  isEditing = false;
  showHistory = false;
  imageName = '';

  issues: ReviewIssue[] = [
    { id: 1, level: 'high', phrase: '穩定血壓', rule: '準則第 5 條第 1 款', reason: '宣稱改善血壓，涉及改善疾病症狀，屬醫療效能', suggestion: '改為描述風味或食用情境，例如「清爽好入口，適合日常搭配」' },
    { id: 2, level: 'medium', phrase: '醫師推薦', rule: '準則第 4 條第 1 項第 2 款', reason: '以醫事人員推薦暗示功效，易生誤解', suggestion: '刪除推薦用語' },
    { id: 3, level: 'medium', phrase: '排毒', rule: '準則第 4 條第 1 項', reason: '可能暗示產品具有身體調理或療效', suggestion: '改以具體風味與原料特色描述' },
    { id: 4, level: 'high', phrase: '血管更暢通', rule: '準則第 5 條第 1 款', reason: '涉及生理機能及醫療效能宣稱', suggestion: '改為描述飲用感受，避免保證身體效果' }
  ];

  beginEdit(): void {
    this.savedCopy = { title: this.copyTitle, points: [...this.sellingPoints], description: this.description };
    this.isEditing = true;
  }

  updateTitle(value: string): void { this.copyTitle = value; }
  updatePoint(index: number, value: string): void { this.sellingPoints[index] = value; }
  updateDescription(value: string): void { this.description = value; }

  saveNewVersion(): void {
    this.version += 1;
    this.savedCopy = { title: this.copyTitle, points: [...this.sellingPoints], description: this.description };
    this.isEditing = false;
  }

  cancelEdit(): void {
    this.copyTitle = this.savedCopy.title;
    this.sellingPoints = [...this.savedCopy.points];
    this.description = this.savedCopy.description;
    this.isEditing = false;
  }
  toggleHistory(): void { this.showHistory = !this.showHistory; }
  

  applySuggestion(issueId: number): void {
    this.issues = this.issues.filter(issue => issue.id !== issueId);
  }

  onImageSelected(event: Event): void {
    const file = (event.target as HTMLInputElement).files?.[0];
    if (!file) return;
    if (file.size > 5 * 1024 * 1024) {
      this.imageName = '檔案超過 5 MB，請重新選擇';
      return;
    }
    this.imageName = file.name;
  }
}


