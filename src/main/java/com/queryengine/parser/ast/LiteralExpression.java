package com.queryengine.parser.ast;

/**
 * Represents a literal value (string or number) in the AST.
 */
public class LiteralExpression implements Expression {
    
    public enum LiteralType {
        STRING, NUMBER
    }
    
    private final LiteralType type;
    private final Object value;
    
    public LiteralExpression(String value) {
        this.type = LiteralType.STRING;
        this.value = value;
    }
    
    public LiteralExpression(double value) {
        this.type = LiteralType.NUMBER;
        this.value = value;
    }
    
    public LiteralType getType() {
        return type;
    }
    
    public Object getValue() {
        return value;
    }
    
    public String getStringValue() {
        return (String) value;
    }
    
    public double getNumberValue() {
        return (Double) value;
    }
    
    @Override
    public void accept(ASTVisitor visitor) {
        visitor.visit(this);
    }
    
    @Override
    public String toString() {
        if (type == LiteralType.STRING) {
            return "'" + value + "'";
        }
        return value.toString();
    }
}
