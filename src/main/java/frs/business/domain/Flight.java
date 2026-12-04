package frs.business.domain;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class Flight {
    public enum Status { SCHEDULED, CANCELLED, DEPARTED }

    private int id;
    private String flightNumber;
    private String airline;
    private String origin;
    private String destination;
    private LocalDateTime departureDateTime;
    private LocalDateTime arrivalDateTime;
    private int aircraftId;
    private double price;
    private Status status;
    /** Populated by the DAO query (derived from the aircraft layout minus active reservations); never persisted. */
    private int seatsAvailable;

    public Flight(int id, String flightNumber, String airline, String origin, String destination,
                  LocalDateTime departureDateTime, LocalDateTime arrivalDateTime, int aircraftId,
                  double price, Status status, int seatsAvailable) {
        this.id = id;
        this.flightNumber = flightNumber;
        this.airline = airline;
        this.origin = origin;
        this.destination = destination;
        this.departureDateTime = departureDateTime;
        this.arrivalDateTime = arrivalDateTime;
        this.aircraftId = aircraftId;
        this.price = price;
        this.status = status;
        this.seatsAvailable = seatsAvailable;
    }

    public boolean isUpcoming() {
        return status == Status.SCHEDULED && departureDateTime.isAfter(LocalDateTime.now());
    }

    public static void requireValidPrice(double price) {
        if (!Double.isFinite(price) || price <= 0 || price > 999_999.99
                || BigDecimal.valueOf(price).stripTrailingZeros().scale() > 2) {
            throw new IllegalArgumentException("Enter $0.01 to $999,999.99 with at most two decimal places.");
        }
    }

    public boolean hasAnySeatsAvailable() {
        return status == Status.SCHEDULED && seatsAvailable > 0;
    }

    public int getId() { return id; }
    public String getFlightNumber() { return flightNumber; }
    public String getAirline() { return airline; }
    public String getOrigin() { return origin; }
    public String getDestination() { return destination; }
    public LocalDateTime getDepartureDateTime() { return departureDateTime; }
    public LocalDateTime getArrivalDateTime() { return arrivalDateTime; }
    public int getAircraftId() { return aircraftId; }
    public double getPrice() { return price; }
    public Status getStatus() { return status; }
    public int getSeatsAvailable() { return seatsAvailable; }

    public void setStatus(Status status) { this.status = status; }
}
