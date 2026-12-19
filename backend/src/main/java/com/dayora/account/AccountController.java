package com.dayora.account;

import com.dayora.common.security.CurrentUser;
import com.dayora.common.time.AppClock;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Account data")
@RestController
@RequestMapping("/api/account")
public class AccountController {

    private final DataExport export;
    private final AccountService accounts;
    private final ObjectMapper json;
    private final AppClock clock;

    public AccountController(DataExport export, AccountService accounts, ObjectMapper json, AppClock clock) {
        this.export = export;
        this.accounts = accounts;
        this.json = json;
        this.clock = clock;
    }

    public enum Format { JSON, CSV }

    public record DeleteRequest(@NotBlank @Size(max = 100) String password) {
    }

    @GetMapping("/export")
    public ResponseEntity<byte[]> export(@RequestParam(defaultValue = "JSON") Format format) throws JsonProcessingException {
        ObjectNode data = export.collect(CurrentUser.id());
        boolean csv = format == Format.CSV;
        byte[] body = csv ? export.csvZip(data) : json.writerWithDefaultPrettyPrinter().writeValueAsBytes(data);
        return ResponseEntity.ok()
                .contentType(csv ? MediaType.parseMediaType("application/zip") : MediaType.APPLICATION_JSON)
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"dayora-data-" + clock.today() + (csv ? ".zip\"" : ".json\""))
                .body(body);
    }

    /** POST instead of DELETE, because the password belongs in a body and DELETE bodies are dropped by some proxies. */
    @PostMapping("/delete")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@Valid @RequestBody DeleteRequest req, HttpServletRequest http) {
        accounts.delete(CurrentUser.id(), req.password(), http.getRemoteAddr());
    }
}
