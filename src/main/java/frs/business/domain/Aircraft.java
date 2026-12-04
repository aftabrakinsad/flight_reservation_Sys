package frs.business.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class Aircraft {
    private int id;
    private String model;
    private int rows;
    private int seatsPerRow;
    private int firstRows;
    private int businessRows;

    public Aircraft(int id, String model, int rows, int seatsPerRow, int firstRows, int businessRows) {
        this.id = id;
        this.model = model;
        this.rows = rows;
        this.seatsPerRow = seatsPerRow;
        this.firstRows = firstRows;
        this.businessRows = businessRows;
    }

    public int getCapacity() { return rows * seatsPerRow; }

    /** Generates the full seat map on demand; seats are never stored individually. */
    public List<Seat> getSeats() {
        List<Seat> seats = new ArrayList<>();
        for (int row = 1; row <= rows; row++) {
            SeatClass seatClass = classOfRow(row);
            for (int position = 0; position < seatsPerRow; position++) {
                String label = row + String.valueOf((char) ('A' + position));
                seats.add(new Seat(label, seatClass));
            }
        }
        return seats;
    }

    public Optional<Seat> findSeat(String label) {
        return getSeats().stream().filter(s -> s.getLabel().equalsIgnoreCase(label)).findFirst();
    }

    public void requireCompatibleSeat(Reservation reservation) {
        Seat seat = findSeat(reservation.getSeatLabel()).orElseThrow(() ->
                new IllegalStateException("Seat " + reservation.getSeatLabel() + " for reservation "
                        + reservation.getConfirmationCode() + " does not exist on " + model + "."));
        if (seat.getSeatClass() != reservation.getSeatClass()) {
            throw new IllegalStateException("Seat " + seat.getLabel() + " for reservation "
                    + reservation.getConfirmationCode() + " must remain in " + reservation.getSeatClass() + ".");
        }
    }

    private SeatClass classOfRow(int row) {
        if (row <= firstRows) return SeatClass.FIRST;
        if (row <= firstRows + businessRows) return SeatClass.BUSINESS;
        return SeatClass.ECONOMY;
    }

    public int getId() { return id; }
    public String getModel() { return model; }
    public int getRows() { return rows; }
    public int getSeatsPerRow() { return seatsPerRow; }
    public int getFirstRows() { return firstRows; }
    public int getBusinessRows() { return businessRows; }

    @Override
    public String toString() { return model + " (capacity " + getCapacity() + ")"; }
}
