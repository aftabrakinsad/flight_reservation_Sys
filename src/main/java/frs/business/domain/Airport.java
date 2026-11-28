package frs.business.domain;

public class Airport {
    private final String code; // 3-letter IATA code, e.g. "YYC"
    private final String city;

    public Airport(String code, String city) {
        this.code = code;
        this.city = city;
    }

    public String getCode() { return code; }
    public String getCity() { return city; }

    /** "City (CODE)", e.g. "Calgary (YYC)" — the display format used everywhere in the UI. */
    @Override
    public String toString() {
        return city + " (" + code + ")";
    }
}
