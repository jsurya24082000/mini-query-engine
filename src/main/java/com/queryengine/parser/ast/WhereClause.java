package com.queryengine.parser.ast;

/**
 * Represents a WHERE clause in the AST.
 */
public class WhereClause implements ASTNode {
    
    private final Expression condition;
    
    public WhereClause(Expression condition) {
        this.condition = condition;
    }
    
    public Expression getCondition() {
        return condition;
    }
    
    @Override
    public void accept(ASTVisitor visitor) {
        visitor.visit(this);
    }
    
    @Override
    public String toString() {
        return "WHERE " + condition;
    }
}
