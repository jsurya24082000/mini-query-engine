package com.queryengine.parser;

import com.queryengine.parser.ast.*;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for SQL Parser.
 */
public class ParserTest {
    
    @Test
    void testSimpleSelect() {
        String sql = "SELECT name, age FROM users";
        
        Lexer lexer = new Lexer(sql);
        List<Token> tokens = lexer.tokenize();
        Parser parser = new Parser(tokens);
        SelectStatement stmt = parser.parse();
        
        assertEquals("users", stmt.getTableName());
        assertEquals(2, stmt.getColumns().size());
        assertFalse(stmt.hasWhere());
        assertFalse(stmt.hasGroupBy());
    }
    
    @Test
    void testSelectStar() {
        String sql = "SELECT * FROM orders";
        
        Lexer lexer = new Lexer(sql);
        List<Token> tokens = lexer.tokenize();
        Parser parser = new Parser(tokens);
        SelectStatement stmt = parser.parse();
        
        assertEquals("orders", stmt.getTableName());
        assertEquals(1, stmt.getColumns().size());
        assertTrue(((ColumnExpression) stmt.getColumns().get(0)).isStar());
    }
    
    @Test
    void testSelectWithWhere() {
        String sql = "SELECT name FROM users WHERE age > 25";
        
        Lexer lexer = new Lexer(sql);
        List<Token> tokens = lexer.tokenize();
        Parser parser = new Parser(tokens);
        SelectStatement stmt = parser.parse();
        
        assertTrue(stmt.hasWhere());
        assertNotNull(stmt.getWhereClause().getCondition());
    }
    
    @Test
    void testSelectWithWhereAnd() {
        String sql = "SELECT * FROM orders WHERE city = 'NYC' AND amount > 100";
        
        Lexer lexer = new Lexer(sql);
        List<Token> tokens = lexer.tokenize();
        Parser parser = new Parser(tokens);
        SelectStatement stmt = parser.parse();
        
        assertTrue(stmt.hasWhere());
        Expression condition = stmt.getWhereClause().getCondition();
        assertTrue(condition instanceof BinaryExpression);
        assertEquals(BinaryExpression.Operator.AND, ((BinaryExpression) condition).getOperator());
    }
    
    @Test
    void testSelectWithGroupBy() {
        String sql = "SELECT city, COUNT(*) FROM orders GROUP BY city";
        
        Lexer lexer = new Lexer(sql);
        List<Token> tokens = lexer.tokenize();
        Parser parser = new Parser(tokens);
        SelectStatement stmt = parser.parse();
        
        assertTrue(stmt.hasGroupBy());
        assertEquals(1, stmt.getGroupByClause().getColumns().size());
        assertEquals("city", stmt.getGroupByClause().getColumns().get(0));
    }
    
    @Test
    void testAggregateFunction() {
        String sql = "SELECT city, SUM(amount) AS total, AVG(amount) AS avg_amount FROM orders GROUP BY city";
        
        Lexer lexer = new Lexer(sql);
        List<Token> tokens = lexer.tokenize();
        Parser parser = new Parser(tokens);
        SelectStatement stmt = parser.parse();
        
        assertEquals(3, stmt.getColumns().size());
        
        // Check SUM aggregate
        Expression sumExpr = stmt.getColumns().get(1);
        assertTrue(sumExpr instanceof AggregateExpression);
        AggregateExpression sum = (AggregateExpression) sumExpr;
        assertEquals(AggregateExpression.AggregateType.SUM, sum.getType());
        assertEquals("total", sum.getAlias());
        
        // Check AVG aggregate
        Expression avgExpr = stmt.getColumns().get(2);
        assertTrue(avgExpr instanceof AggregateExpression);
        AggregateExpression avg = (AggregateExpression) avgExpr;
        assertEquals(AggregateExpression.AggregateType.AVG, avg.getType());
        assertEquals("avg_amount", avg.getAlias());
    }
    
    @Test
    void testComplexQuery() {
        String sql = "SELECT city, COUNT(*) AS order_count, SUM(amount) AS total " +
                     "FROM orders WHERE status = 'completed' AND amount > 100 GROUP BY city";
        
        Lexer lexer = new Lexer(sql);
        List<Token> tokens = lexer.tokenize();
        Parser parser = new Parser(tokens);
        SelectStatement stmt = parser.parse();
        
        assertEquals("orders", stmt.getTableName());
        assertEquals(3, stmt.getColumns().size());
        assertTrue(stmt.hasWhere());
        assertTrue(stmt.hasGroupBy());
        
        System.out.println("Parsed AST: " + stmt);
    }
}
