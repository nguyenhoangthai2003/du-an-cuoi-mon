package library.model;

import java.io.Serializable;

/** STUB của B. */
public class Reader implements Identifiable<String>, Serializable {
    private static final long serialVersionUID = 1L;
    private final String id;
    private String name;
    private ReaderType type;
    private boolean active = true;

    public Reader(String id, String name, ReaderType type) {
        this.id = id;
        this.name = name;
        this.type = type;
    }

    @Override public String getId() { return id; }
    public String getName() { return name; }
    public ReaderType getType() { return type; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
