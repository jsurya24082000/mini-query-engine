package com.queryengine.planner;

import java.io.Serializable;
import java.util.List;
import java.util.UUID;

/**
 * Represents a single stage in the execution plan.
 * Stages are the unit of work distributed to workers.
 */
public class ExecutionStage implements Serializable {
    
    private static final long serialVersionUID = 1L;
    
    public enum StageType {
        SCAN,           // Read data from source
        FILTER,         // Apply WHERE conditions
        PROJECT,        // Select specific columns
        AGGREGATE,      // GROUP BY with aggregations
        SHUFFLE,        // Redistribute data between workers
        FINAL_AGGREGATE // Final aggregation after shuffle
    }
    
    private final String stageId;
    private final StageType type;
    private final int stageIndex;
    private final String sourceFile;
    private final List<String> columns;
    private final String filterCondition;
    private final List<String> groupByColumns;
    private final List<String> aggregations;
    private final List<String> dependsOn;
    
    private ExecutionStage(Builder builder) {
        this.stageId = UUID.randomUUID().toString();
        this.type = builder.type;
        this.stageIndex = builder.stageIndex;
        this.sourceFile = builder.sourceFile;
        this.columns = builder.columns;
        this.filterCondition = builder.filterCondition;
        this.groupByColumns = builder.groupByColumns;
        this.aggregations = builder.aggregations;
        this.dependsOn = builder.dependsOn;
    }
    
    public String getStageId() {
        return stageId;
    }
    
    public StageType getType() {
        return type;
    }
    
    public int getStageIndex() {
        return stageIndex;
    }
    
    public String getSourceFile() {
        return sourceFile;
    }
    
    public List<String> getColumns() {
        return columns;
    }
    
    public String getFilterCondition() {
        return filterCondition;
    }
    
    public List<String> getGroupByColumns() {
        return groupByColumns;
    }
    
    public List<String> getAggregations() {
        return aggregations;
    }
    
    public List<String> getDependsOn() {
        return dependsOn;
    }
    
    @Override
    public String toString() {
        return String.format("Stage[%s, type=%s, index=%d]", 
            stageId.substring(0, 8), type, stageIndex);
    }
    
    public static Builder builder(StageType type, int index) {
        return new Builder(type, index);
    }
    
    public static class Builder {
        private final StageType type;
        private final int stageIndex;
        private String sourceFile;
        private List<String> columns;
        private String filterCondition;
        private List<String> groupByColumns;
        private List<String> aggregations;
        private List<String> dependsOn;
        
        public Builder(StageType type, int stageIndex) {
            this.type = type;
            this.stageIndex = stageIndex;
        }
        
        public Builder sourceFile(String sourceFile) {
            this.sourceFile = sourceFile;
            return this;
        }
        
        public Builder columns(List<String> columns) {
            this.columns = columns;
            return this;
        }
        
        public Builder filterCondition(String filterCondition) {
            this.filterCondition = filterCondition;
            return this;
        }
        
        public Builder groupByColumns(List<String> groupByColumns) {
            this.groupByColumns = groupByColumns;
            return this;
        }
        
        public Builder aggregations(List<String> aggregations) {
            this.aggregations = aggregations;
            return this;
        }
        
        public Builder dependsOn(List<String> dependsOn) {
            this.dependsOn = dependsOn;
            return this;
        }
        
        public ExecutionStage build() {
            return new ExecutionStage(this);
        }
    }
}
