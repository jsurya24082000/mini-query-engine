package com.queryengine.parser.ast;

/**
 * Visitor interface for traversing AST nodes.
 */
public interface ASTVisitor {
    void visit(SelectStatement node);
    void visit(ColumnExpression node);
    void visit(AggregateExpression node);
    void visit(WhereClause node);
    void visit(BinaryExpression node);
    void visit(LiteralExpression node);
    void visit(IdentifierExpression node);
    void visit(GroupByClause node);
}
