# FR-04 規則 + 食安法存進 MySQL

## 這包改了什麼

### 新增
- `db/fr04-compliance-rules-mysql.sql`：建 `compliance_rules` 表 + 匯入 129 條規則
  （HIGH 62、MEDIUM 39、HINT 1、ALLOW 27），可重跑，檔尾有驗證查詢。
- `db/food-safety-law-mysql.sql`：建 `laws` + `law_articles` 表 + 匯入
  《食品安全衛生管理法》1 部、10 章、70 條，可重跑，檔尾有驗證查詢。
- `src/main/java/com/example/ABC/copycompliance/ComplianceDataSeeder.java`（啟動自動匯入）
- `src/main/resources/compliance/food-safety-law.json`（食安法種子）
- `src/main/java/com/example/ABC/copycompliance/compliance/ComplianceRuleEntity.java`
- `src/main/java/com/example/ABC/copycompliance/compliance/ComplianceRuleRepository.java`
- `src/main/java/com/example/ABC/copycompliance/law/LawEntity.java`
- `src/main/java/com/example/ABC/copycompliance/law/LawArticleEntity.java`
- `src/main/java/com/example/ABC/copycompliance/law/LawRepository.java`
- `src/main/java/com/example/ABC/copycompliance/law/LawArticleRepository.java`

### 修改
- `src/main/java/com/example/ABC/copycompliance/compliance/ComplianceRuleChecker.java`
  改成每次檢核即時查 MySQL `compliance_rules`（只取 enabled=true），
  不再讀 CSV。在資料庫改規則或停用規則，下一次檢核就生效，不用重啟。
  資料庫沒有啟用規則時會明確報錯，不會全部放行。
- `src/test/java/com/example/ABC/copycompliance/compliance/ComplianceRuleCheckerTest.java`
  單元測試改用小型等值規則清單（不連資料庫），並新增「無規則時報錯」1 個測試。

### 沒動
- `src/main/resources/compliance/food-compliance-rules.csv` 保留，當種子來源與備份，
  程式不再讀它。
- `build.gradle`、`application.properties`、`.env` 都不用改：
  專案本來就有 JPA + MySQL 連線設定。

## 步驟（不用跑 SQL，啟動自動匯入）

1. 把這包 zip 解壓，將裡面的 `back` 資料夾覆蓋合併到你原本的 `back`
   （是合併覆蓋，不要先刪掉原本的專案；這包只有上面列的檔案）。
2. Eclipse：對專案按右鍵 → Gradle → Refresh Gradle Project。
3. 重新啟動 `AbcApplication`。啟動時 `ComplianceDataSeeder` 會自動：
   - 資料表不存在 → JPA 依 Entity 建立 compliance_rules、laws、law_articles
   - compliance_rules 是空的 → 匯入 129 條規則
   - 沒有食安法 → 匯入 1 部、10 章、70 條
   已有資料就跳過，不覆蓋你在資料庫改過的規則。
   主控台會印：`compliance_rules 自動匯入完成：129 條規則` 與
   `《食品安全衛生管理法》自動匯入完成：80 筆（章 + 條）`。
4. 開檢核頁測「幫助排毒」：應該跟之前一樣是中風險、準則第4條第3款。
5. 證明規則真的來自資料庫（可選）：
   ```sql
   UPDATE compliance_rules SET enabled = false WHERE rule_code = 'FD-EXG-001';
   ```
   再檢核一次，「幫助排毒」會變成只命中「排毒」（FD-EXG-003 還在）。
   測完把 enabled 改回 true。
   db/ 底下的兩支 SQL 是手動匯入的備用方式；重跑 SQL 會覆蓋手動改過的種子規則。

## 驗證狀態

- SQL 由 CSV（129 條）與食安法 JSON（10 章 70 條）程式產生，筆數與分類已核對。
- 助理環境沒有 JDK 與 MySQL，程式未實際編譯、SQL 未實際執行；
  請回報驗證查詢數字與檢核結果，有錯誤把 log 貼回來。
