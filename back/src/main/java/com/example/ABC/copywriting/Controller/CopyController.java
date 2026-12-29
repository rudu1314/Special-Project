package com.example.ABC.copywriting.Controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.ABC.copywriting.Dto.GenerateCopyRequest;
import com.example.ABC.copywriting.Dto.GeneratedCopyResponse;
import com.example.ABC.copywriting.Service.CopyGenerationService;
import com.example.ABC.dto.CopyCheckResponse;
import com.example.ABC.dto.CopyListResponse;
import com.example.ABC.dto.CopyRequest;
import com.example.ABC.dto.CopyVersionResponse;
import com.example.ABC.entity.Copy;
import com.example.ABC.service.CopyService;

@RestController
@RequestMapping("/copies")
public class CopyController {
	private final CopyGenerationService copygenerationservice;
	private final CopyService copyService;
	
	public CopyController(CopyGenerationService copygenerationservice,CopyService copyService) {
		this.copygenerationservice=copygenerationservice;
		 this.copyService = copyService;
	};
	
	@PostMapping("/generate")
	public GeneratedCopyResponse generate(
            @RequestBody GenerateCopyRequest request) {
        return copygenerationservice.generate(request);
    }
	
	
	



    // 查詢所有商品文案
    @GetMapping
    public ResponseEntity<List<Copy>> getAllCopies() {
        return ResponseEntity.ok(copyService.getAllCopies());
    }

    // 提供前端下拉選單使用的文案清單
    @GetMapping("/list")
    public ResponseEntity<List<CopyListResponse>> getCopyList() {
        return ResponseEntity.ok(copyService.getCopyList());
    }

    // 根據 ID 查詢商品文案
    @GetMapping("/{id}")
    public Copy getCopyById(@PathVariable("id") Long id) {
        return copyService.getCopyById(id);
    }

    // 取得指定文案的目前版本內容
    @GetMapping("/{id}/current-version")
    public CopyVersionResponse getCurrentVersion(
            @PathVariable("id") Long id) {
        return copyService.getCurrentVersionResponse(id);
    }
 // 查詢文案的所有版本紀錄
    @GetMapping("/{id}/versions")
    public ResponseEntity<List<CopyVersionResponse>> getCopyVersions(
            @PathVariable("id") Long id) {
        return ResponseEntity.ok(copyService.getAllVersions(id));
    }

    // 新增商品文案，同時建立第 1 版
    @PostMapping
    public ResponseEntity<Copy> createCopy(
            @RequestBody CopyRequest request) {
        return ResponseEntity.ok(copyService.createCopy(request));
    }

    // 修改商品文案，每次修改建立新版本
    @PutMapping("/{id}")
    public ResponseEntity<Copy> updateCopy(
            @PathVariable("id") Long id,
            @RequestBody CopyRequest request) {
        return ResponseEntity.ok(copyService.updateCopy(id, request));
    }

    // 執行商品文案法規檢核，回傳詳細檢核結果
    @PostMapping("/{id}/check")
    public ResponseEntity<CopyCheckResponse> checkCompliance(
            @PathVariable("id") Long id) {
        return ResponseEntity.ok(copyService.checkCompliance(id));
    }
 // FR-10：查詢指定版本的法規檢核結果
    @GetMapping("/{id}/versions/{versionNo}/check")
    public ResponseEntity<CopyCheckResponse> getVersionCheckResult(
            @PathVariable("id") Long id,
            @PathVariable("versionNo") Integer versionNo) {

        return ResponseEntity.ok(
                copyService.getVersionCheckResult(id, versionNo));
    }
    // 送審商品文案
    @PostMapping("/{id}/submit")
    public ResponseEntity<Copy> submitForReview(
            @PathVariable("id") Long id) {

        Copy result = copyService.submitForReview(id);
        return ResponseEntity.ok(result);
    }
	
}
