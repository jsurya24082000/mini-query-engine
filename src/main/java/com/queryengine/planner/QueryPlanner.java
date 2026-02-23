package com.queryengine.planner;

import com.queryengine.parser.ast.*;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Converts a parsed SQL AST into a DAG-based execution plan.
 * Similar to how Spark's Catalyst optimizer creates physical plans.
 */
public class QueryPlanner {
    
    public ExecutionPlan createPlan(SelectStatement statement) {
        ExecutionPlan plan = new ExecutionPlan(statement.toString());
        int stageIndex = 0;
        
        // Stage 1: SCAN - Read data from source file
        ExecutionStage scanStage = ExecutionStage.builder(ExecutionStage.StageType.SCAN, stageIndex++)
            .sourceFile(statement.getTableName())
            .columns(extractAllColumns(statement))
            .build();
        plan.addStage(scanStage);
        
        // Stage 2: FILTER - Apply WHERE clause (if present)
        if (statement.hasWhere()) {
            ExecutionStage filterStage = ExecutionStage.builder(ExecutionStage.StageType.FILTER, stageIndex++)
                .filterCondition(statement.getWhereClause().getCondition().toString())
                .dependsOn(List.of(scanStage.getStageId()))
                .build();
            plan.addStage(filterStage);
        }
        
        // Stage 3: PROJECT - Select specific columns
        List<String> projectedColumns = extractProjectedColumns(statement);
        if (!projectedColumns.isEmpty() && !projectedColumns.contains("*")) {
            ExecutionStage projectStage = ExecutionStage.builder(ExecutionStage.StageType.PROJECT, stageIndex++)
                .columns(projectedColumns)
                .build();
            plan.addStage(projectStage);
        }
        
        // Stage 4: AGGREGATE - GROUP BY with aggregations (if present)
        if (statement.hasGroupBy()) {
            List<String> aggregations = extractAggregations(statement);
            
            // First, local aggregation on each worker
            ExecutionStage aggregateStage = ExecutionStage.builder(ExecutionStage.StageType.AGGREGATE, stageIndex++)
                .groupByColumns(statement.getGroupByClause().getColumns())
                .aggregations(aggregations)
                .build();
            plan.addStage(aggregateStage);
            
            // Shuffle stage - redistribute data by group key
            ExecutionStage shuffleStage = ExecutionStage.builder(ExecutionStage.StageType.SHUFFLE, stageIndex++)
                .groupByColumns(statement.getGroupByClause().getColumns())
                .dependsOn(List.of(aggregateStage.getStageId()))
                .build();
            plan.addStage(shuffleStage);
            
            // Final aggregation after shuffle
            ExecutionStage finalAggStage = ExecutionStage.builder(ExecutionStage.StageType.FINAL_AGGREGATE, stageIndex++)
                .groupByColumns(statement.getGroupByClause().getColumns())
                .aggregations(aggregations)
                .dependsOn(List.of(shuffleStage.getStageId()))
                .build();
            plan.addStage(finalAggStage);
        }
        
        return plan;
    }
    
    private List<String> extractAllColumns(SelectStatement statement) {
        List<String> columns = new ArrayList<>();
        
        for (Expression expr : statement.getColumns()) {
            if (expr instanceof ColumnExpression col) {
                if (col.isStar()) {
                    columns.add("*");
                } else {
                    columns.add(col.getColumnName());
                }
            } else if (expr instanceof AggregateExpression agg) {
                if (agg.getArgument() instanceof IdentifierExpression id) {
                    columns.add(id.getName());
                } else if (agg.getArgument() instanceof ColumnExpression col && col.isStar()) {
                    columns.add("*");
                }
            }
        }
        
        // Add GROUP BY columns
        if (statement.hasGroupBy()) {
            for (String col : statement.getGroupByClause().getColumns()) {
                if (!columns.contains(col)) {
                    columns.add(col);
                }
            }
        }
        
        return columns;
    }
    
    private List<String> extractProjectedColumns(SelectStatement statement) {
        return statement.getColumns().stream()
            .filter(expr -> expr instanceof ColumnExpression)
            .map(expr -> ((ColumnExpression) expr).getColumnName())
            .collect(Collectors.toList());
    }
    
    private List<String> extractAggregations(SelectStatement statement) {
        List<String> aggregations = new ArrayList<>();
        
        for (Expression expr : statement.getColumns()) {
            if (expr instanceof AggregateExpression agg) {
                String aggStr = agg.getType().name() + "(" + agg.getArgument() + ")";
                if (agg.hasAlias()) {
                    aggStr += " AS " + agg.getAlias();
                }
                aggregations.add(aggStr);
            }
        }
        
        return aggregations;
    }
}
