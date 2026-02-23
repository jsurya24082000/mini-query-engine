package com.queryengine.parser.ast;

/**
 * Represents an aggregate function (COUNT, SUM, AVG, MIN, MAX) in the AST.
 */
public class AggregateExpression implements Expression {
    
    public enum AggregateType {
        COUNT, SUM, AVG, MIN, MAX
    }
    
    private final AggregateType type;
    private final Expression argument;
    private final String alias;
    
    public AggregateExpression(AggregateType type, Expression argument) {
        this(type, argument, null);
    }
    
    public AggregateExpression(AggregateType type, Expression argument, String alias) {
        this.type = type;
        this.argument = argument;
        this.alias = alias;
    }
    
    public AggregateType getType() {
        return type;
    }
    
    public Expression getArgument() {
        return argument;
    }
    
    public String getAlias() {
        return alias;
    }
    
    public boolean hasAlias() {
        return alias != null;
    }
    
    @Override
    public void accept(ASTVisitor visitor) {
        visitor.visit(this);
    }
    
    @Override
    public String toString() {
        String result = type.name() + "(" + argument + ")";
        if (alias != null) {
            result += " AS " + alias;
        }
        return result;
    }
}
