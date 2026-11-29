package com.dayora.finance.shared.web;

import com.dayora.common.security.CurrentUser;
import com.dayora.finance.shared.dto.SharedDtos.CreateGroupRequest;
import com.dayora.finance.shared.dto.SharedDtos.GroupDetailDto;
import com.dayora.finance.shared.dto.SharedDtos.GroupSummaryDto;
import com.dayora.finance.shared.dto.SharedDtos.InviteDto;
import com.dayora.finance.shared.dto.SharedDtos.InviteRequest;
import com.dayora.finance.shared.dto.SharedDtos.MemberDto;
import com.dayora.finance.shared.dto.SharedDtos.RecordShareRequest;
import com.dayora.finance.shared.dto.SharedDtos.SettleRequest;
import com.dayora.finance.shared.dto.SharedDtos.SharedExpenseRequest;
import com.dayora.finance.shared.service.SharedExpenseService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@Tag(name = "Shared expenses")
@RestController
@RequestMapping("/api/groups")
public class SharedExpenseController {

    private final SharedExpenseService service;

    public SharedExpenseController(SharedExpenseService service) {
        this.service = service;
    }

    @GetMapping
    public List<GroupSummaryDto> myGroups() {
        return service.myGroups(CurrentUser.id());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public GroupDetailDto create(@Valid @RequestBody CreateGroupRequest req) {
        return service.createGroup(CurrentUser.id(), req);
    }

    @GetMapping("/{id}")
    public GroupDetailDto detail(@PathVariable UUID id) {
        return service.detail(CurrentUser.id(), id);
    }

    @PostMapping("/{id}/invites")
    @ResponseStatus(HttpStatus.CREATED)
    public MemberDto invite(@PathVariable UUID id, @Valid @RequestBody InviteRequest req) {
        return service.invite(CurrentUser.id(), id, req.email());
    }

    @GetMapping("/invites")
    public List<InviteDto> myInvites() {
        return service.myInvites(CurrentUser.id());
    }

    @PostMapping("/invites/{memberId}/accept")
    public GroupDetailDto accept(@PathVariable UUID memberId) {
        return service.respond(CurrentUser.id(), memberId, true);
    }

    @PostMapping("/invites/{memberId}/decline")
    public ResponseEntity<Void> decline(@PathVariable UUID memberId) {
        service.respond(CurrentUser.id(), memberId, false);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/leave")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void leave(@PathVariable UUID id) {
        service.leave(CurrentUser.id(), id);
    }

    @PostMapping("/{id}/expenses")
    @ResponseStatus(HttpStatus.CREATED)
    public GroupDetailDto addExpense(@PathVariable UUID id, @Valid @RequestBody SharedExpenseRequest req) {
        return service.addExpense(CurrentUser.id(), id, req);
    }

    @PostMapping("/{id}/expenses/{expenseId}/record-my-share")
    public GroupDetailDto recordMyShare(@PathVariable UUID id, @PathVariable UUID expenseId,
                                        @Valid @RequestBody RecordShareRequest req) {
        return service.recordMyShare(CurrentUser.id(), id, expenseId, req.categoryId(), req.walletId());
    }

    @PostMapping("/{id}/settlements")
    @ResponseStatus(HttpStatus.CREATED)
    public GroupDetailDto settle(@PathVariable UUID id, @Valid @RequestBody SettleRequest req) {
        return service.settle(CurrentUser.id(), id, req);
    }
}
