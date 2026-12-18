package com.payflow.controller;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.UUID;

import com.payflow.dto.TransactionHistoryResponse;
import com.payflow.dto.TransactionPageResponse;
import com.payflow.entity.TransactionStatus;
import com.payflow.entity.TransactionType;
import com.payflow.security.PayflowUserDetails;
import com.payflow.service.TransactionFilter;
import com.payflow.service.TransactionQueryService;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

@RestController
@RequestMapping("/api/transactions")
public class TransactionController {

    private static final String CSV_CONTENT_TYPE = "text/csv";

    private final TransactionQueryService transactionQueryService;

    public TransactionController(TransactionQueryService transactionQueryService) {
        this.transactionQueryService = transactionQueryService;
    }

    @GetMapping
    public TransactionPageResponse getTransactions(
            @AuthenticationPrincipal PayflowUserDetails user,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) LocalDate from,
            @RequestParam(required = false) LocalDate to,
            @RequestParam(required = false) TransactionType type,
            @RequestParam(required = false) TransactionStatus status,
            @RequestParam(required = false) Long categoryId) {
        return transactionQueryService.search(
                user.getUserId(), new TransactionFilter(search, from, to, type, status, categoryId), page, size);
    }

    @GetMapping("/{transactionId}")
    public TransactionHistoryResponse getTransaction(
            @AuthenticationPrincipal PayflowUserDetails user, @PathVariable UUID transactionId) {
        return transactionQueryService.getTransaction(user.getUserId(), transactionId);
    }

    @GetMapping("/export")
    public ResponseEntity<StreamingResponseBody> exportTransactions(
            @AuthenticationPrincipal PayflowUserDetails user,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) LocalDate from,
            @RequestParam(required = false) LocalDate to,
            @RequestParam(required = false) TransactionType type,
            @RequestParam(required = false) TransactionStatus status,
            @RequestParam(required = false) Long categoryId) {
        TransactionFilter filter = new TransactionFilter(search, from, to, type, status, categoryId);
        TransactionFilter validatedFilter = transactionQueryService.validateFilter(filter);
        StreamingResponseBody responseBody = outputStream -> {
            try (BufferedWriter writer =
                    new BufferedWriter(new OutputStreamWriter(outputStream, StandardCharsets.UTF_8))) {
                writer.write("Transaction ID,Date,Type,Direction,Description,Category,Amount,Status\r\n");
                int page = 0;
                TransactionPageResponse currentPage;
                do {
                    currentPage =
                            transactionQueryService.exportPage(user.getUserId(), validatedFilter, page++);
                    for (TransactionHistoryResponse transaction : currentPage.content()) {
                        writeCsvRow(writer, transaction);
                    }
                } while (!currentPage.last());
                writer.flush();
            }
        };

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(CSV_CONTENT_TYPE))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"transactions.csv\"")
                .cacheControl(CacheControl.noStore())
                .body(responseBody);
    }

    private void writeCsvRow(BufferedWriter writer, TransactionHistoryResponse transaction) throws IOException {
        writeRow(
                writer,
                transaction.transactionId().toString(),
                transaction.timestamp().toString(),
                transaction.type().name(),
                transaction.direction().name(),
                transaction.description(),
                transaction.category(),
                transaction.amount().toPlainString(),
                transaction.status().name());
    }

    private void writeRow(BufferedWriter writer, String... values) throws IOException {
        for (int i = 0; i < values.length; i++) {
            if (i > 0) {
                writer.write(',');
            }
            writer.write(csvCell(values[i]));
        }
        writer.write("\r\n");
    }

    private String csvCell(String value) {
        if (value == null) {
            return "";
        }
        String safeValue = value;
        int firstNonWhitespace = 0;
        while (firstNonWhitespace < safeValue.length()
                && safeValue.charAt(firstNonWhitespace) != '\t'
                && safeValue.charAt(firstNonWhitespace) != '\r'
                && safeValue.charAt(firstNonWhitespace) != '\n'
                && (Character.isWhitespace(safeValue.charAt(firstNonWhitespace))
                        || Character.isSpaceChar(safeValue.charAt(firstNonWhitespace)))) {
            firstNonWhitespace++;
        }
        if (firstNonWhitespace < safeValue.length()
                && ("\t\r\n=+-@".indexOf(safeValue.charAt(firstNonWhitespace)) >= 0)) {
            safeValue = "'" + safeValue;
        }
        return "\"" + safeValue.replace("\"", "\"\"") + "\"";
    }
}
