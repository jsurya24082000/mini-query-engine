package com.queryengine.coordinator;

import java.io.Serializable;
import java.util.UUID;

/**
 * Represents information about a registered worker node.
 */
public class WorkerInfo implements Serializable {
    
    private static final long serialVersionUID = 1L;
    
    public enum Status {
        ACTIVE,
        BUSY,
        DEAD
    }
    
    private final String workerId;
    private final String host;
    private final int port;
    
    private Status status;
    private long lastHeartbeat;
    private int activeTasks;
    private int completedTasks;
    private int failedTasks;
    
    public WorkerInfo(String host, int port) {
        this.workerId = UUID.randomUUID().toString();
        this.host = host;
        this.port = port;
        this.status = Status.ACTIVE;
        this.lastHeartbeat = System.currentTimeMillis();
        this.activeTasks = 0;
        this.completedTasks = 0;
        this.failedTasks = 0;
    }
    
    public String getWorkerId() {
        return workerId;
    }
    
    public String getHost() {
        return host;
    }
    
    public int getPort() {
        return port;
    }
    
    public Status getStatus() {
        return status;
    }
    
    public void setStatus(Status status) {
        this.status = status;
    }
    
    public long getLastHeartbeat() {
        return lastHeartbeat;
    }
    
    public void updateHeartbeat() {
        this.lastHeartbeat = System.currentTimeMillis();
    }
    
    public int getActiveTasks() {
        return activeTasks;
    }
    
    public void incrementActiveTasks() {
        this.activeTasks++;
    }
    
    public void decrementActiveTasks() {
        if (this.activeTasks > 0) {
            this.activeTasks--;
        }
    }
    
    public int getCompletedTasks() {
        return completedTasks;
    }
    
    public void incrementCompletedTasks() {
        this.completedTasks++;
    }
    
    public int getFailedTasks() {
        return failedTasks;
    }
    
    public void incrementFailedTasks() {
        this.failedTasks++;
    }
    
    public boolean isAlive(long heartbeatTimeoutMs) {
        return System.currentTimeMillis() - lastHeartbeat < heartbeatTimeoutMs;
    }
    
    public String getAddress() {
        return host + ":" + port;
    }
    
    @Override
    public String toString() {
        return String.format("Worker[%s, %s:%d, status=%s, tasks=%d]",
            workerId.substring(0, 8), host, port, status, activeTasks);
    }
}
