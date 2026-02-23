package com.queryengine.parser;

/**
 * Represents a token in the SQL query.
 */
public class Token {
    
    public enum Type {
        // Keywords
        SELECT, FROM, WHERE, GROUP, BY, ORDER, ASC, DESC, AND, OR, AS,
        
        // Aggregations
        COUNT, SUM, AVG, MIN, MAX,
        
        // Operators
        EQUALS, NOT_EQUALS, LESS_THAN, GREATER_THAN, LESS_EQUALS, GREATER_EQUALS,
        
        // Symbols
        COMMA, STAR, LPAREN, RPAREN, DOT,
        
        // Literals
        IDENTIFIER, STRING_LITERAL, NUMBER_LITERAL,
        
        // Special
        EOF, UNKNOWN
    }
    
    private final Type type;
    private final String value;
    private final int position;
    
    public Token(Type type, String value, int position) {
        this.type = type;
        this.value = value;
        this.position = position;
    }
    
    public Type getType() {
        return type;
    }
    
    public String getValue() {
        return value;
    }
    
    public int getPosition() {
        return position;
    }
    
    @Override
    public String toString() {
        return String.format("Token(%s, '%s', pos=%d)", type, value, position);
    }
}
