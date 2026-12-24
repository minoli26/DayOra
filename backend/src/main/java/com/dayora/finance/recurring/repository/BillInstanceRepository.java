package com.dayora.finance.recurring.repository;

import com.dayora.finance.recurring.domain.BillInstance;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import jakarta.persistence.LockModeType;

public interface BillInstanceRepository extends JpaRepository<BillInstance, UUID> {

    Optional<BillInstance> findByUserIdAndTransactionId(UUID userId, UUID transactionId);

    /** The row, locked until the transaction ends, so a double click or a second device waits for the first. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select x from BillInstance x where x.id = :id and x.userId = :userId")
    Optional<BillInstance> lockByIdAndUserId(UUID id, UUID userId);

    List<BillInstance> findByUserIdAndDueDateBetweenOrderByDueDateAsc(UUID userId, LocalDate from, LocalDate to);

    List<BillInstance> findByUserIdAndStatusAndDueDateBeforeOrderByDueDateAsc(UUID userId,
                                                                              BillInstance.Status status,
                                                                              LocalDate before);

    List<BillInstance> findByStatusAndDueDateBetween(BillInstance.Status status, LocalDate from, LocalDate to);

    /** Race-safe generation: returns 1 when a new instance was created. */
    @Modifying
    @Query(value = """
            insert into bill_instances (id, user_id, recurring_id, due_date, amount)
            values (gen_random_uuid(), :userId, :recurringId, :dueDate, :amount)
            on conflict (recurring_id, due_date) do nothing
            """, nativeQuery = true)
    int insertIfAbsent(UUID userId, UUID recurringId, LocalDate dueDate, BigDecimal amount);

    List<BillInstance> findByRecurringIdAndStatusOrderByDueDateAsc(UUID recurringId, BillInstance.Status status);

    @Query("select b.dueDate from BillInstance b where b.recurringId = :recurringId and b.dueDate between :from and :to")
    List<LocalDate> dueDatesBetween(UUID recurringId, LocalDate from, LocalDate to);

    @Modifying
    @Query(value = "delete from bill_reminders where instance_id = :instanceId", nativeQuery = true)
    int forgetReminders(UUID instanceId);

    @Modifying
    @Query(value = """
            insert into bill_reminders (id, instance_id, offset_days) values (gen_random_uuid(), :instanceId, :offset)
            on conflict (instance_id, offset_days) do nothing
            """, nativeQuery = true)
    int recordReminderIfAbsent(UUID instanceId, short offset);
}
