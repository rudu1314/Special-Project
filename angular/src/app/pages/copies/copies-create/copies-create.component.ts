import { Component, OnInit } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';

interface ReviewIssue {
  id: number;
  level: 'high' | 'medium' | 'hint';
  phrase: string;
  rule: string;
  reason: string;
  suggestion: string;
  field: 'TITLE' | 'BULLET' | 'DESCRIPTION' | 'IMAGE';
  bulletIndex: number | null;
  start: number;
  end: number;
}

/** 後端 LLM 檢核（POST /api/v1/compliance/check）回傳格式，與 llm 頁共用同一支 API。 */
interface LlmCheckResponse {
  hasIssues: boolean;
  submittable: boolean;
  summary: { high: number; medium: number; hint: number };
  findings: Array<{
    field: 'TITLE' | 'BULLET' | 'DESCRIPTION' | 'IMAGE';
    bulletIndex: number | null;
    matchedText: string;
    start: number;
    end: number;
    riskLevel: 'HIGH' | 'MEDIUM' | 'HINT';
    legalBasis: string;
    reason: string;
    suggestion: string | null;
  }>;
  disclaimer: string;
  categoryName?: string;
  /** 圖上逐字轉錄文字（同一次 vision 檢核回傳）：附圖檢核才有，圖上無文字為空字串，沒附圖為 null。 */
  imageText?: string | null;
}

interface CopyVersionApiResponse {
  copyId: number;
  versionNo: number;
  title: string;
  bullets: string[];
  description: string;
}

interface CopyUpdateResponse {
  id: number;
  currentVersion: number;
  status: string;
}
interface CopyCreateResponse {
  id: number;
  currentVersion: number;
  status: string;
}
interface CopyCheckApiResponse {
  copyId: number;
  versionNo: number;
  status: string;
  highRiskCount: number;
  mediumRiskCount: number;
  lowRiskCount: number;
  findings: Array<{
    matchedText: string;
    riskLevel: string;
    reason: string;
    suggestion: string;
  }>;
}
@Component({
  selector: 'app-copies-create',
  imports: [RouterLink],
  templateUrl: './copies-create.component.html',
  styleUrl: './copies-create.component.scss',
})
export class CopiesCreateComponent implements OnInit {
  copyTitle = '台南青仁黑豆茶｜豆香濃';
  sellingPoints = [
    '醫師推薦，排毒養顏',
    '嚴選 台灣契作黑豆',
    '無咖啡因，睡前也能安心喝',
  ];
  description =
    '選用台南契作青仁黑豆，低溫焙炒後慢火烘焙，豆香濃郁、口感溫潤。每天一杯幫助消化，還能營養補給，是全家人最好的日常飲品。長輩喝了血管更暢通，手腳不再冰冷。';

  version = 1;
  copyId: number | null = null;
  productId: number | null = null;
  editCopyId: number | null = null;

  loading = false;
  saving = false;
  copyStatus = 'DRAFT';

  checking = false;
  submitting = false;

  issues: ReviewIssue[] = [];

  // LLM 檢核狀態：idle 尚未檢核 / checking 檢核中 / done 已完成 / error 失敗可重試
  categoryId: number | null = null;
  reviewState: 'idle' | 'checking' | 'done' | 'error' = 'idle';
  reviewError = '';
  reviewNote = '';
  reviewStale = false;
  private checkSeq = 0;

  // AI 直接修改（單一欄位改寫）狀態
  checkWaitSeconds = 0;
  rewritingIssueId: number | null = null;
  modifyingAll = false;
  modifiedSinceCheck = false;
  rewriteWaitSeconds = 0;
  rewriteError = '';
  lastRewrite: {
    field: 'TITLE' | 'BULLET' | 'DESCRIPTION' | 'IMAGE';
    bulletIndex: number | null;
    previous: string;
    applied: string;
    issue: ReviewIssue;
  } | null = null;
  private rewriteStack: NonNullable<CopiesCreateComponent['lastRewrite']>[] =
    [];
  private savedCopy = {
    title: this.copyTitle,
    points: [...this.sellingPoints],
    description: this.description,
  };

  isEditing = false;
  showHistory = false;
  imageName = '';
  imageBase64 = '';
  imageContentType = '';
  // 圖片裡的文字：null=尚未檢核或沒附圖（不顯示）；''=檢核完成但圖上無文字；其餘為轉錄內容。
  imageText: string | null = null;

  constructor(
    private readonly http: HttpClient,
    private readonly route: ActivatedRoute,
    private readonly router: Router,
  ) {}

  ngOnInit(): void {
    // 編輯既有文案
    const editId = Number(this.route.snapshot.queryParamMap.get('edit'));

    if (editId && !Number.isNaN(editId)) {
      this.editCopyId = editId;
      this.loadCopyForEdit(editId);
      return;
    }

    // 新增文案：從網址取得商品 ID
    const productId = Number(
      this.route.snapshot.queryParamMap.get('productId'),
    );

    if (productId && !Number.isNaN(productId)) {
      this.productId = productId;
      console.log('新增文案使用的商品 ID：', this.productId);
      this.resolveCategoryId(productId);
    } else {
      console.error('新增文案時沒有取得商品 ID');
    }
  }

  // 讀取退回文案的最新版本
  loadCopyForEdit(id: number): void {
    this.loading = true;

    this.http
      .get<CopyVersionApiResponse>(
        `http://localhost:8080/copies/${id}/current-version`,
      )
      .subscribe({
        next: (data) => {
          this.productId = data.productId;
          this.resolveCategoryId(data.productId);
          this.copyId = data.copyId;
          this.copyTitle = data.title ?? '';
          this.sellingPoints = data.bullets ?? [];
          this.description = data.description ?? '';
          this.version = data.versionNo ?? 1;

          this.savedCopy = {
            title: this.copyTitle,
            points: [...this.sellingPoints],
            description: this.description,
          };

          // 進入頁面後直接開啟編輯模式
          this.isEditing = true;
          this.loading = false;

          console.log('成功載入待修改文案：', data);
        },
        error: (error) => {
          this.loading = false;
          console.error('讀取文案失敗：', error);
          alert('讀取文案失敗，請確認後端 API。');
        },
      });
  }

  // 檢核結果一律來自後端 LLM 檢核，不再放寫死的範例資料。
  issues: ReviewIssue[] = [];

  /**
   * 由商品清單查商品的品類，讓 LLM 檢核用正確品類法規（只改前端，不動後端）。
   * 商品清單有兩種回傳格式：一種直接給 categoryId，另一種只給品類名稱，
   * 後者再用名稱去品類清單對出 id。都查不到時後端預設食品品類，結果會標示實際品類。
   */
  private resolveCategoryId(productId: number): void {
    if (!productId) return;
    this.http
      .get<
        Array<{
          id: number;
          categoryId?: number;
          category?: string;
          categoryName?: string;
        }>
      >('http://localhost:8080/api/products')
      .subscribe({
        next: (products) => {
          const product = Array.isArray(products)
            ? products.find((item) => item.id === productId)
            : undefined;
          if (!product) return;
          if (product.categoryId) {
            this.categoryId = product.categoryId;
            return;
          }
          const categoryName = product.categoryName || product.category;
          if (!categoryName) return;
          this.http
            .get<
              Array<{ id: number; name: string }>
            >('http://localhost:8080/api/v1/categories')
            .subscribe({
              next: (categories) => {
                const category = Array.isArray(categories)
                  ? categories.find((item) => item.name === categoryName)
                  : undefined;
                if (category) {
                  this.categoryId = category.id;
                }
              },
              error: () => {
                // 查不到品類不擋檢核，後端會用預設品類並在結果標示。
              },
            });
        },
        error: () => {
          // 查不到品類不擋檢核，後端會用預設品類並在結果標示。
        },
      });
  }

  /** 文案改過後，舊結果標示為修改前的結果，避免誤認是目前文案的檢核。 */
  private markReviewStale(): void {
    if (this.reviewState === 'done') {
      this.reviewStale = true;
    }
  }

  private clearReview(): void {
    this.issues = [];
    this.highRiskCount = 0;
    this.mediumRiskCount = 0;
    this.lowRiskCount = 0;
    this.reviewState = 'idle';
    this.reviewError = '';
    this.reviewNote = '';
    this.reviewStale = false;
  }

  beginEdit(): void {
    this.savedCopy = {
      title: this.copyTitle,
      points: [...this.sellingPoints],
      description: this.description,
    };

    this.isEditing = true;
  }

  updateTitle(value: string): void {
    this.copyTitle = value;
    this.markReviewStale();
  }

  updatePoint(index: number, value: string): void {
    this.sellingPoints[index] = value;
    this.markReviewStale();
  }

  updateDescription(value: string): void {
    this.description = value;
    this.markReviewStale();
  }

  // 儲存修改後的新版本
  saveNewVersion(): void {
    if (!this.copyTitle.trim()) {
      alert('請輸入文案標題');
      return;
    }

    if (this.sellingPoints.some((point) => !point.trim())) {
      alert('請完整填寫所有賣點');
      return;
    }

    if (!this.description.trim()) {
      alert('請輸入文案描述');
      return;
    }

    // 修改既有退回文案：呼叫後端 PUT API
    if (this.editCopyId !== null) {
      if (this.productId === null) {
        alert('找不到商品資料，無法儲存');
        return;
      }

      this.saving = true;

      const request = {
        productId: this.productId,
        title: this.copyTitle.trim(),
        bullets: this.sellingPoints.map((point) => point.trim()),
        description: this.description.trim(),
      };

      this.http
        .put<CopyUpdateResponse>(
          `http://localhost:8080/copies/${this.editCopyId}`,
          request,
        )
        .subscribe({
          next: (data) => {
            this.saving = false;

            this.version = data.currentVersion;

            this.savedCopy = {
              title: this.copyTitle,
              points: [...this.sellingPoints],
              description: this.description,
            };

            this.isEditing = false;
            this.copyStatus = data.status;

            this.clearReview();

            alert('文案修改成功！已建立新版本，請重新檢核。');
          },
          error: (error) => {
            this.saving = false;
            console.error('修改文案失敗：', error);

            const message =
              typeof error.error === 'string'
                ? error.error
                : '修改文案失敗，請確認後端 API 及文案狀態。';

            alert(message);
          },
        });

      return;
    }

    // 保留原本沒有指定 ID 時的前端測試行為
    // 新增文案：呼叫後端 POST API
    this.saving = true;

    const request = {
      productId: this.productId,
      source: 'MANUAL',
      title: this.copyTitle.trim(),
      bullets: this.sellingPoints.map((point) => point.trim()),
      description: this.description.trim(),
    };

    this.http
      .post<CopyCreateResponse>('http://localhost:8080/copies', request)
      .subscribe({
        next: (data) => {
          this.saving = false;

          this.copyId = data.id;
          this.version = data.currentVersion;
          this.copyStatus = data.status;
          this.savedCopy = {
            title: this.copyTitle,
            points: [...this.sellingPoints],
            description: this.description,
          };

          this.isEditing = false;

          alert('文案新增成功！');

          void this.router.navigate(['/copies']);
        },
        error: (error) => {
          this.saving = false;
          console.error('新增文案失敗：', error);
          alert('新增文案失敗，請確認商品資料及後端 API。');
        },
      });
  }
  // 執行 LLM 檢核：把目前標題、賣點、描述送後端既有 LLM 檢核 API，
  // 右側結果與上方計數都來自同一次回傳，不再顯示寫死資料。
  // 已儲存且未在編輯時，先跑原本的規則檢核更新送審狀態（CHECKED/DRAFT），再跑 LLM 顯示結果；
  // 編輯中或尚未儲存時只做 LLM 檢核，不改變送審狀態，儲存後需再檢核才能送審。
  checkCompliance(): void {
    const title = this.copyTitle.trim();
    const bullets = this.sellingPoints
      .map((point) => point.trim())
      .filter(Boolean);
    const description = this.description.trim();

    if (!title && bullets.length === 0 && !description && !this.imageBase64) {
      this.reviewState = 'error';
      this.reviewError =
        '請至少輸入標題、賣點或描述其中一項，或上傳商品圖，再進行 LLM 檢核。';
      return;
    }

    const seq = ++this.checkSeq;
    const snapshot = JSON.stringify({ title, bullets, description });
    this.checking = true;
    this.reviewState = 'checking';
    this.lastRewrite = null;
    this.rewriteStack = [];
    this.rewriteError = '';
    this.modifiedSinceCheck = false;
    this.reviewError = '';
    this.reviewNote = '';
    this.reviewStale = false;
    // 檢核中先清掉舊結果，避免把舊結果誤認成這次的。
    this.imageText = null;
    this.issues = [];
    this.highRiskCount = 0;
    this.mediumRiskCount = 0;
    this.lowRiskCount = 0;

    const runLlmCheck = (attempt = 0): void => {
      const request: {
        title: string;
        bullets: string[];
        description: string;
        categoryId?: number;
        imageBase64?: string;
        imageContentType?: string;
      } = {
        title,
        bullets,
        description,
      };
      if (this.categoryId !== null) {
        request.categoryId = this.categoryId;
      }
      const sentImage = !!this.imageBase64;
      if (sentImage) {
        // 附商品圖一起檢核圖上文字與畫面（後端用 vision 模型看圖）。
        request.imageBase64 = this.imageBase64;
        request.imageContentType = this.imageContentType;
      }

      this.http
        .post<LlmCheckResponse>(
          'http://localhost:8080/api/v1/compliance/check',
          request,
        )
        .subscribe({
          next: (data) => {
            if (seq !== this.checkSeq) return;
            this.checking = false;

            // 檢核期間文案又被改過，結果已不是目前文案，標示為修改前的結果。
            const current = JSON.stringify({
              title: this.copyTitle.trim(),
              bullets: this.sellingPoints
                .map((point) => point.trim())
                .filter(Boolean),
              description: this.description.trim(),
            });
            this.reviewStale = current !== snapshot;

            const findings = Array.isArray(data.findings) ? data.findings : [];
            this.issues = findings.map((finding, index) => ({
              id: index + 1,
              level:
                finding.riskLevel === 'HIGH'
                  ? 'high'
                  : finding.riskLevel === 'MEDIUM'
                    ? 'medium'
                    : 'hint',
              phrase: finding.matchedText,
              rule: finding.legalBasis || '未提供條文依據',
              reason: finding.reason || '',
              suggestion:
                finding.suggestion || '請依理由調整此詞句後重新檢核。',
              field: finding.field,
              bulletIndex: finding.bulletIndex,
              start: finding.start,
              end: finding.end,
            }));
            // 計數與右側清單同源：直接用後端 summary，缺漏時由清單計算。
            this.highRiskCount =
              data.summary?.high ??
              this.issues.filter((i) => i.level === 'high').length;
            this.mediumRiskCount =
              data.summary?.medium ??
              this.issues.filter((i) => i.level === 'medium').length;
            this.lowRiskCount =
              data.summary?.hint ??
              this.issues.filter((i) => i.level === 'hint').length;
            // 圖片裡的文字顯示在商品圖區塊下方；只顯示，不填入文案欄位。
            // 舊後端沒回 imageText 時維持 null 不顯示，避免誤報圖上無文字。
            this.imageText =
              sentImage && typeof data.imageText === 'string'
                ? data.imageText
                : null;
            this.reviewState = 'done';
            this.reviewNote = [
              this.reviewNote,
              data.categoryName ? `LLM 檢核品類：${data.categoryName}` : '',
              data.disclaimer || '',
            ]
              .filter(Boolean)
              .join(' ');
          },
          error: (error) => {
            if (seq !== this.checkSeq) return;
            console.error('LLM 檢核失敗：', error);
            if (error?.status === 503 && attempt < 2) {
              // 限流自動重試：倒數等待額度恢復後重送，不用使用者一直手動按。
              this.checkWaitSeconds = 25;
              const timer = setInterval(() => {
                if (seq !== this.checkSeq) {
                  clearInterval(timer);
                  this.checkWaitSeconds = 0;
                  return;
                }
                this.checkWaitSeconds -= 1;
                if (this.checkWaitSeconds <= 0) {
                  clearInterval(timer);
                  runLlmCheck(attempt + 1);
                }
              }, 1000);
              return;
            }
            this.checking = false;
            this.checkWaitSeconds = 0;
            this.reviewState = 'error';
            this.reviewError =
              error?.status === 503
                ? 'AI 額度還沒恢復（檢核與改寫共用每分鐘額度，已自動重試 2 次），請等約 1 分鐘後再按「重新 LLM 檢核」。'
                : this.describeCheckError(error);
          },
        });
    };

    if (this.copyId !== null && !this.isEditing) {
      // 已儲存版本：先以原規則檢核更新送審狀態，失敗不擋 LLM 結果顯示，但要明說。
      this.http
        .post<CopyCheckApiResponse>(
          `http://localhost:8080/copies/${this.copyId}/check`,
          {},
        )
        .subscribe({
          next: (data) => {
            if (seq !== this.checkSeq) return;
            this.copyStatus = data.status;
            runLlmCheck();
          },
          error: (error) => {
            if (seq !== this.checkSeq) return;
            console.error('規則檢核失敗，仍繼續 LLM 檢核：', error);
            this.reviewNote =
              '規則檢核未完成，送審狀態未更新；以下為 LLM 檢核結果。';
            runLlmCheck();
          },
        });
    } else {
      runLlmCheck();
    }
  }

  private describeCheckError(error: {
    status?: number;
    error?: { message?: string } | string;
  }): string {
    const backendMessage =
      typeof error?.error === 'object' ? error.error?.message : undefined;
    if (error?.status === 503) {
      return (
        backendMessage ||
        'AI 服務忙碌中或額度不足，請稍後再按一次「LLM 檢核」重試。'
      );
    }
    if (error?.status === 502) {
      return (
        backendMessage ||
        'LLM 回傳的檢核結果格式異常，請再按一次「LLM 檢核」重試。'
      );
    }
    if (error?.status === 400) {
      return (
        backendMessage || '檢核資料不完整，請確認標題、賣點與描述後再檢核。'
      );
    }
    if (!error?.status) {
      return '連不上後端，請確認後端已啟動（localhost:8080）後再按一次「LLM 檢核」重試。';
    }
    return (
      backendMessage || `LLM 檢核失敗（HTTP ${error.status}），請稍後再試。`
    );
  }

  /** 預覽標色：依 LLM findings 的欄位與位置切段，不再寫死標色位置。 */
  segmentsFor(
    field: 'TITLE' | 'BULLET' | 'DESCRIPTION',
    bulletIndex: number | null,
    text: string,
  ): Array<{ text: string; level: 'high' | 'medium' | 'hint' | null }> {
    const findings = this.issues
      .filter(
        (issue) =>
          issue.field === field &&
          (field !== 'BULLET' || issue.bulletIndex === bulletIndex),
      )
      .sort((a, b) => a.start - b.start);
    if (findings.length === 0 || !text) {
      return [{ text, level: null }];
    }
    const segments: Array<{
      text: string;
      level: 'high' | 'medium' | 'hint' | null;
    }> = [];
    let pos = 0;
    for (const finding of findings) {
      const start = Math.max(pos, Math.min(finding.start, text.length));
      const end = Math.max(start, Math.min(finding.end, text.length));
      if (end <= pos) continue;
      if (start > pos)
        segments.push({ text: text.slice(pos, start), level: null });
      segments.push({ text: text.slice(start, end), level: finding.level });
      pos = end;
    }
    if (pos < text.length)
      segments.push({ text: text.slice(pos), level: null });
    return segments;
  }

  // 送出主管審核
  submitForReview(): void {
    if (this.copyId === null) {
      alert('找不到文案 ID。');
      return;
    }

    if (this.copyStatus !== 'CHECKED') {
      alert('請先完成法規檢核，確認通過後再送審。');
      return;
    }

    this.submitting = true;

    this.http
      .post<any>(`http://localhost:8080/copies/${this.copyId}/submit`, {})
      .subscribe({
        next: (data) => {
          this.submitting = false;
          this.copyStatus = data.status;

          alert('文案已成功送出審核！');

          void this.router.navigate(['/copies']);
        },
        error: (error) => {
          this.submitting = false;
          console.error('送出審核失敗：', error);

          const message =
            typeof error.error === 'string'
              ? error.error
              : '送出審核失敗，請確認文案檢核狀態。';

          alert(message);
        },
      });
  }
  cancelEdit(): void {
    this.copyTitle = this.savedCopy.title;
    this.sellingPoints = [...this.savedCopy.points];
    this.description = this.savedCopy.description;
    this.isEditing = false;

    if (this.editCopyId !== null) {
      void this.router.navigate(['/copies']);
    }
  }

  toggleHistory(): void {
    this.showHistory = !this.showHistory;
  }

  /**
   * 直接幫我修改，改完該筆風險直接從清單消失、計數同步扣掉。
   * 優先用檢核建議裡已經給好的範例句直接替換（不呼叫 AI，不吃額度）；
   * 建議沒有範例句時才呼叫後端 LLM 改寫，撞到限流會倒數等待後自動重試，
   * 因為檢核本身已用掉每分鐘額度的大半，緊接著改寫很容易被擋。
   */
  applySuggestion(issueId: number): void {
    void this.modifyIssue(issueId);
  }

  /** 全部直接修改：逐筆處理清單裡所有風險，改完的逐筆消失。 */
  async modifyAllIssues(): Promise<void> {
    if (this.modifyingAll || this.checking || !this.issues.length) return;
    this.modifyingAll = true;
    this.rewriteError = '';
    const pending = this.issues.filter((issue) => issue.field !== 'IMAGE');
    let failed = 0;
    for (const issue of pending) {
      if (!this.issues.some((item) => item.id === issue.id)) continue;
      const done = await this.modifyIssue(issue.id);
      if (!done) failed += 1;
    }
    this.modifyingAll = false;
    if (failed > 0 && !this.rewriteError) {
      this.rewriteError = `有 ${failed} 筆還沒修改成功，請看上方提示或稍後再按一次。`;
    }
  }

  private async modifyIssue(issueId: number): Promise<boolean> {
    const issue = this.issues.find((item) => item.id === issueId);
    if (!issue || this.rewritingIssueId !== null || this.checking) return false;

    const fieldText = this.fieldTextOf(issue);
    if (!fieldText.includes(issue.phrase)) {
      // 同一欄位先前已直接修改過（AI 改寫回傳的是整個欄位），
      // 這筆的詞句已被前一次改寫一併移除，視為已處理：卡片消失、計數扣掉，
      // 不再呼叫 AI，也不報錯。復原時只把卡片與計數還原，欄位不動。
      const alreadyRewritten = this.rewriteStack.some(
        (item) =>
          item.field === issue.field && item.bulletIndex === issue.bulletIndex,
      );
      if (alreadyRewritten) {
        this.rewriteError = '';
        this.applyRewrite(issue, fieldText, fieldText);
        return true;
      }
      this.rewriteError = '這個詞句已不在目前文案中，請重新 LLM 檢核後再修改。';
      return false;
    }
    this.rewriteError = '';

    const replacement = this.suggestedReplacement(issue);
    if (replacement) {
      let next = fieldText.replace(issue.phrase, replacement);
      next = next.replace(/。。/g, '。').replace(/，，/g, '，');
      this.applyRewrite(issue, fieldText, next);
      return true;
    }

    this.rewritingIssueId = issueId;
    const request: Record<string, unknown> = {
      title: this.copyTitle,
      bullets: [...this.sellingPoints],
      description: this.description,
      field: issue.field,
      bulletIndex: issue.bulletIndex,
      matchedText: issue.phrase,
      riskLevel:
        issue.level === 'high'
          ? 'HIGH'
          : issue.level === 'medium'
            ? 'MEDIUM'
            : 'HINT',
      legalBasis: issue.rule,
      reason: issue.reason,
      suggestion: issue.suggestion,
    };
    if (this.categoryId !== null) {
      request['categoryId'] = this.categoryId;
    }
    return this.requestRewrite(issue, fieldText, request, 0);
  }

  /** 從改寫建議裡取出範例句，例如：改為中性敘述，如「喝完後或許會讓你感到滿意」等。 */
  private suggestedReplacement(issue: ReviewIssue): string | null {
    const quoted = [
      ...issue.suggestion.matchAll(/[「『“]([^」』”]{2,80})[」』”]/g),
    ]
      .map((match) => match[1].trim())
      .filter(
        (text) => text && !text.includes(issue.phrase) && text !== issue.phrase,
      );
    if (!quoted.length) return null;
    return quoted[quoted.length - 1];
  }

  private requestRewrite(
    issue: ReviewIssue,
    fieldText: string,
    request: Record<string, unknown>,
    attempt: number,
  ): Promise<boolean> {
    return new Promise<boolean>((resolve) => {
      this.http
        .post<{
          rewrittenText: string;
        }>('http://localhost:8080/api/v1/compliance/rewrite', request)
        .subscribe({
          next: (data) => {
            this.rewritingIssueId = null;
            this.rewriteWaitSeconds = 0;
            const rewritten = (data.rewrittenText || '').trim();
            if (!rewritten) {
              this.rewriteError =
                'AI 沒有回傳改寫內容，請再按一次「直接幫我修改」。';
              resolve(false);
              return;
            }
            if (this.fieldTextOf(issue) !== fieldText) {
              this.rewriteError =
                '文案在 AI 修改期間已變更，為避免覆蓋你的輸入，未套用改寫結果。';
              resolve(false);
              return;
            }
            this.applyRewrite(issue, fieldText, rewritten);
            resolve(true);
          },
          error: (error) => {
            console.error('AI 直接修改失敗：', error);
            const rateLimited = error?.status === 503;
            if (rateLimited && attempt < 2) {
              // 檢核已用掉每分鐘額度，等待額度恢復後自動重試，不用使用者一直按。
              this.rewriteWaitSeconds = 20;
              const timer = setInterval(() => {
                this.rewriteWaitSeconds -= 1;
                if (this.rewriteWaitSeconds <= 0) {
                  clearInterval(timer);
                  void this.requestRewrite(
                    issue,
                    fieldText,
                    request,
                    attempt + 1,
                  ).then(resolve);
                }
              }, 1000);
              return;
            }
            this.rewritingIssueId = null;
            this.rewriteWaitSeconds = 0;
            this.rewriteError = rateLimited
              ? 'AI 額度還沒恢復（檢核和改寫共用每分鐘額度），請等約 1 分鐘後再按「直接幫我修改」，文案沒有被改動。'
              : this.describeCheckError(error).replaceAll(
                  'LLM 檢核',
                  'AI 修改',
                );
            resolve(false);
          },
        });
    });
  }

  /** 套用改寫：更新欄位、移除該筆風險、計數同步扣掉，並保留復原。 */
  private applyRewrite(
    issue: ReviewIssue,
    previous: string,
    next: string,
  ): void {
    this.lastRewrite = {
      field: issue.field,
      bulletIndex: issue.bulletIndex,
      previous,
      applied: next,
      issue,
    };
    this.rewriteStack.push(this.lastRewrite);
    this.setFieldText(issue, next);
    this.issues = this.issues.filter((item) => item.id !== issue.id);
    if (issue.level === 'high')
      this.highRiskCount = Math.max(0, this.highRiskCount - 1);
    else if (issue.level === 'medium')
      this.mediumRiskCount = Math.max(0, this.mediumRiskCount - 1);
    else this.lowRiskCount = Math.max(0, this.lowRiskCount - 1);
    if (!this.isEditing) {
      this.beginEdit();
      // beginEdit 會把目前內容存成取消時的還原點，改回改寫前內容，取消才能真的還原。
      this.savedCopy = {
        title: issue.field === 'TITLE' ? previous : this.copyTitle,
        points: this.sellingPoints.map((point, index) =>
          issue.field === 'BULLET' && index === issue.bulletIndex
            ? previous
            : point,
        ),
        description:
          issue.field === 'DESCRIPTION' ? previous : this.description,
      };
    }
    this.modifiedSinceCheck = true;
    this.reviewStale = this.issues.length > 0;
    this.focusField(issue);
  }

  /** 復原上次直接修改：欄位、該筆風險與計數一起還原。 */
  undoRewrite(): void {
    if (!this.lastRewrite) return;
    const { field, bulletIndex, previous, issue } = this.lastRewrite;
    if (field === 'TITLE') this.copyTitle = previous;
    else if (field === 'BULLET' && bulletIndex !== null)
      this.sellingPoints[bulletIndex] = previous;
    else if (field === 'DESCRIPTION') this.description = previous;
    if (!this.issues.some((item) => item.id === issue.id)) {
      const order = { high: 0, medium: 1, hint: 2 } as const;
      this.issues = [...this.issues, issue].sort(
        (a, b) => order[a.level] - order[b.level] || a.id - b.id,
      );
      if (issue.level === 'high') this.highRiskCount += 1;
      else if (issue.level === 'medium') this.mediumRiskCount += 1;
      else this.lowRiskCount += 1;
    }
    this.rewriteStack = this.rewriteStack.filter(
      (item) => item !== this.lastRewrite,
    );
    this.lastRewrite = this.rewriteStack[this.rewriteStack.length - 1] ?? null;
    this.reviewStale = true;
  }

  private fieldTextOf(issue: ReviewIssue): string {
    if (issue.field === 'TITLE') return this.copyTitle;
    if (issue.field === 'BULLET')
      return this.sellingPoints[issue.bulletIndex ?? 0] ?? '';
    return this.description;
  }

  private setFieldText(issue: ReviewIssue, value: string): void {
    if (issue.field === 'TITLE') this.copyTitle = value;
    else if (issue.field === 'BULLET' && issue.bulletIndex !== null) {
      this.sellingPoints[issue.bulletIndex] = value;
    } else if (issue.field === 'DESCRIPTION') this.description = value;
  }

  private focusField(issue: ReviewIssue): void {
    const fieldId =
      issue.field === 'TITLE'
        ? 'edit-title'
        : issue.field === 'BULLET'
          ? `edit-point-${issue.bulletIndex ?? 0}`
          : 'edit-description';
    setTimeout(() => {
      const element = document.getElementById(fieldId) as
        | HTMLInputElement
        | HTMLTextAreaElement
        | null;
      if (!element) return;
      element.focus();
      element.scrollIntoView({ behavior: 'smooth', block: 'center' });
    });
  }

  onImageSelected(event: Event): void {
    const file = (event.target as HTMLInputElement).files?.[0];

    if (!file) return;
    // 換圖後舊的圖上文字不再適用，先清除，按檢核後才顯示新圖的。
    this.imageText = null;

    if (file.size > 5 * 1024 * 1024) {
      this.imageName = '檔案超過 5 MB，請重新選擇';
      this.imageBase64 = '';
      this.imageContentType = '';
      return;
    }

    this.imageName = file.name;
    this.imageContentType = file.type;
    const reader = new FileReader();
    reader.onload = () => {
      const result = typeof reader.result === 'string' ? reader.result : '';
      this.imageBase64 = result.includes(',') ? result.split(',')[1] : '';
      if (!this.imageBase64) {
        this.imageName = '商品圖讀取失敗，請重新選擇';
      }
    };
    reader.onerror = () => {
      this.imageBase64 = '';
      this.imageName = '商品圖讀取失敗，請重新選擇';
    };
    reader.readAsDataURL(file);
  }

  private getErrorMessage(responseText: string, status: number): string {
    if (!responseText.trim()) {
      return `生成失敗（HTTP ${status}）。`;
    }

    try {
      const body = JSON.parse(responseText) as {
        message?: string;
        error?: string;
      };

      return body.message ?? body.error ?? `生成失敗（HTTP ${status}）。`;
    } catch {
      return responseText;
    }
  }
}
