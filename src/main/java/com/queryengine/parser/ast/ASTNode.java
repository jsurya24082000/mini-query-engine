package com.queryengine.parser.ast;

/**
 * Base interface for all AST nodes.
 */
public interface ASTNode {
    void accept(ASTVisitor visitor);
}
