package frs.business.domain;

import java.util.Objects;

public final class Seat {
    private final String label;
    private final SeatClass seatClass;

    public Seat(String label, SeatClass seatClass) {
        this.label = label;
        this.seatClass = seatClass;
    }

    public String getLabel() { return label; }
    public SeatClass getSeatClass() { return seatClass; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Seat)) return false;
        return label.equalsIgnoreCase(((Seat) o).label);
    }

    @Override
    public int hashCode() { return Objects.hash(label.toUpperCase()); }

    @Override
    public String toString() { return label + " (" + seatClass + ")"; }
}
