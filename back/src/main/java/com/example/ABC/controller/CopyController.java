
package com.example.ABC.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.example.ABC.dto.CopyRequest;
import com.example.ABC.entity.Copy;
import com.example.ABC.service.CopyService;

@RestController
@RequestMapping("/api/copies")
@CrossOrigin(origins = "http://localhost:4200")
public class CopyController {

    private final CopyService copyService;

    public CopyController(CopyService copyService) {
        this.copyService = copyService;
    }

    // 查詢所有商品文案
    @GetMapping
    public ResponseEntity<List<Copy>> getAllCopies() {
        return ResponseEntity.ok(copyService.getAllCopies());
    }

    // 根據 ID 查詢商品文案
    @GetMapping("/{id}")
    public Copy getCopyById(@PathVariable("id") Long id) {
        return copyService.getCopyById(id);
    }

    // 新增商品文案，同時建立第 1 版
    @PostMapping
    public ResponseEntity<Copy> createCopy(
            @RequestBody CopyRequest request) {

        return ResponseEntity.ok(
                copyService.createCopy(request));
    }

    // 修改商品文案，每次修改建立新版本
    @PutMapping("/{id}")
    public ResponseEntity<Copy> updateCopy(
            @PathVariable("id") Long id,
            @RequestBody CopyRequest request) {

        return ResponseEntity.ok(
                copyService.updateCopy(id, request));
    }

    // 執行商品文案法規檢核
    @PostMapping("/{id}/check")
    public ResponseEntity<Copy> checkCompliance(
            @PathVariable("id") Long id) {

        return ResponseEntity.ok(
                copyService.checkCompliance(id));
    }

    // 送審商品文案
    @PostMapping("/{id}/submit")
    public ResponseEntity<Copy> submitForReview(
            @PathVariable("id") Long id) {

       

        Copy result = copyService.submitForReview(id);

        
        return ResponseEntity.ok(result);
    }
}
