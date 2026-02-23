package com.queryengine.parser.ast;

import java.util.List;

/**
 * Represents a GROUP BY clause in the AST.
 */
public class GroupByClause implements ASTNode {
    
    private final List<String> columns;
    
    public GroupByClause(List<String> columns) {
        this.columns = columns;
    }
    
    public List<String> getColumns() {
        return columns;
    }
    
    @Override
    public void accept(ASTVisitor visitor) {
        visitor.visit(this);
    }
    
    @Override
    public String toString() {
        return "GROUP BY " + String.join(", ", columns);
    }
}
