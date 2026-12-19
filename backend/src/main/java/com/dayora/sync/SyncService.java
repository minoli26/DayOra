package com.dayora.sync;

import com.dayora.common.exception.ApiException;
import com.dayora.common.exception.BadRequestException;
import com.dayora.common.exception.ConflictException;
import com.dayora.common.time.AppClock;
import com.dayora.finance.transaction.domain.Transaction;
import com.dayora.finance.transaction.dto.TransactionDtos.TransactionDto;
import com.dayora.finance.transaction.dto.TransactionDtos.TransactionRequest;
import com.dayora.finance.transaction.repository.TransactionRepository;
import com.dayora.finance.transaction.service.TransactionService;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Valid;
import jakarta.validation.Validator;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Applies changes made without a connection (E28-04). Each change has an id made on the device and is applied exactly
 * once. When the same transaction was also changed elsewhere, the latest change wins and the answer says so.
 */
@Service
public class SyncService {

    private static final Logger log = LoggerFactory.getLogger(SyncService.class);
    private static final Duration KEEP_RECEIPTS = Duration.ofDays(180);

    private final SyncReceiptRepository receipts;
    private final TransactionRepository transactions;
    private final TransactionService service;
    private final Validator validator;
    private final AppClock clock;
    private final TransactionTemplate tx;

    public SyncService(SyncReceiptRepository receipts, TransactionRepository transactions, TransactionService service,
                       Validator validator, AppClock clock, PlatformTransactionManager txManager) {
        this.receipts = receipts;
        this.transactions = transactions;
        this.service = service;
        this.validator = validator;
        this.clock = clock;
        this.tx = new TransactionTemplate(txManager);
    }

    public enum Kind { CREATE, UPDATE, DELETE }

    public enum Outcome {
        APPLIED,
        /** Applied, and it replaced a change made elsewhere in the meantime. */
        REPLACED_NEWER,
        /** Not applied: the transaction was changed elsewhere after this change. */
        KEPT_SERVER,
        /** Not applied: the transaction was deleted elsewhere. */
        GONE,
        /** Not applied: the data is not valid (any more). Can be corrected and sent again. */
        REJECTED
    }

    /**
     * The nested transaction is checked per change, not with the request: one bad entry must not block the rest.
     *
     * @param changedAt when the user made the change, on the device's clock
     * @param baseAt    when the device last loaded the transaction it changed
     */
    public record Change(@NotNull UUID clientId, @NotNull Kind kind, UUID transactionId, @NotNull Instant changedAt,
                         Instant baseAt, TransactionRequest transaction) {
    }

    /** @param sentAt the device's clock now, used to correct a clock that is wrong */
    public record SyncRequest(@NotNull Instant sentAt,
                              @NotNull @Size(min = 1, max = 100) List<@NotNull @Valid Change> changes) {
    }

    public record Result(UUID clientId, Outcome outcome, UUID transactionId, String message) {
    }

    /** Each change has its own database transaction: one that fails does not undo the others. */
    public List<Result> apply(UUID userId, SyncRequest req) {
        Duration offset = Duration.between(req.sentAt(), clock.now());
        return req.changes().stream().map(c -> {
            try {
                return tx.execute(t -> applyOnce(userId, c, offset));
            } catch (ApiException ex) {
                return new Result(c.clientId(), Outcome.REJECTED, c.transactionId(), ex.getMessage());
            }
        }).toList();
    }

    /** Normal "add" with a client id: a retry after a lost answer returns the first result instead of a copy. */
    @Transactional
    public TransactionDto createOnce(UUID userId, UUID clientId, TransactionRequest req) {
        if (receipts.claim(userId, clientId) == 0) {
            SyncReceipt done = receipt(userId, clientId);
            if (done.getTransactionId() == null
                    || transactions.findByIdAndUserId(done.getTransactionId(), userId).isEmpty()) {
                throw new ConflictException("ALREADY_PROCESSED", "This entry was already saved and deleted later.");
            }
            return service.find(userId, done.getTransactionId());
        }
        TransactionDto dto = service.create(userId, req);
        finish(userId, clientId, Outcome.APPLIED, dto.id());
        return dto;
    }

    private Result applyOnce(UUID userId, Change c, Duration offset) {
        if (receipts.claim(userId, c.clientId()) == 0) {
            SyncReceipt done = receipt(userId, c.clientId());
            return new Result(c.clientId(), done.getOutcome(), done.getTransactionId(), null);
        }
        Result r = switch (c.kind()) {
            case CREATE -> new Result(c.clientId(), Outcome.APPLIED, service.create(userId, valid(c)).id(), null);
            case UPDATE, DELETE -> change(userId, c, offset);
        };
        finish(userId, c.clientId(), r.outcome(), r.transactionId());
        return r;
    }

    private Result change(UUID userId, Change c, Duration offset) {
        if (c.transactionId() == null) {
            throw new BadRequestException("Choose the transaction to change");
        }
        Optional<Transaction> current = transactions.findByIdAndUserId(c.transactionId(), userId);
        if (current.isEmpty()) {
            return new Result(c.clientId(), c.kind() == Kind.DELETE ? Outcome.APPLIED : Outcome.GONE, c.transactionId(), null);
        }
        Outcome outcome = resolve(current.get().getUpdatedAt(), c.changedAt().plus(offset),
                c.baseAt() == null ? null : c.baseAt().plus(offset));
        if (outcome != Outcome.KEPT_SERVER) {
            if (c.kind() == Kind.DELETE) {
                service.delete(userId, c.transactionId());
            } else {
                service.update(userId, c.transactionId(), valid(c));
            }
        }
        return new Result(c.clientId(), outcome, c.transactionId(), null);
    }

    /** Last write wins. {@code base} is the version the user was looking at when they made the change. */
    static Outcome resolve(Instant serverUpdated, Instant changed, Instant base) {
        if (serverUpdated.isAfter(changed)) {
            return Outcome.KEPT_SERVER;
        }
        return base != null && serverUpdated.isAfter(base) ? Outcome.REPLACED_NEWER : Outcome.APPLIED;
    }

    private TransactionRequest valid(Change c) {
        if (c.transaction() == null) {
            throw new BadRequestException("The entry has no data");
        }
        var problems = validator.validate(c.transaction());
        if (!problems.isEmpty()) {
            throw new BadRequestException(problems.stream().map(SyncService::text).sorted().collect(Collectors.joining(", ")));
        }
        return c.transaction();
    }

    private static String text(ConstraintViolation<?> v) {
        return v.getPropertyPath() + " " + v.getMessage();
    }

    private SyncReceipt receipt(UUID userId, UUID clientId) {
        return receipts.findByUserIdAndClientId(userId, clientId).orElseThrow();
    }

    private void finish(UUID userId, UUID clientId, Outcome outcome, UUID transactionId) {
        SyncReceipt r = receipt(userId, clientId);
        r.setOutcome(outcome);
        r.setTransactionId(transactionId);
    }

    @Scheduled(cron = "${dayora.jobs.sync-cleanup:0 30 3 * * *}", zone = "${dayora.timezone:Asia/Colombo}")
    @Transactional
    public void cleanUp() {
        int n = receipts.deleteOlderThan(clock.now().minus(KEEP_RECEIPTS));
        if (n > 0) {
            log.info("Removed {} old sync receipts", n);
        }
    }
}
