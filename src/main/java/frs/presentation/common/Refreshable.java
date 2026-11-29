package frs.presentation.common;

/** Implemented by a dashboard tab that should reload its data when it becomes visible, not eagerly. */
public interface Refreshable {
    void refresh();
}
