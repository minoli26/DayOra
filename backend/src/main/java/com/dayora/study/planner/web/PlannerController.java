package com.dayora.study.planner.web;

import com.dayora.common.security.CurrentUser;
import com.dayora.study.planner.service.PlannerService;
import com.dayora.study.planner.service.PlannerService.AcceptRequest;
import com.dayora.study.planner.service.PlannerService.AcceptResult;
import com.dayora.study.planner.service.PlannerService.AddRequest;
import com.dayora.study.planner.service.PlannerService.BlockDto;
import com.dayora.study.planner.service.PlannerService.MoveRequest;
import com.dayora.study.planner.service.PlannerService.PlanView;
import com.dayora.study.planner.service.PlannerService.ReplanResult;
import com.dayora.study.planner.service.PlannerService.SettingsDto;
import com.dayora.study.planner.service.PlannerService.SettingsRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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

import java.util.UUID;

@Tag(name = "Study planner", description = "E24 automatic study scheduler")
@RestController
@RequestMapping("/api/planner")
public class PlannerController {

    private final PlannerService planner;

    public PlannerController(PlannerService planner) {
        this.planner = planner;
    }

    @Operation(summary = "The plan: blocks, items by priority with their deadline risk, busy time")
    @GetMapping
    public PlanView view() {
        return planner.view(CurrentUser.id());
    }

    @Operation(summary = "Make a new proposed plan (accepted blocks stay)")
    @PostMapping("/generate")
    public PlanView generate() {
        planner.generate(CurrentUser.id());
        return planner.view(CurrentUser.id());
    }

    @Operation(summary = "Re-plan now: missed and invalid blocks are replaced, locked blocks stay")
    @PostMapping("/replan")
    public ReplanResult replan() {
        return planner.replan(CurrentUser.id(), "You asked to re-plan");
    }

    @Operation(summary = "Accept proposed blocks (all when no ids are given): they become study sessions")
    @PostMapping("/accept")
    public AcceptResult accept(@RequestBody(required = false) AcceptRequest req) {
        return planner.accept(CurrentUser.id(), req == null ? null : req.ids());
    }

    @Operation(summary = "Add a study block at a time the user picked; it is proposed until accepted")
    @PostMapping("/blocks")
    @ResponseStatus(HttpStatus.CREATED)
    public BlockDto add(@Valid @RequestBody AddRequest req) {
        return planner.add(CurrentUser.id(), req);
    }

    @Operation(summary = "Move a block; moved accepted blocks are locked")
    @PutMapping("/blocks/{id}")
    public BlockDto move(@PathVariable UUID id, @Valid @RequestBody MoveRequest req) {
        return planner.move(CurrentUser.id(), id, req);
    }

    @Operation(summary = "Lock or unlock an accepted block so re-planning does not move it")
    @PutMapping("/blocks/{id}/lock")
    public BlockDto lock(@PathVariable UUID id, @RequestParam boolean locked) {
        return planner.lock(CurrentUser.id(), id, locked);
    }

    @Operation(summary = "Remove a block (and its study session)")
    @DeleteMapping("/blocks/{id}")
    public ResponseEntity<Void> remove(@PathVariable UUID id) {
        planner.remove(CurrentUser.id(), id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/settings")
    public SettingsDto settings() {
        return planner.settings(CurrentUser.id());
    }

    @PutMapping("/settings")
    public SettingsDto saveSettings(@Valid @RequestBody SettingsRequest req) {
        return planner.saveSettings(CurrentUser.id(), req);
    }
}
