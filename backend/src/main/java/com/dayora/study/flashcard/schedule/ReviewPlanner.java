package com.dayora.study.flashcard.schedule;

import com.dayora.calendar.service.CalendarService;
import com.dayora.calendar.service.FreeSlotFinder.Interval;
import com.dayora.common.exception.BadRequestException;
import com.dayora.common.time.AppClock;
import com.dayora.study.academic.service.AcademicService;
import com.dayora.study.flashcard.service.FlashcardService;
import com.dayora.study.flashcard.service.FlashcardService.DueDeck;
import com.dayora.study.session.domain.StudySession;
import com.dayora.study.session.service.StudyService;
import com.dayora.study.session.service.StudyService.SessionDto;
import com.dayora.study.session.service.StudyService.SessionRequest;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * E13-04 puts a flashcard review session into the first free slot of the calendar (today, or the next two days),
 * long enough for the cards that are due: about 45 seconds a card, at least 10 and at most 45 minutes. The
 * session is an ordinary planned study session, so it shows in the calendar, on Today and in the study log.
 */
@Service
public class ReviewPlanner {

    public static final String TITLE_PREFIX = "Flashcard review";
    static final int SEARCH_DAYS = 2;

    public record Planned(boolean created, int dueCards, int minutes, SessionDto session) {
    }

    private final FlashcardService flashcards;
    private final StudyService study;
    private final CalendarService calendar;
    private final AcademicService academic;
    private final AppClock clock;

    public ReviewPlanner(FlashcardService flashcards, StudyService study, CalendarService calendar,
                         AcademicService academic, AppClock clock) {
        this.flashcards = flashcards;
        this.study = study;
        this.calendar = calendar;
        this.academic = academic;
        this.clock = clock;
    }

    static int minutesFor(int dueCards) {
        return Math.max(10, Math.min(45, (int) Math.ceil(dueCards * 0.75 / 5.0) * 5));
    }

    /** A review session already planned from today on and not done yet. */
    public Optional<SessionDto> upcoming(UUID userId) {
        LocalDate today = clock.today();
        return study.sessions(userId, today, today.plusDays(SEARCH_DAYS)).stream()
                .filter(s -> s.title() != null && s.title().startsWith(TITLE_PREFIX))
                .filter(s -> s.status() == StudySession.Status.PLANNED && s.plannedEnd().isAfter(clock.now()))
                .findFirst();
    }

    public Planned plan(UUID userId) {
        List<DueDeck> due = flashcards.dueDecks(userId);
        int cards = due.stream().mapToInt(DueDeck::due).sum();
        if (cards == 0) {
            throw new BadRequestException("NOTHING_DUE", "No flashcards are due. Nothing to plan.");
        }
        Optional<SessionDto> existing = upcoming(userId);
        if (existing.isPresent()) {
            return new Planned(false, cards, existing.get().plannedMinutes(), existing.get());
        }
        UUID moduleId = due.stream().map(DueDeck::moduleId).filter(java.util.Objects::nonNull).findFirst()
                .or(() -> academic.moduleRefs(userId).keySet().stream().findFirst())
                .orElseThrow(() -> new BadRequestException("NO_MODULE", "Add a module first, so the review can be "
                        + "planned as a study session."));
        int minutes = minutesFor(cards);
        LocalDate today = clock.today();
        Interval slot = calendar.freeIntervals(userId, today, today.plusDays(SEARCH_DAYS), Duration.ofMinutes(minutes),
                        Duration.ofMinutes(10)).stream()
                .filter(i -> i.start().isAfter(clock.now().minusSeconds(60)))
                .findFirst()
                .orElseThrow(() -> new BadRequestException("NO_FREE_SLOT", "There is no free " + minutes
                        + "-minute slot in the next " + (SEARCH_DAYS + 1) + " days."));
        Instant start = roundUp(slot.start());
        if (start.plus(Duration.ofMinutes(minutes)).isAfter(slot.end())) {
            start = slot.start();
        }
        String decks = String.join(", ", due.stream().limit(4).map(d -> d.name() + " (" + d.due() + ")").toList());
        SessionDto s = study.plan(userId, new SessionRequest(moduleId, null,
                TITLE_PREFIX + " \u00B7 " + cards + (cards == 1 ? " card" : " cards"), start, minutes,
                "Due cards: " + decks));
        return new Planned(true, cards, minutes, s);
    }

    /** Next quarter hour, so sessions start at readable times. */
    static Instant roundUp(Instant t) {
        long q = 15 * 60;
        long s = t.getEpochSecond();
        return Instant.ofEpochSecond(((s + q - 1) / q) * q);
    }
}
