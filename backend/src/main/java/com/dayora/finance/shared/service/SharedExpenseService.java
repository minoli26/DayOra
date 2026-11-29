package com.dayora.finance.shared.service;

import com.dayora.auth.UserDirectory;
import com.dayora.auth.UserDirectory.UserSummary;
import com.dayora.common.domain.Money;
import com.dayora.common.exception.BadRequestException;
import com.dayora.common.exception.ConflictException;
import com.dayora.common.exception.NotFoundException;
import com.dayora.common.time.AppClock;
import com.dayora.finance.shared.domain.ExpenseGroup;
import com.dayora.finance.shared.domain.GroupMember;
import com.dayora.finance.shared.domain.Settlement;
import com.dayora.finance.shared.domain.SharedExpense;
import com.dayora.finance.shared.domain.SharedExpenseShare;
import com.dayora.finance.shared.dto.SharedDtos.CreateGroupRequest;
import com.dayora.finance.shared.dto.SharedDtos.DebtDto;
import com.dayora.finance.shared.dto.SharedDtos.GroupDetailDto;
import com.dayora.finance.shared.dto.SharedDtos.GroupSummaryDto;
import com.dayora.finance.shared.dto.SharedDtos.InviteDto;
import com.dayora.finance.shared.dto.SharedDtos.MemberDto;
import com.dayora.finance.shared.dto.SharedDtos.SettleRequest;
import com.dayora.finance.shared.dto.SharedDtos.SettlementDto;
import com.dayora.finance.shared.dto.SharedDtos.ShareDto;
import com.dayora.finance.shared.dto.SharedDtos.ShareInput;
import com.dayora.finance.shared.dto.SharedDtos.SharedExpenseDto;
import com.dayora.finance.shared.dto.SharedDtos.SharedExpenseRequest;
import com.dayora.finance.shared.repository.ExpenseGroupRepository;
import com.dayora.finance.shared.repository.GroupMemberRepository;
import com.dayora.finance.shared.repository.SettlementRepository;
import com.dayora.finance.shared.repository.SharedExpenseRepository;
import com.dayora.finance.shared.repository.SharedExpenseShareRepository;
import com.dayora.finance.transaction.domain.Transaction;
import com.dayora.finance.transaction.dto.TransactionDtos.TransactionRequest;
import com.dayora.finance.transaction.service.TransactionService;
import com.dayora.notification.Notification;
import com.dayora.notification.NotificationService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** Roommate groups, split bills, balances and settle-up (E06-01 .. E06-03). */
@Service
public class SharedExpenseService {

    private final ExpenseGroupRepository groups;
    private final GroupMemberRepository members;
    private final SharedExpenseRepository expenses;
    private final SharedExpenseShareRepository shares;
    private final SettlementRepository settlements;
    private final UserDirectory users;
    private final TransactionService transactions;
    private final NotificationService notifications;
    private final AppClock clock;

    public SharedExpenseService(ExpenseGroupRepository groups, GroupMemberRepository members,
                                SharedExpenseRepository expenses, SharedExpenseShareRepository shares,
                                SettlementRepository settlements, UserDirectory users,
                                TransactionService transactions, NotificationService notifications, AppClock clock) {
        this.groups = groups;
        this.members = members;
        this.expenses = expenses;
        this.shares = shares;
        this.settlements = settlements;
        this.users = users;
        this.transactions = transactions;
        this.notifications = notifications;
        this.clock = clock;
    }

    // ---------- groups and invitations (E06-01) ----------

    @Transactional
    public GroupDetailDto createGroup(UUID userId, CreateGroupRequest req) {
        ExpenseGroup g = new ExpenseGroup();
        g.setName(req.name().trim());
        g.setCreatedBy(userId);
        groups.save(g);
        UserSummary me = users.summaries(List.of(userId)).get(userId);
        GroupMember owner = new GroupMember();
        owner.setGroupId(g.getId());
        owner.setUserId(userId);
        owner.setInvitedEmail(me.email());
        owner.setStatus(GroupMember.Status.ACTIVE);
        owner.setJoinedAt(clock.now());
        members.save(owner);
        if (req.inviteEmails() != null) {
            for (String email : new HashSet<>(req.inviteEmails())) {
                if (!email.equalsIgnoreCase(me.email())) {
                    inviteInternal(userId, g, email);
                }
            }
        }
        return detail(userId, g.getId());
    }

    @Transactional
    public MemberDto invite(UUID userId, UUID groupId, String email) {
        ExpenseGroup g = requireActiveGroup(userId, groupId);
        GroupMember m = inviteInternal(userId, g, email);
        return new MemberDto(m.getId(), m.getUserId(), null, m.getInvitedEmail(), m.getStatus(), Money.ZERO);
    }

    @Transactional(readOnly = true)
    public List<InviteDto> myInvites(UUID userId) {
        UserSummary me = users.summaries(List.of(userId)).get(userId);
        List<GroupMember> pending = members.pendingInvites(userId, me.email());
        Map<UUID, UserSummary> inviters = users.summaries(pending.stream().map(GroupMember::getInvitedBy)
                .filter(java.util.Objects::nonNull).toList());
        return pending.stream().map(m -> {
            ExpenseGroup g = groups.findById(m.getGroupId()).orElseThrow();
            UserSummary by = m.getInvitedBy() == null ? null : inviters.get(m.getInvitedBy());
            return new InviteDto(m.getId(), g.getId(), g.getName(), by == null ? null : by.name());
        }).toList();
    }

    /** The invitee must accept before joining. */
    @Transactional
    public GroupDetailDto respond(UUID userId, UUID memberId, boolean accept) {
        UserSummary me = users.summaries(List.of(userId)).get(userId);
        GroupMember m = members.findById(memberId)
                .filter(x -> x.getStatus() == GroupMember.Status.INVITED)
                .filter(x -> userId.equals(x.getUserId()) || me.email().equalsIgnoreCase(x.getInvitedEmail()))
                .orElseThrow(() -> new NotFoundException("Invitation"));
        m.setUserId(userId);
        if (accept) {
            m.setStatus(GroupMember.Status.ACTIVE);
            m.setJoinedAt(clock.now());
            return detail(userId, m.getGroupId());
        }
        m.setStatus(GroupMember.Status.DECLINED);
        return null;
    }

    /** Members can leave once their balance is settled. */
    @Transactional
    public void leave(UUID userId, UUID groupId) {
        requireActiveGroup(userId, groupId);
        BigDecimal balance = netBalances(groupId).getOrDefault(userId, BigDecimal.ZERO);
        if (balance.abs().compareTo(new BigDecimal("0.01")) >= 0) {
            throw new ConflictException("BALANCE_NOT_SETTLED",
                    "Settle your balance of " + Money.rs(balance.abs()) + " before leaving the group");
        }
        GroupMember m = members.findByGroupIdAndUserId(groupId, userId).orElseThrow();
        m.setStatus(GroupMember.Status.LEFT);
    }

    @Transactional(readOnly = true)
    public List<GroupSummaryDto> myGroups(UUID userId) {
        return members.findByUserIdAndStatus(userId, GroupMember.Status.ACTIVE).stream().map(m -> {
            ExpenseGroup g = groups.findById(m.getGroupId()).orElseThrow();
            int count = (int) members.findByGroupIdOrderByCreatedAtAsc(g.getId()).stream()
                    .filter(x -> x.getStatus() == GroupMember.Status.ACTIVE).count();
            return new GroupSummaryDto(g.getId(), g.getName(), count,
                    Money.of(netBalances(g.getId()).getOrDefault(userId, BigDecimal.ZERO)));
        }).toList();
    }

    @Transactional(readOnly = true)
    public GroupDetailDto detail(UUID userId, UUID groupId) {
        ExpenseGroup g = requireActiveGroup(userId, groupId);
        List<GroupMember> all = members.findByGroupIdOrderByCreatedAtAsc(groupId);
        List<SharedExpense> exp = expenses.findByGroupIdOrderByExpenseDateDescCreatedAtDesc(groupId);
        List<SharedExpenseShare> sh = exp.isEmpty() ? List.of()
                : shares.findBySharedExpenseIdIn(exp.stream().map(SharedExpense::getId).toList());
        List<Settlement> st = settlements.findByGroupIdOrderBySettledOnDescCreatedAtDesc(groupId);
        Map<UUID, BigDecimal> net = netBalances(exp, sh, st);

        Set<UUID> ids = new HashSet<>();
        all.stream().map(GroupMember::getUserId).filter(java.util.Objects::nonNull).forEach(ids::add);
        exp.forEach(e -> ids.add(e.getPaidBy()));
        sh.forEach(s -> ids.add(s.getUserId()));
        Map<UUID, UserSummary> names = users.summaries(ids);

        List<MemberDto> memberDtos = all.stream()
                .filter(m -> m.getStatus() != GroupMember.Status.DECLINED)
                .map(m -> new MemberDto(m.getId(), m.getUserId(), name(names, m.getUserId()), m.getInvitedEmail(),
                        m.getStatus(), Money.of(m.getUserId() == null ? BigDecimal.ZERO
                        : net.getOrDefault(m.getUserId(), BigDecimal.ZERO))))
                .toList();
        Map<UUID, List<SharedExpenseShare>> byExpense = sh.stream()
                .collect(Collectors.groupingBy(SharedExpenseShare::getSharedExpenseId));
        List<SharedExpenseDto> expenseDtos = exp.stream().map(e -> new SharedExpenseDto(e.getId(),
                e.getDescription(), e.getAmount(), e.getExpenseDate(), e.getPaidBy(), name(names, e.getPaidBy()),
                e.getSplitType(), byExpense.getOrDefault(e.getId(), List.of()).stream()
                .map(s -> new ShareDto(s.getId(), s.getUserId(), name(names, s.getUserId()), s.getShareAmount(),
                        s.getPercent(), s.getTransactionId() != null)).toList(), e.getCreatedAt())).toList();
        List<SettlementDto> settlementDtos = st.stream().map(s -> new SettlementDto(s.getId(), s.getFromUser(),
                name(names, s.getFromUser()), s.getToUser(), name(names, s.getToUser()), s.getAmount(),
                s.getSettledOn(), s.getNote())).toList();
        List<DebtDto> debts = SplitMath.simplify(net).stream().map(d -> new DebtDto(d.from(), name(names, d.from()),
                d.to(), name(names, d.to()), d.amount())).toList();
        return new GroupDetailDto(g.getId(), g.getName(), g.getCreatedBy(),
                Money.of(net.getOrDefault(userId, BigDecimal.ZERO)), memberDtos, expenseDtos, settlementDtos, debts);
    }

    // ---------- split an expense (E06-02) ----------

    @Transactional
    public GroupDetailDto addExpense(UUID userId, UUID groupId, SharedExpenseRequest req) {
        requireActiveGroup(userId, groupId);
        Set<UUID> active = activeUserIds(groupId);
        UUID paidBy = req.paidBy() == null ? userId : req.paidBy();
        if (!active.contains(paidBy)) {
            throw new BadRequestException("NOT_A_MEMBER", "The payer must be a member of the group");
        }
        BigDecimal total = Money.of(req.amount());
        Map<UUID, BigDecimal> split;
        Map<UUID, BigDecimal> percents = new HashMap<>();
        switch (req.splitType()) {
            case EQUAL -> {
                List<UUID> participants = req.participants() == null || req.participants().isEmpty()
                        ? new ArrayList<>(active) : new ArrayList<>(new java.util.LinkedHashSet<>(req.participants()));
                participants.sort(java.util.Comparator.comparing(UUID::toString));
                split = SplitMath.equal(total, participants);
            }
            case AMOUNT -> split = SplitMath.byAmount(total, shareMap(req.shares(), ShareInput::amount));
            case PERCENT -> {
                percents = shareMap(req.shares(), ShareInput::percent);
                split = SplitMath.byPercent(total, percents);
            }
            default -> throw new IllegalStateException();
        }
        for (UUID u : split.keySet()) {
            if (!active.contains(u)) {
                throw new BadRequestException("NOT_A_MEMBER", "Everyone in the split must be a group member");
            }
        }

        SharedExpense e = new SharedExpense();
        e.setGroupId(groupId);
        e.setPaidBy(paidBy);
        e.setDescription(req.description().trim());
        e.setAmount(total);
        e.setExpenseDate(req.date() == null ? clock.today() : req.date());
        e.setSplitType(req.splitType());
        e.setCreatedBy(userId);
        expenses.save(e);
        for (var entry : split.entrySet()) {
            SharedExpenseShare s = new SharedExpenseShare();
            s.setSharedExpenseId(e.getId());
            s.setUserId(entry.getKey());
            s.setShareAmount(entry.getValue());
            s.setPercent(percents.get(entry.getKey()));
            shares.save(s);
            if (entry.getKey().equals(userId) && req.categoryId() != null && entry.getValue().signum() > 0) {
                recordAsExpense(userId, e, s, req.categoryId(), req.walletId());
            }
        }
        return detail(userId, groupId);
    }

    /** Records the current user's share of a shared bill as their own expense (once). */
    @Transactional
    public GroupDetailDto recordMyShare(UUID userId, UUID groupId, UUID expenseId, UUID categoryId, UUID walletId) {
        requireActiveGroup(userId, groupId);
        SharedExpense e = expenses.findByIdAndGroupId(expenseId, groupId)
                .orElseThrow(() -> new NotFoundException("Shared expense"));
        SharedExpenseShare s = shares.findBySharedExpenseIdAndUserId(e.getId(), userId)
                .orElseThrow(() -> new BadRequestException("NOT_IN_SPLIT", "You are not part of this split"));
        if (s.getTransactionId() != null) {
            throw new ConflictException("ALREADY_RECORDED", "Your share is already in your expenses");
        }
        recordAsExpense(userId, e, s, categoryId, walletId);
        return detail(userId, groupId);
    }

    // ---------- settle up (E06-03) ----------

    @Transactional
    public GroupDetailDto settle(UUID userId, UUID groupId, SettleRequest req) {
        requireActiveGroup(userId, groupId);
        UUID from = req.fromUserId() == null ? userId : req.fromUserId();
        Set<UUID> active = activeUserIds(groupId);
        if (!active.contains(from) || !active.contains(req.toUserId())) {
            throw new BadRequestException("NOT_A_MEMBER", "Both people must be group members");
        }
        if (from.equals(req.toUserId())) {
            throw new BadRequestException("INVALID_SETTLEMENT", "Choose two different people");
        }
        if (!userId.equals(from) && !userId.equals(req.toUserId())) {
            throw new BadRequestException("INVALID_SETTLEMENT", "You can only record payments you made or received");
        }
        Settlement s = new Settlement();
        s.setGroupId(groupId);
        s.setFromUser(from);
        s.setToUser(req.toUserId());
        s.setAmount(Money.of(req.amount()));
        s.setSettledOn(req.date() == null ? clock.today() : req.date());
        s.setNote(req.note());
        s.setCreatedBy(userId);
        settlements.save(s);
        return detail(userId, groupId);
    }

    // ---------- helpers ----------

    private GroupMember inviteInternal(UUID inviterId, ExpenseGroup g, String rawEmail) {
        String email = rawEmail.trim().toLowerCase(Locale.ROOT);
        var existing = members.findByGroupIdAndInvitedEmail(g.getId(), email);
        GroupMember m;
        if (existing.isPresent()) {
            m = existing.get();
            if (m.getStatus() == GroupMember.Status.ACTIVE || m.getStatus() == GroupMember.Status.INVITED) {
                throw new ConflictException("ALREADY_INVITED", email + " is already in or invited to this group");
            }
            m.setStatus(GroupMember.Status.INVITED);
            m.setInvitedBy(inviterId);
        } else {
            m = new GroupMember();
            m.setGroupId(g.getId());
            m.setInvitedEmail(email);
            m.setStatus(GroupMember.Status.INVITED);
            m.setInvitedBy(inviterId);
        }
        users.findByEmail(email).ifPresent(u -> {
            m.setUserId(u.id());
            notifications.notify(u.id(), "GROUP_INVITE", Notification.Severity.INFO, "Group invitation",
                    "You were invited to join \"" + g.getName() + "\" to share expenses.", "/groups");
        });
        return members.save(m);
    }

    private void recordAsExpense(UUID userId, SharedExpense e, SharedExpenseShare s, UUID categoryId,
                                 UUID walletId) {
        var tx = transactions.create(userId, new TransactionRequest(Transaction.Type.EXPENSE, s.getShareAmount(),
                walletId, null, categoryId, Transaction.PaymentMethod.CASH, null,
                e.getExpenseDate().equals(clock.today()) ? clock.now()
                        : clock.startOfDay(e.getExpenseDate()).plusSeconds(12 * 3600),
                "[Shared] " + e.getDescription(), null));
        s.setTransactionId(tx.id());
    }

    private ExpenseGroup requireActiveGroup(UUID userId, UUID groupId) {
        members.findByGroupIdAndUserId(groupId, userId)
                .filter(m -> m.getStatus() == GroupMember.Status.ACTIVE)
                .orElseThrow(() -> new NotFoundException("Group"));
        return groups.findById(groupId).orElseThrow(() -> new NotFoundException("Group"));
    }

    private Set<UUID> activeUserIds(UUID groupId) {
        return members.findByGroupIdOrderByCreatedAtAsc(groupId).stream()
                .filter(m -> m.getStatus() == GroupMember.Status.ACTIVE)
                .map(GroupMember::getUserId)
                .collect(Collectors.toCollection(java.util.LinkedHashSet::new));
    }

    private Map<UUID, BigDecimal> netBalances(UUID groupId) {
        List<SharedExpense> exp = expenses.findByGroupIdOrderByExpenseDateDescCreatedAtDesc(groupId);
        List<SharedExpenseShare> sh = exp.isEmpty() ? List.of()
                : shares.findBySharedExpenseIdIn(exp.stream().map(SharedExpense::getId).toList());
        return netBalances(exp, sh, settlements.findByGroupIdOrderBySettledOnDescCreatedAtDesc(groupId));
    }

    /** Positive = others owe this person; negative = this person owes others. */
    static Map<UUID, BigDecimal> netBalances(List<SharedExpense> exp, List<SharedExpenseShare> sh,
                                             List<Settlement> st) {
        Map<UUID, BigDecimal> net = new LinkedHashMap<>();
        exp.forEach(e -> net.merge(e.getPaidBy(), e.getAmount(), BigDecimal::add));
        sh.forEach(s -> net.merge(s.getUserId(), s.getShareAmount().negate(), BigDecimal::add));
        st.forEach(s -> {
            net.merge(s.getFromUser(), s.getAmount(), BigDecimal::add);
            net.merge(s.getToUser(), s.getAmount().negate(), BigDecimal::add);
        });
        return net;
    }

    private static Map<UUID, BigDecimal> shareMap(List<ShareInput> inputs,
                                                  java.util.function.Function<ShareInput, BigDecimal> value) {
        if (inputs == null || inputs.isEmpty()) {
            throw new BadRequestException("SHARES_REQUIRED", "Enter each person's share");
        }
        Map<UUID, BigDecimal> map = new LinkedHashMap<>();
        for (ShareInput i : inputs) {
            BigDecimal v = value.apply(i);
            if (v == null || v.signum() < 0) {
                throw new BadRequestException("SHARES_REQUIRED", "Enter a value for every person");
            }
            map.merge(i.userId(), v, BigDecimal::add);
        }
        return map;
    }

    private static String name(Map<UUID, UserSummary> names, UUID id) {
        UserSummary s = id == null ? null : names.get(id);
        return s == null ? null : s.name();
    }
}
