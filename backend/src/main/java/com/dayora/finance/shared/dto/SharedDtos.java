package com.dayora.finance.shared.dto;

import com.dayora.finance.shared.domain.GroupMember;
import com.dayora.finance.shared.domain.SharedExpense;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class SharedDtos {

    private SharedDtos() {
    }

    public record CreateGroupRequest(@NotBlank @Size(max = 80) String name,
                                     List<@Email String> inviteEmails) {
    }

    public record InviteRequest(@NotBlank @Email String email) {
    }

    public record ShareInput(@NotNull UUID userId,
                             @Digits(integer = 12, fraction = 2) BigDecimal amount,
                             @Digits(integer = 3, fraction = 2) BigDecimal percent) {
    }

    /**
     * Add a shared bill. For EQUAL, {@code participants} lists who shares (default: all active members). For AMOUNT
     * and PERCENT, {@code shares} gives each person's value. If {@code categoryId} is set, the creator's own share is
     * recorded as a personal expense in that category.
     */
    public record SharedExpenseRequest(
            @NotBlank @Size(max = 120) String description,
            @NotNull @DecimalMin(value = "0.01") @Digits(integer = 12, fraction = 2) BigDecimal amount,
            UUID paidBy,
            LocalDate date,
            @NotNull SharedExpense.SplitType splitType,
            List<UUID> participants,
            List<@Valid ShareInput> shares,
            UUID categoryId,
            UUID walletId) {
    }

    public record RecordShareRequest(@NotNull UUID categoryId, UUID walletId) {
    }

    public record SettleRequest(
            UUID fromUserId,
            @NotNull UUID toUserId,
            @NotNull @DecimalMin(value = "0.01") @Digits(integer = 12, fraction = 2) BigDecimal amount,
            LocalDate date,
            @Size(max = 200) String note) {
    }

    public record MemberDto(UUID memberId, UUID userId, String name, String email, GroupMember.Status status,
                            BigDecimal balance) {
    }

    public record ShareDto(UUID shareId, UUID userId, String name, BigDecimal amount, BigDecimal percent,
                           boolean recordedAsExpense) {
    }

    public record SharedExpenseDto(UUID id, String description, BigDecimal amount, LocalDate date, UUID paidBy,
                                   String paidByName, SharedExpense.SplitType splitType, List<ShareDto> shares,
                                   Instant createdAt) {
    }

    public record SettlementDto(UUID id, UUID fromUserId, String fromName, UUID toUserId, String toName,
                                BigDecimal amount, LocalDate date, String note) {
    }

    public record DebtDto(UUID fromUserId, String fromName, UUID toUserId, String toName, BigDecimal amount) {
    }

    public record GroupSummaryDto(UUID id, String name, int memberCount, BigDecimal myBalance) {
    }

    public record GroupDetailDto(UUID id, String name, UUID createdBy, BigDecimal myBalance, List<MemberDto> members,
                                 List<SharedExpenseDto> expenses, List<SettlementDto> settlements,
                                 List<DebtDto> simplifiedDebts) {
    }

    public record InviteDto(UUID memberId, UUID groupId, String groupName, String invitedByName) {
    }
}
