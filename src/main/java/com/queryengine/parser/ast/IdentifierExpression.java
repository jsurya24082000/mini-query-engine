package com.queryengine.parser.ast;

/**
 * Represents an identifier (column name, table name) in the AST.
 */
public class IdentifierExpression implements Expression {
    
    private final String name;
    
    public IdentifierExpression(String name) {
        this.name = name;
    }
    
    public String getName() {
        return name;
    }
    
    @Override
    public void accept(ASTVisitor visitor) {
        visitor.visit(this);
    }
    
    @Override
    public String toString() {
        return name;
    }
}
