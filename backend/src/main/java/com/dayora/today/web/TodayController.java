package com.dayora.today.web;

import com.dayora.common.security.CurrentUser;
import com.dayora.today.service.TodayService;
import com.dayora.today.service.TodayService.CompleteRequest;
import com.dayora.today.service.TodayService.PinRequest;
import com.dayora.today.service.TodayService.PriorityDto;
import com.dayora.today.service.TodayService.TodayDto;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/today")
@Tag(name = "Today dashboard")
public class TodayController {

    private final TodayService today;

    public TodayController(TodayService today) {
        this.today = today;
    }

    @GetMapping
    public TodayDto get() {
        return today.today(CurrentUser.id());
    }

    @PostMapping("/complete")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void complete(@Valid @RequestBody CompleteRequest req) {
        today.complete(CurrentUser.id(), req);
    }

    @GetMapping("/priorities/candidates")
    public List<PriorityDto> candidates() {
        return today.candidates(CurrentUser.id());
    }

    @PostMapping("/pins")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void pin(@Valid @RequestBody PinRequest req) {
        today.pin(CurrentUser.id(), req);
    }
}
