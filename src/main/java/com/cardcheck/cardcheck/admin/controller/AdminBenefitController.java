package com.cardcheck.cardcheck.admin.controller;

import com.cardcheck.cardcheck.benefit.dto.BenefitConfirmRequest;
import com.cardcheck.cardcheck.benefit.dto.BenefitParseRequest;
import com.cardcheck.cardcheck.benefit.dto.CardProductResponse;
import com.cardcheck.cardcheck.benefit.dto.ParsedBenefitResponse;
import com.cardcheck.cardcheck.benefit.exception.BenefitParsingException;
import com.cardcheck.cardcheck.benefit.service.BenefitParsingService;
import com.cardcheck.cardcheck.benefit.service.BenefitService;
import com.cardcheck.cardcheck.common.response.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Locale;

/**
 * 관리자용 혜택 등록 도구. 현재 별도 관리자 권한 체계는 없어 인증된 사용자면 호출 가능 (운영 반영 전 관리자 인가 추가 필요).
 * 2단계 플로우: parse(AI 파싱, 저장 안 함) -> 사람이 검수/수정 -> confirm(실제 저장).
 */
@RestController
@RequestMapping("/admin/benefits")
@RequiredArgsConstructor
public class AdminBenefitController {

    private static final long MAX_PDF_SIZE_BYTES = 20L * 1024 * 1024; // Gemini inline_data 한도(20MB)

    private final BenefitParsingService benefitParsingService;
    private final BenefitService benefitService;

    @PostMapping("/parse")
    public ApiResponse<ParsedBenefitResponse> parse(@Valid @RequestBody BenefitParseRequest request) {
        ParsedBenefitResponse response = benefitParsingService.parse(request);
        return ApiResponse.success(response, "약관 분석이 완료되었습니다. 검수 후 confirm으로 저장하세요.");
    }

    @PostMapping(value = "/parse-pdf", consumes = "multipart/form-data")
    public ApiResponse<ParsedBenefitResponse> parsePdf(
            @RequestParam String cardName,
            @RequestParam(required = false) String organization,
            @RequestParam MultipartFile file) {
        validatePdf(file);

        byte[] pdfBytes;
        try {
            pdfBytes = file.getBytes();
        } catch (IOException e) {
            throw new BenefitParsingException("업로드된 PDF 파일을 읽을 수 없습니다. 다시 시도하거나 수동으로 입력해주세요.");
        }

        ParsedBenefitResponse response = benefitParsingService.parseFromPdf(cardName, organization, pdfBytes);
        return ApiResponse.success(response, "PDF 분석이 완료되었습니다. 검수 후 confirm으로 저장하세요.");
    }

    private void validatePdf(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BenefitParsingException("업로드된 PDF 파일이 없습니다.");
        }
        if (file.getSize() > MAX_PDF_SIZE_BYTES) {
            throw new BenefitParsingException("PDF 파일 크기는 20MB를 초과할 수 없습니다.");
        }

        String contentType = file.getContentType();
        String filename = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase(Locale.ROOT);
        boolean isPdfContentType = contentType != null && contentType.equalsIgnoreCase("application/pdf");
        boolean isPdfExtension = StringUtils.hasText(filename) && filename.endsWith(".pdf");
        if (!isPdfContentType && !isPdfExtension) {
            throw new BenefitParsingException("PDF 파일만 업로드할 수 있습니다.");
        }
    }

    @PostMapping("/confirm")
    public ApiResponse<CardProductResponse> confirm(@Valid @RequestBody BenefitConfirmRequest request) {
        CardProductResponse response = benefitService.confirm(request);
        return ApiResponse.success(response, "카드 혜택이 저장되었습니다.");
    }
}
