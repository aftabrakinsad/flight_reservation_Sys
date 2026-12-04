package frs.business.domain;

/** A directed connection the airline operates between two airports, e.g. YYC to YYZ. */
public class Route {
    private final int id;
    private final String origin;      // airport code
    private final String destination; // airport code

    public Route(int id, String origin, String destination) {
        this.id = id;
        this.origin = origin;
        this.destination = destination;
    }

    /** True when a flight between these two airports would use this route. */
    public boolean connects(String originCode, String destinationCode) {
        return origin.equals(originCode) && destination.equals(destinationCode);
    }

    public int getId() { return id; }
    public String getOrigin() { return origin; }
    public String getDestination() { return destination; }

    @Override
    public String toString() {
        return origin + " → " + destination;
    }
}
