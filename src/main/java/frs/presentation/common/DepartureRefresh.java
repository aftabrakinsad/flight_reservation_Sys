package frs.presentation.common;

import frs.business.domain.Flight;

import javax.swing.JComponent;
import javax.swing.Timer;
import java.awt.event.HierarchyEvent;
import java.time.LocalDateTime;
import java.util.List;

/** Refresh visible flight lists when the next departure passes, without polling SQLite. */
public final class DepartureRefresh {
    private LocalDateTime next;

    public DepartureRefresh(JComponent view, Runnable refresh) {
        Timer timer = new Timer(1000, event -> {
            if (next != null && !next.isAfter(LocalDateTime.now())) refresh.run();
        });
        view.addHierarchyListener(event -> {
            if ((event.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0) {
                if (view.isShowing()) timer.start();
                else timer.stop();
            }
        });
    }

    public void track(List<Flight> flights) {
        next = flights.stream()
                .filter(f -> f.getStatus() == Flight.Status.SCHEDULED)
                .map(Flight::getDepartureDateTime)
                .min(LocalDateTime::compareTo).orElse(null);
    }
}
