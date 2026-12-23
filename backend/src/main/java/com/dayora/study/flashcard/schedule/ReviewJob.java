package com.dayora.study.flashcard.schedule;

import com.dayora.auth.UserDirectory;
import com.dayora.common.exception.ApiException;
import com.dayora.study.flashcard.service.FlashcardService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * E13-04 every morning, students with at least {@code min-due} cards due get a review session in their first free
 * slot, unless one is already planned. Turn off with {@code DAYORA_FLASHCARD_AUTO_REVIEW=false}.
 */
@Component
public class ReviewJob {

    private static final Logger log = LoggerFactory.getLogger(ReviewJob.class);

    private final UserDirectory users;
    private final FlashcardService flashcards;
    private final ReviewPlanner planner;
    private final boolean enabled;
    private final int minDue;

    public ReviewJob(UserDirectory users, FlashcardService flashcards, ReviewPlanner planner,
                     @Value("${dayora.flashcards.auto-review:${DAYORA_FLASHCARD_AUTO_REVIEW:true}}") boolean enabled,
                     @Value("${dayora.flashcards.auto-review-min-due:5}") int minDue) {
        this.users = users;
        this.flashcards = flashcards;
        this.planner = planner;
        this.enabled = enabled;
        this.minDue = minDue;
    }

    @Scheduled(cron = "${dayora.jobs.flashcard-review:0 30 6 * * *}", zone = "${dayora.timezone:Asia/Colombo}")
    public void run() {
        if (!enabled) {
            return;
        }
        int planned = 0;
        for (UUID userId : users.allUserIds()) {
            if (planOne(userId)) {
                planned++;
            }
        }
        log.info("Flashcard review sessions planned: {}", planned);
    }

    boolean planOne(UUID userId) {
        try {
            if (flashcards.dueCount(userId).due() < minDue || planner.upcoming(userId).isPresent()) {
                return false;
            }
            return planner.plan(userId).created();
        } catch (ApiException e) {
            return false; // no free slot or no module: the Today card still shows the due cards
        } catch (RuntimeException e) {
            log.warn("Planning a review for {} failed: {}", userId, e.getMessage());
            return false;
        }
    }
}
