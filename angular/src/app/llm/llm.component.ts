import { routes } from './../app.routes';
import { CommonModule } from '@angular/common';
import { Component, HostListener, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { HttpClient } from '@angular/common/http';
import { ActivatedRoute } from '@angular/router';

type RiskLevel = 'HIGH' | 'MEDIUM' | 'HINT';
type Field = 'TITLE' | 'BULLET' | 'DESCRIPTION';

interface Finding {
  field: Field;
  bulletIndex: number | null;
  matchedText: string;
  start: number;
  end: number;
  riskLevel: RiskLevel;
  legalBasis: string;
  reason: string;
  suggestion: string | null;
}

interface CheckResult {
  hasIssues: boolean;
  submittable: boolean;
  summary: { high: number; medium: number; hint: number };
  findings: Finding[];
  disclaimer: string;
  categoryName?: string;
  lawArticlesUsed?: number;
  casesUsed?: number;
}

interface Segment {
  text: string;
  risk: RiskLevel | null;
}
interface ProductOption {
  id: number;
  name: string;
  categoryId: number;
  categoryName: string;
  spec: string;
  ingredients: string;
  origin: string;
  sellingPoints: string[];
  channel: string;
}
interface CategoryOption {
  id: number;
  code: string;
  name: string;
  readyToCheck: boolean;
  lawCount: number;
  articleCount: number;
  caseCount: number;
}

@Component({
  selector: 'app-llm',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './llm.component.html',
  styleUrl: './llm.component.scss',
})
export class LlmComponent implements OnInit {
  constructor(
    private readonly route: ActivatedRoute,
    private readonly http: HttpClient,
  ) {}
  title = '';
  /** 商品清單與商品頁同一來源：資料庫 products（GET /api/products）。 */
  products: ProductOption[] = [];
  loadingProducts = false;
  productsStatus = '';
  incomingCopyId: number | null = null;
  bulletsText = '幫助排毒，身體更輕盈\n清爽酸甜，餐後一杯剛剛好';
  description = '每天一杯，有助降血壓，適合忙碌的上班族。';
  categories: CategoryOption[] = [];
  selectedCategoryId: number | null = null;
  selectedChannel = '';
  loadingCategories = false;
  classifyingCategory = false;
  categoryStatus = '';

  checking = false;
  result: CheckResult | null = null;
  error = '';
  status = '請輸入或修改文案後，按「開始檢核」執行檢核。';
  rewriting = false;
  importing = false;
  dragging = false;
  selectedImportFile: File | null = null;
  importFileName = '尚未選擇檔案';
  importStatus = '';
  private activeCheckController: AbortController | null = null;
  private checkRequestId = 0;
  submitted = {
    title: '',
    bullets: [] as string[],
    description: '',
    categoryId: null as number | null,
  };

  readonly fieldLabel: Record<Field, string> = {
    TITLE: '標題',
    BULLET: '賣點',
    DESCRIPTION: '描述',
  };
  readonly riskLabel: Record<RiskLevel, string> = {
    HIGH: '高風險',
    MEDIUM: '中風險',
    HINT: '提示',
  };

  ngOnInit(): void {
    const id = Number(this.route.snapshot.queryParamMap.get('copyId'));
    if (Number.isSafeInteger(id) && id > 0) {
      this.incomingCopyId = id;
      this.title = '';
      this.bulletsText = '';
      this.description = '';
      void this.loadIncomingCopy(id);
    }
    this.loadCategories();
    this.loadProducts();
  }

  private async loadIncomingCopy(id: number): Promise<void> {
    this.status = '正在載入文案……';
    try {
      const response = await fetch(`/backend/copies/${id}/current-version`);
      if (!response.ok) throw new Error(`載入文案失敗（HTTP ${response.status}）`);
      const copy = await response.json() as {
        title: string; bullets: string[] | null; description: string;
      };
      this.title = copy.title;
      this.bulletsText = (copy.bullets ?? []).join('\n');
      this.description = copy.description;
      this.status = '文案已載入，請確認商品類別後開始檢核。';
    } catch (error) {
      this.error = error instanceof Error ? error.message : '載入文案失敗。';
      this.status = '無法載入文案。';
    }
  }

  get selectedCategory(): CategoryOption | undefined {
    return this.categories.find(
      (category) => category.id === this.selectedCategoryId,
    );
  }

  /**
   * 商品類別與商品清單走同一種方式：HttpClient 絕對路徑直連後端並附登入 token。
   * 原本用相對路徑 fetch 靠 ng serve proxy，前端不是用 proxy 開啟時會失敗，
   * 又被一律誤報成「請確認後端已啟動」。
   */
  private loadCategories(): void {
    this.loadingCategories = true;
    this.http
      .get<CategoryOption[]>('http://localhost:8080/api/v1/categories')
      .subscribe({
        next: (result) => {
          this.categories = result;
          this.loadingCategories = false;
          const food = this.categories.find((c) => c.code === 'FOOD');
          this.selectedCategoryId = food?.id ?? this.categories[0]?.id ?? null;
          const selected = this.selectedCategory;
          if (this.categories.length === 0) {
            this.categoryStatus =
              '資料庫尚無啟用中的商品類別，請先在「後台：品類」建立或啟用品類後重新整理。';
          } else if (selected && !selected.readyToCheck) {
            this.categoryStatus =
              '此類別尚未設定完整法規與規則；選它時不會呼叫 LLM 檢核。';
          } else {
            this.categoryStatus = '';
          }
        },
        error: (error) => {
          console.error('讀取商品類別失敗：', error);
          this.loadingCategories = false;
          this.categoryStatus =
            error?.status === 0
              ? '連不上後端服務，商品類別載入失敗，請確認後端已啟動（8080）後重新整理。'
              : error?.status === 401 || error?.status === 403
                ? '登入已失效或權限不足，商品類別載入失敗，請重新登入。'
                : `商品類別載入失敗（HTTP ${error?.status ?? '未知'}），請重新整理；若持續發生請查後端紀錄。`;
        },
      });
  }

  /** 與商品頁列表同一支 API、同一張 products 資料表，不再讀瀏覽器本機清單。 */
  private loadProducts(): void {
    this.loadingProducts = true;
    this.productsStatus = '';
    this.http
      .get<ProductOption[]>('http://localhost:8080/api/products')
      .subscribe({
        next: (result) => {
          this.products = result;
          this.loadingProducts = false;
          if (result.length === 0) {
            this.productsStatus =
              '資料庫尚無商品，請先到「商品」頁點右上「新增商品」建立，建好後這裡就會出現。';
          }
        },
        error: (error) => {
          console.error('讀取商品清單失敗：', error);
          this.loadingProducts = false;
          this.productsStatus =
            error?.status === 401 || error?.status === 403
              ? '登入已失效或權限不足，商品清單載入失敗，請重新登入。'
              : '商品清單載入失敗，請確認後端已啟動後重新整理。';
        },
      });
  }

  /** 標題選了商品品名，通路、賣點、描述、品類自動帶入該商品在資料庫的資料。 */
  onTitleSelected(): void {
    const product = this.products.find((item) => item.name === this.title);
    if (product) {
      this.selectedChannel =
        product.channel === 'ECOMMERCE'
          ? 'ecommerce'
          : product.channel === 'RETAIL'
            ? 'retail'
            : '';
      this.bulletsText = (product.sellingPoints || []).join('\n');
      // 資料庫商品沒有 description 欄位，描述由規格/成分/產地組成，沒有就不編造
      this.description = [
        product.spec ? `規格：${product.spec}` : '',
        product.ingredients ? `成分：${product.ingredients}` : '',
        product.origin ? `產地：${product.origin}` : '',
      ]
        .filter(Boolean)
        .join('\n');
      if (product.categoryId) this.selectedCategoryId = product.categoryId;
    }
    this.markCopyChanged();
  }

  /** 匯入文件或範例帶入的標題不在商品清單時，仍要在下拉裡顯示得出來。 */
  get titleNotInProducts(): boolean {
    return !!this.title && !this.products.some((item) => item.name === this.title);
  }

  onCategoryChanged(): void {
    this.categoryStatus = this.selectedCategory?.readyToCheck
      ? ''
      : '此類別尚未設定完整法規與規則；按檢核時後端會阻止 LLM 呼叫。';
    this.markCopyChanged();
  }

  async classifyCategory(): Promise<void> {
    if (!this.title.trim()) {
      this.categoryStatus = '請先在「標題」輸入商品名稱，再點 AI 協助判斷。';
      return;
    }
    this.classifyingCategory = true;
    this.categoryStatus = 'AI 正在依商品名稱與描述判斷類別…';
    try {
      const token = localStorage.getItem('abc_jwt_token');
      const response = await this.fetchWithRateLimitRetry('http://localhost:8080/api/v1/categories/classify', {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          ...(token ? { Authorization: `Bearer ${token}` } : {}),
        },
        body: JSON.stringify({
          productName: this.title,
          description: this.description,
        }),
      }, 'AI 協助判斷');
      const data = await response.json().catch(() => ({}));
      if (!response.ok)
        throw new Error(data.message || `分類失敗（HTTP ${response.status}）`);
      this.selectedCategoryId = data.categoryId;
      this.markCopyChanged();
      const percentage = Math.round((data.confidence || 0) * 100);
      this.categoryStatus = data.readyToCheck
        ? `AI 建議「${data.categoryName}」（信心度 ${percentage}%）：${data.reason}`
        : `AI 建議「${data.categoryName}」（信心度 ${percentage}%），但此類別尚無完整法規資料，檢核不會呼叫 LLM。`;
    } catch (e) {
      this.categoryStatus = (e as Error).message;
    } finally {
      this.classifyingCategory = false;
    }
  }

  get bannerClass(): string {
    if (!this.result) return '';
    if (!this.result.hasIssues) return 'ok';
    return this.result.submittable ? 'warn' : 'bad';
  }

  get bannerIcon(): string {
    if (!this.result) return '';
    if (!this.result.hasIssues) return '✓';
    return this.result.submittable ? '!' : '✗';
  }

  get bannerText(): string {
    if (!this.result) return '';
    if (!this.result.hasIssues) return '未發現問題，可以送審';
    if (!this.result.submittable)
      return '有高風險詞句，不可送審。請先修正下方標紅的內容。';
    return '無高風險，可以送審，但有中低風險詞句，建議先修正。';
  }

  @HostListener('document:keydown', ['$event'])
  onKeydown(event: KeyboardEvent): void {
    if (
      (event.ctrlKey || event.metaKey) &&
      event.key === 'Enter' &&
      !this.checking
    ) {
      void this.check();
    }
  }

  fillClean(): void {
    this.title = '天然酵素飲';
    this.bulletsText = '清爽酸甜，餐後一杯剛剛好\n嚴選在地水果，低溫發酵';
    this.description = '以新鮮水果低溫發酵製成，口感清爽，適合日常飲用。';
    this.markCopyChanged();
  }

  private readCopyInput(): {
    title: string;
    bullets: string[];
    description: string;
    categoryId: number | null;
  } {
    return {
      title: this.title,
      bullets: this.bulletsText
        .split('\n')
        .map((x) => x.trim())
        .filter(Boolean),
      description: this.description,
      categoryId: this.selectedCategoryId,
    };
  }

  /** 文案一改就清掉舊結果，避免看到過期的檢核。 */
  markCopyChanged(): void {
    if (this.activeCheckController) {
      this.activeCheckController.abort();
      this.checkRequestId++;
      this.activeCheckController = null;
      this.checking = false;
    }
    this.result = null;
    this.error = '';
    if (this.categoryStatus.startsWith('AI 建議')) {
      this.categoryStatus =
        '文案已修改，請確認目前商品類別仍正確；需要重新判斷時再按「AI 協助判斷」。';
    }
    this.status = '文案已修改，請按「開始檢核」重新檢核。';
  }

  /**
   * AI 限流（HTTP 503）自動重試：檢核與改寫共用每分鐘額度，
   * 被擋時倒數等待額度恢復後重送，最多 2 次，不用使用者一直手動按。
   */
  private async fetchWithRateLimitRetry(
    url: string,
    init: RequestInit,
    label: string,
    onWait?: (message: string) => void,
  ): Promise<Response> {
    const show = onWait ?? ((message: string) => (this.status = message));
    for (let attempt = 0; ; attempt++) {
      const res = await fetch(url, init);
      if (res.status !== 503 || attempt >= 2) return res;
      for (let wait = 25; wait > 0; wait--) {
        if ((init.signal as AbortSignal | undefined)?.aborted) return res;
        show(`AI 額度忙碌中，${wait} 秒後自動重試${label}（第 ${attempt + 1} 次）…`);
        await new Promise((resolve) => setTimeout(resolve, 1000));
      }
      show(`正在重新${label}…`);
    }
  }

  async check(): Promise<void> {
    const input = this.readCopyInput();
    if (!input.categoryId) {
      this.error = '請先選擇商品類別。';
      this.result = null;
      return;
    }
    if (!this.selectedCategory?.readyToCheck) {
      this.error = '此商品類別尚未建立法規與檢核規則，未呼叫 LLM。';
      this.result = null;
      return;
    }
    if (
      !input.title.trim() &&
      input.bullets.length === 0 &&
      !input.description.trim()
    ) {
      this.status = '請至少輸入標題、賣點或描述其中一項。';
      this.result = null;
      return;
    }
    const requestId = ++this.checkRequestId;
    this.activeCheckController?.abort();
    const controller = new AbortController();
    this.activeCheckController = controller;
    this.submitted = input;
    this.checking = true;
    this.error = '';
    this.result = null;
    this.status = '正在呼叫後端執行檢核…';
    try {
      const res = await this.fetchWithRateLimitRetry('/api/v1/compliance/check', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(input),
        signal: controller.signal,
      }, '檢核');
      const data = await res.json().catch(() => ({}));
      if (requestId !== this.checkRequestId) return;
      if (!res.ok) {
        this.error = res.status === 503
          ? 'AI 額度還沒恢復（檢核與改寫共用每分鐘額度，已自動重試 2 次），請等約 1 分鐘後再按「開始檢核」。'
          : `檢核失敗（HTTP ${res.status}）：${data.message || '未知錯誤'}`;
        return;
      }
      this.result = data as CheckResult;
    } catch (e) {
      if (
        (e as Error).name !== 'AbortError' &&
        requestId === this.checkRequestId
      ) {
        this.error = '連不上後端，請確認應用程式有啟動。';
      }
    } finally {
      if (requestId === this.checkRequestId) {
        this.checking = false;
        this.status = '檢核完成；修改文案後請再次按「開始檢核」。';
        this.activeCheckController = null;
      }
    }
  }

  /** AI 修改：整篇改寫後自動重檢（POST /api/v1/compliance/rewrite-all）。 */
  async rewriteAll(): Promise<void> {
    const input = this.readCopyInput();
    if (!input.categoryId || !this.selectedCategory?.readyToCheck) {
      this.status = '請選擇已完成法規與規則設定的商品類別；本次未呼叫 LLM。';
      return;
    }
    if (
      !input.title.trim() &&
      input.bullets.length === 0 &&
      !input.description.trim()
    ) {
      this.status = '請至少輸入標題、賣點或描述其中一項。';
      return;
    }
    if (this.activeCheckController) {
      this.activeCheckController.abort();
      this.activeCheckController = null;
      this.checkRequestId++;
      this.checking = false;
    }
    const snapshot = JSON.stringify(input);
    this.rewriting = true;
    this.status = 'AI 正在改寫文案，請稍候…';
    try {
      const res = await this.fetchWithRateLimitRetry('/api/v1/compliance/rewrite-all', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(input),
      }, 'AI 修改');
      const data = await res.json().catch(() => ({}));
      if (!res.ok)
        throw new Error(data.message || `AI 修改失敗（HTTP ${res.status}）`);
      if (typeof data.title !== 'string' || !Array.isArray(data.bullets) || typeof data.description !== 'string') {
        throw new Error('後端回傳的改寫格式錯誤。');
      }
      if (JSON.stringify(this.readCopyInput()) !== snapshot) {
        throw new Error(
          '文案在 AI 修改期間已變更，為避免覆蓋你的輸入，未套用結果。',
        );
      }
      this.title = data.title;
      this.bulletsText = data.bullets.join('\n');
      this.description = data.description;
      this.result = null;
      this.error = '';
      this.status = 'AI 修改已套用，請按「開始檢核」確認風險。';
    } catch (e) {
      this.status = `AI 修改未套用：${(e as Error).message}`;
    } finally {
      this.rewriting = false;
    }
  }

  // ---- 匯入文檔（txt/csv/docx/pdf，POST /api/v1/compliance/import） ----
  openImportDialog(dialog: HTMLDialogElement): void {
    if (this.importing) return;
    this.selectedImportFile = null;
    this.importFileName = '尚未選擇檔案';
    this.importStatus = '';
    dialog.showModal();
  }

  closeImportDialog(dialog: HTMLDialogElement): void {
    if (!this.importing) dialog.close();
  }

  onDialogBackdrop(event: MouseEvent, dialog: HTMLDialogElement): void {
    if (event.target === dialog) this.closeImportDialog(dialog);
  }

  onDialogCancel(event: Event): void {
    if (this.importing) event.preventDefault();
  }

  selectImportFile(event: Event): void {
    const input = event.target as HTMLInputElement;
    this.setImportFile(input.files?.[0] ?? null);
    input.value = '';
  }

  onDragOver(event: DragEvent): void {
    event.preventDefault();
    if (!this.importing) this.dragging = true;
  }

  onDragLeave(event: DragEvent): void {
    if (
      event.relatedTarget &&
      (event.currentTarget as HTMLElement).contains(event.relatedTarget as Node)
    )
      return;
    this.dragging = false;
  }

  onDrop(event: DragEvent): void {
    event.preventDefault();
    this.dragging = false;
    if (this.importing) return;
    const files = event.dataTransfer?.files;
    if (!files || files.length !== 1) {
      this.importStatus = '一次請匯入一個檔案。';
      return;
    }
    this.setImportFile(files[0]);
  }

  private setImportFile(file: File | null): void {
    this.selectedImportFile = null;
    this.importStatus = '';
    if (!file) {
      this.importFileName = '尚未選擇檔案';
      return;
    }
    if (!/\.(txt|csv|docx|pdf)$/i.test(file.name)) {
      this.importFileName = '不支援的檔案格式';
      this.importStatus = '請選擇 .txt、.csv、.docx 或 .pdf 檔案。';
      return;
    }
    if (file.size > 15 * 1024 * 1024) {
      this.importFileName = file.name;
      this.importStatus = '檔案超過 15 MB，請先縮小或拆分檔案。';
      return;
    }
    this.selectedImportFile = file;
    this.importFileName = `${file.name}（${(file.size / 1024 / 1024).toFixed(2)} MB）`;
  }

  async submitImportFile(dialog: HTMLDialogElement): Promise<void> {
    if (!this.selectedImportFile || this.importing) return;
    const formData = new FormData();
    formData.append('file', this.selectedImportFile);
    this.importing = true;
    this.importStatus = '正在讀取文件並整理欄位，請稍候…';
    try {
      const response = await this.fetchWithRateLimitRetry(
        '/api/v1/compliance/import',
        {
          method: 'POST',
          body: formData,
        },
        '匯入文檔',
        (message) => (this.importStatus = message),
      );
      const data = await response.json().catch(() => ({}));
      if (!response.ok)
        throw new Error(
          data.message || `文件匯入失敗（HTTP ${response.status}）`,
        );
      this.title = data.title || '';
      this.bulletsText = (data.bullets || []).join('\n');
      this.description = data.description || '';
      this.markCopyChanged();
      let message = `已從「${data.fileName || this.selectedImportFile.name}」填入標題、賣點與描述`;
      if (data.visionOcrUsed)
        message += `；AI Vision 已辨識 PDF ${data.visionOcrPages} 頁`;
      this.status = `${message}。請按「開始檢核」檢查風險。`;
      this.selectedImportFile = null;
      dialog.close();
    } catch (e) {
      this.importStatus = `匯入失敗：${(e as Error).message}`;
    } finally {
      this.importing = false;
    }
  }

  /** 依後端回傳的 start/end 切段，讓模板逐段標色。 */
  segments(text: string, field: Field, bulletIndex?: number): Segment[] {
    if (!this.result) return [{ text, risk: null }];
    const findings = this.result.findings
      .filter(
        (f) =>
          f.field === field &&
          (field !== 'BULLET' || f.bulletIndex === bulletIndex),
      )
      .sort((a, b) => b.start - a.start);
    let segments: Segment[] = [{ text, risk: null }];
    for (const f of findings) {
      const next: Segment[] = [];
      let pos = 0;
      for (const seg of segments) {
        const segStart = pos;
        const segEnd = pos + seg.text.length;
        pos = segEnd;
        if (seg.risk || f.end <= segStart || f.start >= segEnd) {
          next.push(seg);
          continue;
        }
        const a = Math.max(f.start, segStart) - segStart;
        const b = Math.min(f.end, segEnd) - segStart;
        if (a > 0) next.push({ text: seg.text.slice(0, a), risk: null });
        next.push({ text: seg.text.slice(a, b), risk: f.riskLevel });
        if (b < seg.text.length)
          next.push({ text: seg.text.slice(b), risk: null });
      }
      segments = next;
    }
    return segments;
  }
}
