import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';

interface CopyVersion {
  id: number;
  createdAt: string;
  high: number;
  medium: number;
  hints: number;
  passed?: boolean;
  title: string;
  points: string[];
  description: string;
}

@Component({
  selector: 'app-copies-history',
  imports: [RouterLink],
  templateUrl: './copies-history.component.html',
  styleUrl: './copies-history.component.scss'
})
export class CopiesHistoryComponent {
  currentVersion = 4;
  selectedVersions = [3, 4];

  versions: CopyVersion[] = [
    { id: 1, createdAt: '2026/12/07 15:37', high: 2, medium: 3, hints: 2, title: '台南青仁黑豆茶｜每天一杯穩定血壓', points: ['醫師推薦，排毒養顏', '嚴選 台灣契作黑豆', '無咖啡因，睡前也能安心喝'], description: '選用台南契作青仁黑豆，低溫焙炒後慢火烘焙，豆香濃郁、口感溫潤。每天一杯幫助消化，還能營養補給，是全家人最好的日常飲品。長輩喝了血管更暢通，手腳不再冰冷。' },
    { id: 2, createdAt: '2026/12/07 15:38', high: 2, medium: 2, hints: 2, title: '台南青仁黑豆茶｜每天一杯穩定血壓', points: ['醫師推薦，排毒養顏', '嚴選 台灣契作黑豆', '無咖啡因，睡前也能安心喝'], description: '選用台南契作青仁黑豆，低溫焙炒後慢火烘焙，豆香濃郁、口感溫潤。每天一杯幫助消化，是全家人最好的日常飲品。長輩喝了血管更暢通，手腳不再冰冷。' },
    { id: 3, createdAt: '2026/12/07 15:38', high: 2, medium: 2, hints: 1, title: '台南青仁黑豆茶｜每天一杯穩定血壓', points: ['醫師推薦，排毒養顏', '嚴選 台灣契作黑豆', '無咖啡因，睡前也能安心喝'], description: '選用台南契作青仁黑豆，低溫焙炒後慢火烘焙，豆香濃郁、口感溫潤。每天一杯幫助消化，還能營養補給，是全家人最好的日常飲品。長輩喝了血管更暢通，手腳不再冰冷。' },
    { id: 4, createdAt: '2026/12/07 15:38', high: 0, medium: 0, hints: 0, passed: true, title: '台南青仁黑豆茶｜豆香溫潤，每天一杯好自在', points: ['台南契作黑豆，用心焙焙', '嚴選 台灣契作黑豆', '無咖啡因，睡前也能安心喝'], description: '選用台南契作青仁黑豆，低溫焙炒後慢火烘焙，豆香濃郁、口感溫潤。每天一杯幫助消化，是全家人喜愛的日常飲品。冬天熱熱喝，香氣暖暖心。' }
  ];

  isSelected(id: number): boolean { return this.selectedVersions.includes(id); }

  toggleVersion(id: number): void {
    if (this.isSelected(id)) {
      this.selectedVersions = this.selectedVersions.filter(versionId => versionId !== id);
      return;
    }
    if (this.selectedVersions.length === 2) return;
    this.selectedVersions = [...this.selectedVersions, id].sort((a, b) => a - b);
  }

  get selectedVersionDetails(): CopyVersion[] {
    return this.selectedVersions.map(id => this.versions.find(version => version.id === id)!).filter(Boolean);
  }
}
