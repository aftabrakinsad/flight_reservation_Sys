package frs.business.domain;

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
    private Integer aircraftId;
    private int totalSeats;
    private int availableSeats;
    private double price;
    private Status status;

    public Flight(int id, String flightNumber, String airline, String origin, String destination,
                  LocalDateTime departureDateTime, LocalDateTime arrivalDateTime, Integer aircraftId,
                  int totalSeats, int availableSeats, double price, Status status) {
        this.id = id;
        this.flightNumber = flightNumber;
        this.airline = airline;
        this.origin = origin;
        this.destination = destination;
        this.departureDateTime = departureDateTime;
        this.arrivalDateTime = arrivalDateTime;
        this.aircraftId = aircraftId;
        this.totalSeats = totalSeats;
        this.availableSeats = availableSeats;
        this.price = price;
        this.status = status;
    }

    public boolean hasAvailability(int seats) {
        return status == Status.SCHEDULED && availableSeats >= seats;
    }

    public int getId() { return id; }
    public String getFlightNumber() { return flightNumber; }
    public String getAirline() { return airline; }
    public String getOrigin() { return origin; }
    public String getDestination() { return destination; }
    public LocalDateTime getDepartureDateTime() { return departureDateTime; }
    public LocalDateTime getArrivalDateTime() { return arrivalDateTime; }
    public Integer getAircraftId() { return aircraftId; }
    public int getTotalSeats() { return totalSeats; }
    public int getAvailableSeats() { return availableSeats; }
    public double getPrice() { return price; }
    public Status getStatus() { return status; }

    public void setAvailableSeats(int availableSeats) { this.availableSeats = availableSeats; }
    public void setStatus(Status status) { this.status = status; }
}
