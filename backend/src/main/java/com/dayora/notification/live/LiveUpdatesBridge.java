package com.dayora.notification.live;

import com.dayora.calendar.event.CalendarChangedEvent;
import com.dayora.finance.transaction.event.TransactionChangedEvent;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/** Turns committed domain events into live updates, so the dashboard refreshes by itself. */
@Component
public class LiveUpdatesBridge {

    private final LiveUpdates live;

    public LiveUpdatesBridge(LiveUpdates live) {
        this.live = live;
    }

    @TransactionalEventListener(fallbackExecution = true)
    public void onTransaction(TransactionChangedEvent e) {
        live.publish(e.userId(), "FINANCE", null);
    }

    @TransactionalEventListener(fallbackExecution = true)
    public void onCalendar(CalendarChangedEvent e) {
        live.publish(e.userId(), "CALENDAR", null);
    }
}
