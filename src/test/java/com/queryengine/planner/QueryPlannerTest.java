package com.queryengine.planner;

import com.queryengine.parser.Lexer;
import com.queryengine.parser.Parser;
import com.queryengine.parser.Token;
import com.queryengine.parser.ast.SelectStatement;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for Query Planner.
 */
public class QueryPlannerTest {
    
    private final QueryPlanner planner = new QueryPlanner();
    
    private SelectStatement parse(String sql) {
        Lexer lexer = new Lexer(sql);
        List<Token> tokens = lexer.tokenize();
        Parser parser = new Parser(tokens);
        return parser.parse();
    }
    
    @Test
    void testSimpleSelectPlan() {
        String sql = "SELECT name, age FROM users";
        SelectStatement stmt = parse(sql);
        
        ExecutionPlan plan = planner.createPlan(stmt);
        
        assertNotNull(plan.getPlanId());
        assertTrue(plan.getStageCount() >= 1);
        
        // First stage should be SCAN
        assertEquals(ExecutionStage.StageType.SCAN, plan.getStages().get(0).getType());
        
        System.out.println(plan);
    }
    
    @Test
    void testSelectWithFilterPlan() {
        String sql = "SELECT * FROM orders WHERE amount > 100";
        SelectStatement stmt = parse(sql);
        
        ExecutionPlan plan = planner.createPlan(stmt);
        
        // Should have SCAN and FILTER stages
        boolean hasScan = plan.getStages().stream()
            .anyMatch(s -> s.getType() == ExecutionStage.StageType.SCAN);
        boolean hasFilter = plan.getStages().stream()
            .anyMatch(s -> s.getType() == ExecutionStage.StageType.FILTER);
        
        assertTrue(hasScan);
        assertTrue(hasFilter);
        
        System.out.println(plan);
    }
    
    @Test
    void testGroupByPlan() {
        String sql = "SELECT city, COUNT(*) FROM orders GROUP BY city";
        SelectStatement stmt = parse(sql);
        
        ExecutionPlan plan = planner.createPlan(stmt);
        
        // Should have SCAN, AGGREGATE, SHUFFLE, FINAL_AGGREGATE stages
        boolean hasAggregate = plan.getStages().stream()
            .anyMatch(s -> s.getType() == ExecutionStage.StageType.AGGREGATE);
        boolean hasShuffle = plan.getStages().stream()
            .anyMatch(s -> s.getType() == ExecutionStage.StageType.SHUFFLE);
        boolean hasFinalAgg = plan.getStages().stream()
            .anyMatch(s -> s.getType() == ExecutionStage.StageType.FINAL_AGGREGATE);
        
        assertTrue(hasAggregate);
        assertTrue(hasShuffle);
        assertTrue(hasFinalAgg);
        
        System.out.println(plan);
    }
    
    @Test
    void testComplexQueryPlan() {
        String sql = "SELECT city, SUM(amount) AS total FROM orders WHERE status = 'completed' GROUP BY city";
        SelectStatement stmt = parse(sql);
        
        ExecutionPlan plan = planner.createPlan(stmt);
        
        // Should have all stage types
        assertTrue(plan.getStageCount() >= 4);
        
        System.out.println("Complex query plan:");
        System.out.println(plan);
    }
}
