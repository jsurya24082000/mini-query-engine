package com.queryengine.parser;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Tokenizes SQL queries into a stream of tokens.
 */
public class Lexer {
    
    private static final Map<String, Token.Type> KEYWORDS = new HashMap<>();
    
    static {
        KEYWORDS.put("SELECT", Token.Type.SELECT);
        KEYWORDS.put("FROM", Token.Type.FROM);
        KEYWORDS.put("WHERE", Token.Type.WHERE);
        KEYWORDS.put("GROUP", Token.Type.GROUP);
        KEYWORDS.put("BY", Token.Type.BY);
        KEYWORDS.put("ORDER", Token.Type.ORDER);
        KEYWORDS.put("ASC", Token.Type.ASC);
        KEYWORDS.put("DESC", Token.Type.DESC);
        KEYWORDS.put("AND", Token.Type.AND);
        KEYWORDS.put("OR", Token.Type.OR);
        KEYWORDS.put("AS", Token.Type.AS);
        KEYWORDS.put("COUNT", Token.Type.COUNT);
        KEYWORDS.put("SUM", Token.Type.SUM);
        KEYWORDS.put("AVG", Token.Type.AVG);
        KEYWORDS.put("MIN", Token.Type.MIN);
        KEYWORDS.put("MAX", Token.Type.MAX);
    }
    
    private final String input;
    private int position;
    private int length;
    
    public Lexer(String input) {
        this.input = input;
        this.position = 0;
        this.length = input.length();
    }
    
    public List<Token> tokenize() {
        List<Token> tokens = new ArrayList<>();
        
        while (position < length) {
            char c = current();
            
            if (Character.isWhitespace(c)) {
                skipWhitespace();
            } else if (Character.isLetter(c) || c == '_') {
                tokens.add(readIdentifierOrKeyword());
            } else if (Character.isDigit(c)) {
                tokens.add(readNumber());
            } else if (c == '\'') {
                tokens.add(readString());
            } else if (c == ',') {
                tokens.add(new Token(Token.Type.COMMA, ",", position++));
            } else if (c == '*') {
                tokens.add(new Token(Token.Type.STAR, "*", position++));
            } else if (c == '(') {
                tokens.add(new Token(Token.Type.LPAREN, "(", position++));
            } else if (c == ')') {
                tokens.add(new Token(Token.Type.RPAREN, ")", position++));
            } else if (c == '.') {
                tokens.add(new Token(Token.Type.DOT, ".", position++));
            } else if (c == '=') {
                tokens.add(new Token(Token.Type.EQUALS, "=", position++));
            } else if (c == '<') {
                tokens.add(readLessThan());
            } else if (c == '>') {
                tokens.add(readGreaterThan());
            } else if (c == '!') {
                tokens.add(readNotEquals());
            } else {
                tokens.add(new Token(Token.Type.UNKNOWN, String.valueOf(c), position++));
            }
        }
        
        tokens.add(new Token(Token.Type.EOF, "", position));
        return tokens;
    }
    
    private char current() {
        return position < length ? input.charAt(position) : '\0';
    }
    
    private char peek() {
        return position + 1 < length ? input.charAt(position + 1) : '\0';
    }
    
    private void skipWhitespace() {
        while (position < length && Character.isWhitespace(current())) {
            position++;
        }
    }
    
    private Token readIdentifierOrKeyword() {
        int start = position;
        StringBuilder sb = new StringBuilder();
        
        while (position < length && (Character.isLetterOrDigit(current()) || current() == '_')) {
            sb.append(current());
            position++;
        }
        
        String value = sb.toString();
        String upper = value.toUpperCase();
        
        Token.Type type = KEYWORDS.getOrDefault(upper, Token.Type.IDENTIFIER);
        return new Token(type, value, start);
    }
    
    private Token readNumber() {
        int start = position;
        StringBuilder sb = new StringBuilder();
        
        while (position < length && (Character.isDigit(current()) || current() == '.')) {
            sb.append(current());
            position++;
        }
        
        return new Token(Token.Type.NUMBER_LITERAL, sb.toString(), start);
    }
    
    private Token readString() {
        int start = position;
        position++; // Skip opening quote
        StringBuilder sb = new StringBuilder();
        
        while (position < length && current() != '\'') {
            if (current() == '\\' && peek() == '\'') {
                sb.append('\'');
                position += 2;
            } else {
                sb.append(current());
                position++;
            }
        }
        
        if (position < length) {
            position++; // Skip closing quote
        }
        
        return new Token(Token.Type.STRING_LITERAL, sb.toString(), start);
    }
    
    private Token readLessThan() {
        int start = position;
        position++;
        
        if (current() == '=') {
            position++;
            return new Token(Token.Type.LESS_EQUALS, "<=", start);
        } else if (current() == '>') {
            position++;
            return new Token(Token.Type.NOT_EQUALS, "<>", start);
        }
        
        return new Token(Token.Type.LESS_THAN, "<", start);
    }
    
    private Token readGreaterThan() {
        int start = position;
        position++;
        
        if (current() == '=') {
            position++;
            return new Token(Token.Type.GREATER_EQUALS, ">=", start);
        }
        
        return new Token(Token.Type.GREATER_THAN, ">", start);
    }
    
    private Token readNotEquals() {
        int start = position;
        position++;
        
        if (current() == '=') {
            position++;
            return new Token(Token.Type.NOT_EQUALS, "!=", start);
        }
        
        return new Token(Token.Type.UNKNOWN, "!", start);
    }
}
