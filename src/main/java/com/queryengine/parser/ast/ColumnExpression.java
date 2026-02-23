package com.queryengine.parser.ast;

/**
 * Represents a column reference in the AST.
 */
public class ColumnExpression implements Expression {
    
    private final String columnName;
    private final String alias;
    private final boolean isStar;
    
    public ColumnExpression(String columnName) {
        this(columnName, null, false);
    }
    
    public ColumnExpression(String columnName, String alias) {
        this(columnName, alias, false);
    }
    
    private ColumnExpression(String columnName, String alias, boolean isStar) {
        this.columnName = columnName;
        this.alias = alias;
        this.isStar = isStar;
    }
    
    public static ColumnExpression star() {
        return new ColumnExpression("*", null, true);
    }
    
    public String getColumnName() {
        return columnName;
    }
    
    public String getAlias() {
        return alias;
    }
    
    public boolean isStar() {
        return isStar;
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
        if (alias != null) {
            return columnName + " AS " + alias;
        }
        return columnName;
    }
}
