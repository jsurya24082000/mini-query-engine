package com.queryengine.parser.ast;

import java.util.List;

/**
 * Represents a SELECT statement in the AST.
 */
public class SelectStatement implements ASTNode {
    
    private final List<Expression> columns;
    private final String tableName;
    private final WhereClause whereClause;
    private final GroupByClause groupByClause;
    
    public SelectStatement(List<Expression> columns, String tableName, 
                          WhereClause whereClause, GroupByClause groupByClause) {
        this.columns = columns;
        this.tableName = tableName;
        this.whereClause = whereClause;
        this.groupByClause = groupByClause;
    }
    
    public List<Expression> getColumns() {
        return columns;
    }
    
    public String getTableName() {
        return tableName;
    }
    
    public WhereClause getWhereClause() {
        return whereClause;
    }
    
    public GroupByClause getGroupByClause() {
        return groupByClause;
    }
    
    public boolean hasWhere() {
        return whereClause != null;
    }
    
    public boolean hasGroupBy() {
        return groupByClause != null;
    }
    
    @Override
    public void accept(ASTVisitor visitor) {
        visitor.visit(this);
    }
    
    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append("SELECT ");
        for (int i = 0; i < columns.size(); i++) {
            if (i > 0) sb.append(", ");
            sb.append(columns.get(i));
        }
        sb.append(" FROM ").append(tableName);
        if (whereClause != null) {
            sb.append(" ").append(whereClause);
        }
        if (groupByClause != null) {
            sb.append(" ").append(groupByClause);
        }
        return sb.toString();
    }
}
