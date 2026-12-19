package com.dayora.finance.transaction.web;

import com.dayora.common.security.CurrentUser;
import com.dayora.common.storage.StorageService;
import com.dayora.finance.transaction.domain.Transaction;
import com.dayora.finance.transaction.dto.TransactionDtos.ReceiptAttachRequest;
import com.dayora.finance.transaction.dto.TransactionDtos.ReceiptUploadRequest;
import com.dayora.finance.transaction.dto.TransactionDtos.TransactionDto;
import com.dayora.finance.transaction.dto.TransactionDtos.TransactionFilter;
import com.dayora.finance.transaction.dto.TransactionDtos.TransactionPage;
import com.dayora.finance.transaction.dto.TransactionDtos.TransactionRequest;
import com.dayora.common.time.AppClock;
import com.dayora.finance.transaction.service.TransactionQueries;
import com.dayora.finance.transaction.service.TransactionService;
import com.dayora.sync.SyncService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Tag(name = "Transactions")
@RestController
@RequestMapping("/api/transactions")
public class TransactionController {

    private final TransactionService service;
    private final TransactionQueries queries;
    private final SyncService sync;
    private final AppClock clock;

    public TransactionController(TransactionService service, TransactionQueries queries, SyncService sync,
                                 AppClock clock) {
        this.service = service;
        this.queries = queries;
        this.sync = sync;
        this.clock = clock;
    }

    @GetMapping
    public TransactionPage search(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) UUID categoryId,
            @RequestParam(required = false) Transaction.Type type,
            @RequestParam(required = false) UUID walletId,
            @RequestParam(required = false) BigDecimal minAmount,
            @RequestParam(required = false) BigDecimal maxAmount,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "30") int size) {
        return service.search(CurrentUser.id(),
                new TransactionFilter(from, to, categoryId, type, walletId, minAmount, maxAmount, q), page, size);
    }

    /** Total spent and received between two dates (inclusive), e.g. for "spent today / this month". */
    @GetMapping("/summary")
    public TransactionQueries.Totals summary(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return queries.totals(CurrentUser.id(), clock.startOfDay(from), clock.startOfDay(to.plusDays(1)));
    }

    @GetMapping("/{id}")
    public TransactionDto get(@PathVariable UUID id) {
        return service.find(CurrentUser.id(), id);
    }

    /** With a {@code clientId} made on the device, sending the same expense twice saves it once (E28-04). */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TransactionDto create(@Valid @RequestBody TransactionRequest req,
                                 @RequestParam(required = false) UUID clientId) {
        return clientId == null ? service.create(CurrentUser.id(), req)
                : sync.createOnce(CurrentUser.id(), clientId, req);
    }

    @PutMapping("/{id}")
    public TransactionDto update(@PathVariable UUID id, @Valid @RequestBody TransactionRequest req) {
        return service.update(CurrentUser.id(), id, req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        service.delete(CurrentUser.id(), id);
    }

    @PostMapping("/{id}/receipt/upload-url")
    public StorageService.PresignedUpload receiptUploadUrl(@PathVariable UUID id,
                                                           @Valid @RequestBody ReceiptUploadRequest req) {
        return service.receiptUploadUrl(CurrentUser.id(), id, req.fileName(), req.contentType(), req.size());
    }

    @PutMapping("/{id}/receipt")
    public TransactionDto attachReceipt(@PathVariable UUID id, @Valid @RequestBody ReceiptAttachRequest req) {
        return service.attachReceipt(CurrentUser.id(), id, req.key());
    }

    @DeleteMapping("/{id}/receipt")
    public TransactionDto removeReceipt(@PathVariable UUID id) {
        return service.removeReceipt(CurrentUser.id(), id);
    }
}
