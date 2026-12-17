package com.dayora.finance.smartentry.web;

import com.dayora.common.exception.BadRequestException;
import com.dayora.common.security.CurrentUser;
import com.dayora.finance.smartentry.service.SmartEntryService;
import com.dayora.finance.smartentry.service.SmartEntryService.ConfirmRequest;
import com.dayora.finance.smartentry.service.SmartEntryService.ParseRequest;
import com.dayora.finance.smartentry.service.SmartEntryService.Status;
import com.dayora.finance.smartentry.service.SmartEntryService.Suggestion;
import com.dayora.finance.transaction.dto.TransactionDtos.TransactionDto;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

@Tag(name = "Smart expense entry")
@RestController
@RequestMapping("/api/smart-entry")
public class SmartEntryController {

    private final SmartEntryService service;

    public SmartEntryController(SmartEntryService service) {
        this.service = service;
    }

    @GetMapping("/status")
    public Status status() {
        return service.status(CurrentUser.id());
    }

    /** Reads a typed or spoken sentence. Nothing is saved. */
    @PostMapping("/parse")
    public Suggestion parse(@Valid @RequestBody ParseRequest req) {
        return service.parse(CurrentUser.id(), req);
    }

    /** Reads a receipt photo. Nothing is saved. */
    @PostMapping(value = "/receipt", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Suggestion receipt(@RequestParam("file") MultipartFile file) {
        try {
            return service.receipt(CurrentUser.id(), file.getBytes(), file.getContentType());
        } catch (IOException e) {
            throw new BadRequestException("UPLOAD_FAILED", "Could not read the uploaded file");
        }
    }

    @PostMapping("/confirm")
    @ResponseStatus(HttpStatus.CREATED)
    public TransactionDto confirm(@Valid @RequestBody ConfirmRequest req) {
        return service.confirm(CurrentUser.id(), req);
    }
}
