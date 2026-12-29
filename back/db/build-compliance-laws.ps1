# 來源為法務部命令資料集 ZIP、標檢局電器標示基準頁面及本機 ChLaw.json。
# 命令資料集 https://data.gov.tw/dataset/18290
param(
    [string]$LawJson = 'D:\Download\ChLaw.json\ChLaw.json',
    [string]$OrdersZip = "$PSScriptRoot\codex-law-orders.zip",
    [string]$ElectricalPage = "$PSScriptRoot\codex-electrical-standard.html",
    [string]$Output = "$PSScriptRoot\..\src\main\resources\compliance\category-laws.json"
)

$lawNames = @('食品安全衛生管理法','化粧品衛生安全管理法','商品標示法','環境用藥管理法','商品檢驗法','公平交易法','消費者保護法')
$orderNames = @('食品及相關產品標示宣傳廣告涉及不實誇張易生誤解或醫療效能認定準則','化粧品標示宣傳廣告涉及虛偽誇大或醫療效能認定準則','食品用洗潔劑衛生標準（96.09.20訂定）')
$selected = [System.Collections.Generic.List[object]]::new()
$sourceLaws = Get-Content -LiteralPath $LawJson -Raw -Encoding utf8 | ConvertFrom-Json
foreach ($name in $lawNames) {
    $law = @($sourceLaws.Laws | Where-Object LawName -eq $name)
    if ($law.Count -ne 1) { throw "法律數量異常 $name" }
    $selected.Add($law[0])
}
Add-Type -AssemblyName System.IO.Compression.FileSystem
$archive = [System.IO.Compression.ZipFile]::OpenRead((Resolve-Path $OrdersZip).Path)
try {
    $reader = [System.Xml.XmlReader]::Create($archive.GetEntry('MingLing.xml').Open())
    try {
        while ($reader.ReadToFollowing('法規')) {
            $xmlText = $reader.ReadOuterXml()
            if (-not $orderNames.Where({ $xmlText.Contains("<法規名稱>$_</法規名稱>") }).Count) { continue }
            $doc = [xml]$xmlText
            $item = $doc.法規
            if ($item.廢止註記 -eq '廢') { continue }
            $articles = @($item.法規內容.條文 | ForEach-Object {
                $number = $_.SelectSingleNode('條號').InnerText.Trim()
                if ($number -and $number -notmatch '^第') {
                    $number = "第 $number 條"
                }
                [pscustomobject]@{ ArticleType = 'A'; ArticleNo = $number; ArticleContent = $_.SelectSingleNode('條文內容').InnerText.Trim() }
            })
            $selected.Add([pscustomobject]@{
                LawLevel = '命令'; LawName = [string]$item.法規名稱; LawURL = [string]$item.法規網址
                LawCategory = [string]$item.法規類別; LawModifiedDate = [string]$item.最新異動日期
                EngLawName = [string]$item.英文法規名稱; LawArticles = $articles
            })
        }
    } finally { $reader.Dispose() }
} finally { $archive.Dispose() }
if ($selected.Count -ne ($lawNames.Count + $orderNames.Count)) {
    $selected | Select-Object LawName, LawModifiedDate
    throw '部分法規未在命令資料集找到，請確認來源後再匯入。'
}
$standardPage = Get-Content -LiteralPath $ElectricalPage -Raw -Encoding utf8
$cells = @([regex]::Matches($standardPage,'(?s)<td[^>]*>(.*?)</td>') | ForEach-Object {
    [System.Net.WebUtility]::HtmlDecode(($_.Groups[1].Value -replace '<br\s*/?>',"`n" -replace '<[^>]+>','')).Trim()
} | Where-Object { $_.Length -gt 0 })
if ($cells.Count -ne 46 -or $cells[2] -notmatch '^本基準依' -or $cells[45] -notmatch '^本基準自') {
    throw '電器標示基準頁面格式已變更，請確認來源。'
}
$pointContents = @($cells[2], $cells[3], ($cells[4..30] -join "`n"), ($cells[31..44] -join "`n"), $cells[45])
$points = @(for ($i = 0; $i -lt $pointContents.Count; $i++) {
    [pscustomobject]@{ ArticleType = 'A'; ArticleNo = "第 $($i+1) 點"; ArticleContent = $pointContents[$i] }
})
$selected.Add([pscustomobject]@{
    LawLevel = '命令'; LawName = '電器及電子商品標示基準'
    LawURL = 'https://www.bsmi.gov.tw/bsmiGIP/wSite/laws/review.jsp?lawId=502880825f6c6ec0015f6cb95eb51121'
    LawCategory = '經濟部'; LawModifiedDate = '20221123'; EngLawName = ''; LawArticles = $points
})
@{ Laws = @($selected) } | ConvertTo-Json -Depth 10 | Set-Content -LiteralPath $Output -Encoding utf8NoBOM
$selected | Select-Object LawName, LawModifiedDate, @{n='Articles';e={@($_.LawArticles).Count}}
