package com.queryengine.parser;

import com.queryengine.parser.ast.*;

import java.util.ArrayList;
import java.util.List;

/**
 * Parses SQL tokens into an Abstract Syntax Tree (AST).
 * Supports: SELECT columns FROM table WHERE condition GROUP BY columns
 */
public class Parser {
    
    private final List<Token> tokens;
    private int position;
    
    public Parser(List<Token> tokens) {
        this.tokens = tokens;
        this.position = 0;
    }
    
    public SelectStatement parse() {
        return parseSelectStatement();
    }
    
    private SelectStatement parseSelectStatement() {
        expect(Token.Type.SELECT);
        
        List<Expression> columns = parseColumnList();
        
        expect(Token.Type.FROM);
        String tableName = expectIdentifier();
        
        WhereClause whereClause = null;
        if (check(Token.Type.WHERE)) {
            whereClause = parseWhereClause();
        }
        
        GroupByClause groupByClause = null;
        if (check(Token.Type.GROUP)) {
            groupByClause = parseGroupByClause();
        }
        
        return new SelectStatement(columns, tableName, whereClause, groupByClause);
    }
    
    private List<Expression> parseColumnList() {
        List<Expression> columns = new ArrayList<>();
        
        columns.add(parseColumnExpression());
        
        while (check(Token.Type.COMMA)) {
            advance(); // consume comma
            columns.add(parseColumnExpression());
        }
        
        return columns;
    }
    
    private Expression parseColumnExpression() {
        // Check for * (star)
        if (check(Token.Type.STAR)) {
            advance();
            return ColumnExpression.star();
        }
        
        // Check for aggregate functions
        if (isAggregateFunction(current().getType())) {
            return parseAggregateExpression();
        }
        
        // Regular column
        String columnName = expectIdentifier();
        String alias = null;
        
        if (check(Token.Type.AS)) {
            advance();
            alias = expectIdentifier();
        }
        
        return new ColumnExpression(columnName, alias);
    }
    
    private AggregateExpression parseAggregateExpression() {
        Token.Type aggType = current().getType();
        advance();
        
        expect(Token.Type.LPAREN);
        
        Expression argument;
        if (check(Token.Type.STAR)) {
            advance();
            argument = ColumnExpression.star();
        } else {
            String colName = expectIdentifier();
            argument = new IdentifierExpression(colName);
        }
        
        expect(Token.Type.RPAREN);
        
        String alias = null;
        if (check(Token.Type.AS)) {
            advance();
            alias = expectIdentifier();
        }
        
        AggregateExpression.AggregateType type = switch (aggType) {
            case COUNT -> AggregateExpression.AggregateType.COUNT;
            case SUM -> AggregateExpression.AggregateType.SUM;
            case AVG -> AggregateExpression.AggregateType.AVG;
            case MIN -> AggregateExpression.AggregateType.MIN;
            case MAX -> AggregateExpression.AggregateType.MAX;
            default -> throw new ParseException("Unknown aggregate function: " + aggType);
        };
        
        return new AggregateExpression(type, argument, alias);
    }
    
    private WhereClause parseWhereClause() {
        expect(Token.Type.WHERE);
        Expression condition = parseOrExpression();
        return new WhereClause(condition);
    }
    
    private Expression parseOrExpression() {
        Expression left = parseAndExpression();
        
        while (check(Token.Type.OR)) {
            advance();
            Expression right = parseAndExpression();
            left = new BinaryExpression(left, BinaryExpression.Operator.OR, right);
        }
        
        return left;
    }
    
    private Expression parseAndExpression() {
        Expression left = parseComparisonExpression();
        
        while (check(Token.Type.AND)) {
            advance();
            Expression right = parseComparisonExpression();
            left = new BinaryExpression(left, BinaryExpression.Operator.AND, right);
        }
        
        return left;
    }
    
    private Expression parseComparisonExpression() {
        Expression left = parsePrimaryExpression();
        
        if (isComparisonOperator(current().getType())) {
            BinaryExpression.Operator op = parseComparisonOperator();
            Expression right = parsePrimaryExpression();
            return new BinaryExpression(left, op, right);
        }
        
        return left;
    }
    
    private Expression parsePrimaryExpression() {
        Token token = current();
        
        switch (token.getType()) {
            case IDENTIFIER:
                advance();
                return new IdentifierExpression(token.getValue());
            
            case STRING_LITERAL:
                advance();
                return new LiteralExpression(token.getValue());
            
            case NUMBER_LITERAL:
                advance();
                return new LiteralExpression(Double.parseDouble(token.getValue()));
            
            case LPAREN:
                advance();
                Expression expr = parseOrExpression();
                expect(Token.Type.RPAREN);
                return expr;
            
            default:
                throw new ParseException("Unexpected token: " + token);
        }
    }
    
    private BinaryExpression.Operator parseComparisonOperator() {
        Token token = current();
        advance();
        
        return switch (token.getType()) {
            case EQUALS -> BinaryExpression.Operator.EQUALS;
            case NOT_EQUALS -> BinaryExpression.Operator.NOT_EQUALS;
            case LESS_THAN -> BinaryExpression.Operator.LESS_THAN;
            case GREATER_THAN -> BinaryExpression.Operator.GREATER_THAN;
            case LESS_EQUALS -> BinaryExpression.Operator.LESS_EQUALS;
            case GREATER_EQUALS -> BinaryExpression.Operator.GREATER_EQUALS;
            default -> throw new ParseException("Expected comparison operator, got: " + token);
        };
    }
    
    private GroupByClause parseGroupByClause() {
        expect(Token.Type.GROUP);
        expect(Token.Type.BY);
        
        List<String> columns = new ArrayList<>();
        columns.add(expectIdentifier());
        
        while (check(Token.Type.COMMA)) {
            advance();
            columns.add(expectIdentifier());
        }
        
        return new GroupByClause(columns);
    }
    
    private boolean isAggregateFunction(Token.Type type) {
        return type == Token.Type.COUNT || type == Token.Type.SUM ||
               type == Token.Type.AVG || type == Token.Type.MIN ||
               type == Token.Type.MAX;
    }
    
    private boolean isComparisonOperator(Token.Type type) {
        return type == Token.Type.EQUALS || type == Token.Type.NOT_EQUALS ||
               type == Token.Type.LESS_THAN || type == Token.Type.GREATER_THAN ||
               type == Token.Type.LESS_EQUALS || type == Token.Type.GREATER_EQUALS;
    }
    
    private Token current() {
        return tokens.get(position);
    }
    
    private Token advance() {
        if (position < tokens.size() - 1) {
            position++;
        }
        return tokens.get(position - 1);
    }
    
    private boolean check(Token.Type type) {
        return current().getType() == type;
    }
    
    private void expect(Token.Type type) {
        if (!check(type)) {
            throw new ParseException("Expected " + type + " but got " + current());
        }
        advance();
    }
    
    private String expectIdentifier() {
        // Allow keywords to be used as identifiers (e.g., aliases)
        Token token = current();
        if (token.getType() == Token.Type.IDENTIFIER || isKeywordAsIdentifier(token.getType())) {
            String value = token.getValue();
            advance();
            return value;
        }
        throw new ParseException("Expected identifier but got " + current());
    }
    
    private boolean isKeywordAsIdentifier(Token.Type type) {
        // Allow aggregate function names and some keywords as identifiers (for aliases)
        return type == Token.Type.COUNT || type == Token.Type.SUM || 
               type == Token.Type.AVG || type == Token.Type.MIN || 
               type == Token.Type.MAX || type == Token.Type.AS;
    }
    
    public static class ParseException extends RuntimeException {
        public ParseException(String message) {
            super(message);
        }
    }
}
