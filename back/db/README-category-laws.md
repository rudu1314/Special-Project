# 商品品類法規

後端啟動時由 `ComplianceDataSeeder` 匯入 `compliance/category-laws.json`，建立 `laws`、`law_articles`、`category_laws` 與各品類的語意規則。既有法規、關聯及相同代碼規則會保留。

| 品類 | 法規 |
| --- | --- |
| 食品 | 食品安全衛生管理法、食品廣告認定準則 |
| 化妝保養品 | 化粧品衛生安全管理法、化粧品廣告認定準則 |
| 清潔用品 | 商品標示法、食品用洗潔劑衛生標準、環境用藥管理法 |
| 家電用品 | 商品標示法、電器及電子商品標示基準、商品檢驗法 |
| 生活用品、其他商品 | 商品標示法 |
| 全品類 | 公平交易法、消費者保護法 |

清潔用品的專法依用途及產品登記判斷。商品檢驗要求須依實際品目與公告核對。新增語意規則為風險提示，需由法規人員確認適用性。

食品與化粧品準則及食品用洗潔劑標準的八份 PDF 保存在 `src/main/resources/compliance/attachments`。啟動時將可擷取的附件文字按頁匯入 `law_articles`，附上原始網址。已存在的頁次會略過。

`detailed-rules.json` 保存各品類的細項判斷說明。啟動時另從標示條文依款建立規則，並將附件頁面加入語意規則。規則使用固定代碼，已存在的代碼會保留。LLM 每批最多接收 10 條規則，並依文字長度分批。批次增加會提高呼叫次數與耗時。

標示缺漏需有完整標示資料才能判斷。附件表格的文字擷取可能遺失欄位關係，涉及成分、濃度或例外條件時須核對原始 PDF。

資料來源為使用者提供的 `ChLaw.json`、[法務部命令資料集](https://data.gov.tw/dataset/18290)及[標檢局電器標示基準](https://www.bsmi.gov.tw/bsmiGIP/wSite/laws/review.jsp?lawId=502880825f6c6ec0015f6cb95eb51121)。

需要重新產生 JSON 時，可執行 `build-compliance-laws.ps1`，並以 `-LawJson`、`-OrdersZip`、`-ElectricalPage` 指定法律 JSON、官方命令 ZIP 和標檢局頁面的本機檔案。資料集更新後需另行確認版本，現有資料庫不會自動覆寫既有條文。
