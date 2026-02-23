package com.queryengine.coordinator;

import com.queryengine.planner.ExecutionStage;

import java.io.Serializable;
import java.util.UUID;

/**
 * Represents a task assigned to a worker.
 * A task is a unit of work derived from an execution stage.
 */
public class Task implements Serializable {
    
    private static final long serialVersionUID = 1L;
    
    public enum Status {
        PENDING,
        ASSIGNED,
        RUNNING,
        COMPLETED,
        FAILED
    }
    
    private final String taskId;
    private final String planId;
    private final ExecutionStage stage;
    private final int partitionId;
    private final String dataPartitionPath;
    
    private Status status;
    private String assignedWorkerId;
    private long assignedTime;
    private long completedTime;
    private String result;
    private String errorMessage;
    private int retryCount;
    
    public Task(String planId, ExecutionStage stage, int partitionId, String dataPartitionPath) {
        this.taskId = UUID.randomUUID().toString();
        this.planId = planId;
        this.stage = stage;
        this.partitionId = partitionId;
        this.dataPartitionPath = dataPartitionPath;
        this.status = Status.PENDING;
        this.retryCount = 0;
    }
    
    public String getTaskId() {
        return taskId;
    }
    
    public String getPlanId() {
        return planId;
    }
    
    public ExecutionStage getStage() {
        return stage;
    }
    
    public int getPartitionId() {
        return partitionId;
    }
    
    public String getDataPartitionPath() {
        return dataPartitionPath;
    }
    
    public Status getStatus() {
        return status;
    }
    
    public void setStatus(Status status) {
        this.status = status;
    }
    
    public String getAssignedWorkerId() {
        return assignedWorkerId;
    }
    
    public void assignTo(String workerId) {
        this.assignedWorkerId = workerId;
        this.assignedTime = System.currentTimeMillis();
        this.status = Status.ASSIGNED;
    }
    
    public long getAssignedTime() {
        return assignedTime;
    }
    
    public long getCompletedTime() {
        return completedTime;
    }
    
    public void complete(String result) {
        this.result = result;
        this.completedTime = System.currentTimeMillis();
        this.status = Status.COMPLETED;
    }
    
    public void fail(String errorMessage) {
        this.errorMessage = errorMessage;
        this.status = Status.FAILED;
        this.retryCount++;
    }
    
    public String getResult() {
        return result;
    }
    
    public String getErrorMessage() {
        return errorMessage;
    }
    
    public int getRetryCount() {
        return retryCount;
    }
    
    public void resetForRetry() {
        this.status = Status.PENDING;
        this.assignedWorkerId = null;
        this.assignedTime = 0;
        this.errorMessage = null;
    }
    
    @Override
    public String toString() {
        return String.format("Task[%s, stage=%s, partition=%d, status=%s, worker=%s]",
            taskId.substring(0, 8), stage.getType(), partitionId, status,
            assignedWorkerId != null ? assignedWorkerId.substring(0, 8) : "none");
    }
}
