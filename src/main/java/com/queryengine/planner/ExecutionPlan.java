package com.queryengine.planner;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Represents a DAG-based execution plan for a query.
 * Each stage can be executed independently and results flow to the next stage.
 */
public class ExecutionPlan implements Serializable {
    
    private static final long serialVersionUID = 1L;
    
    private final String planId;
    private final List<ExecutionStage> stages;
    private final String originalQuery;
    
    public ExecutionPlan(String originalQuery) {
        this.planId = UUID.randomUUID().toString();
        this.stages = new ArrayList<>();
        this.originalQuery = originalQuery;
    }
    
    public void addStage(ExecutionStage stage) {
        stages.add(stage);
    }
    
    public String getPlanId() {
        return planId;
    }
    
    public List<ExecutionStage> getStages() {
        return stages;
    }
    
    public String getOriginalQuery() {
        return originalQuery;
    }
    
    public int getStageCount() {
        return stages.size();
    }
    
    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append("ExecutionPlan[").append(planId.substring(0, 8)).append("]\n");
        sb.append("Query: ").append(originalQuery).append("\n");
        sb.append("Stages:\n");
        for (int i = 0; i < stages.size(); i++) {
            sb.append("  ").append(i).append(": ").append(stages.get(i)).append("\n");
        }
        return sb.toString();
    }
}
