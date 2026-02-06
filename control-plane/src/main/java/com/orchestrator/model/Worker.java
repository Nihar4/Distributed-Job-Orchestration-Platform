package com.orchestrator.model;

import java.time.Instant;

/**
 * Worker node representation.
 */
public class Worker {
    
    private String id;
    private String address;
    private int port;
    private WorkerStatus status;
    private ResourceCapacity capacity;
    private ResourceCapacity available;
    private Instant lastHeartbeat;
    private int activeJobs;
    
    public Worker() {
        this.status = WorkerStatus.UNKNOWN;
        this.lastHeartbeat = Instant.now();
    }
    
    public Worker(String id, String address, int port) {
        this();
        this.id = id;
        this.address = address;
        this.port = port;
    }
    
    // Getters and Setters
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    
    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }
    
    public int getPort() { return port; }
    public void setPort(int port) { this.port = port; }
    
    public WorkerStatus getStatus() { return status; }
    public void setStatus(WorkerStatus status) { this.status = status; }
    
    public ResourceCapacity getCapacity() { return capacity; }
    public void setCapacity(ResourceCapacity capacity) { this.capacity = capacity; }
    
    public ResourceCapacity getAvailable() { return available; }
    public void setAvailable(ResourceCapacity available) { this.available = available; }
    
    public Instant getLastHeartbeat() { return lastHeartbeat; }
    public void setLastHeartbeat(Instant lastHeartbeat) { this.lastHeartbeat = lastHeartbeat; }
    
    public int getActiveJobs() { return activeJobs; }
    public void setActiveJobs(int activeJobs) { this.activeJobs = activeJobs; }
    
    public String getFullAddress() {
        return address + ":" + port;
    }
}
