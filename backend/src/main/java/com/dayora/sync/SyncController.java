package com.dayora.sync;

import com.dayora.common.security.CurrentUser;
import com.dayora.sync.SyncService.Result;
import com.dayora.sync.SyncService.SyncRequest;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Offline sync")
@RestController
@RequestMapping("/api/sync")
public class SyncController {

    private final SyncService sync;

    public SyncController(SyncService sync) {
        this.sync = sync;
    }

    /** Sends queued changes, oldest first. The answer has one result per change, in the same order. */
    @PostMapping("/transactions")
    public List<Result> transactions(@Valid @RequestBody SyncRequest req) {
        return sync.apply(CurrentUser.id(), req);
    }
}
