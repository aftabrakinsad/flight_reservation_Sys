package frs.business.domain;

public class Aircraft {
    private int id;
    private String model;
    private int capacity;

    public Aircraft(int id, String model, int capacity) {
        this.id = id;
        this.model = model;
        this.capacity = capacity;
    }

    public int getId() { return id; }
    public String getModel() { return model; }
    public int getCapacity() { return capacity; }

    @Override
    public String toString() { return model + " (capacity " + capacity + ")"; }
}
