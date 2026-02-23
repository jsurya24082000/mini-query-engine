# Mini Distributed Query Engine

A simplified distributed SQL query engine in Java demonstrating query parsing, DAG-based execution planning, coordinator-worker architecture with heartbeat-based fault detection and automatic task reassignment on worker failure.

## Architecture

```
┌─────────────────────────────────────────────────────────────────┐
│                         COORDINATOR                              │
│  ┌──────────┐  ┌──────────┐  ┌──────────┐  ┌──────────────────┐ │
│  │  Parser  │→ │ Planner  │→ │Task Queue│→ │ Task Scheduler   │ │
│  │  (AST)   │  │  (DAG)   │  │          │  │ (Round-robin)    │ │
│  └──────────┘  └──────────┘  └──────────┘  └──────────────────┘ │
│                                                │                 │
│  ┌──────────────────────────────────────────────────────────┐   │
│  │              Heartbeat Monitor (Fault Detection)          │   │
│  │              - 3s heartbeat interval                      │   │
│  │              - 10s timeout → mark worker DEAD             │   │
│  │              - Auto-reassign tasks from dead workers      │   │
│  └──────────────────────────────────────────────────────────┘   │
└─────────────────────────────────────────────────────────────────┘
                              │ TCP
        ┌─────────────────────┼─────────────────────┐
        ▼                     ▼                     ▼
┌──────────────┐      ┌──────────────┐      ┌──────────────┐
│   WORKER 1   │      │   WORKER 2   │      │   WORKER 3   │
│  ┌────────┐  │      │  ┌────────┐  │      │  ┌────────┐  │
│  │  Scan  │  │      │  │  Scan  │  │      │  │  Scan  │  │
│  │ Filter │  │      │  │ Filter │  │      │  │ Filter │  │
│  │  Agg   │  │      │  │  Agg   │  │      │  │  Agg   │  │
│  └────────┘  │      │  └────────┘  │      │  └────────┘  │
│  partition_1 │      │  partition_2 │      │  partition_3 │
└──────────────┘      └──────────────┘      └──────────────┘
```

## Features

- **SQL Parser**: Tokenizer + recursive descent parser producing AST
- **Query Planner**: Converts AST to DAG of execution stages (like Spark Catalyst)
- **Coordinator**: Manages workers, distributes tasks, handles fault tolerance
- **Workers**: Execute scan, filter, project, aggregate operations on CSV partitions
- **Fault Tolerance**: Heartbeat-based failure detection with automatic task reassignment
- **Multi-threaded**: Concurrent task execution on workers

## Supported SQL

```sql
SELECT column1, column2, ...
FROM table_name
WHERE condition [AND|OR condition ...]
GROUP BY column1, column2, ...

-- Aggregations: COUNT(*), SUM(col), AVG(col), MIN(col), MAX(col)
-- Operators: =, !=, <>, <, >, <=, >=
-- Aliases: SELECT SUM(amount) AS total
```

## Project Structure

```
mini-query-engine/
├── src/main/java/com/queryengine/
│   ├── parser/
│   │   ├── Token.java           # Token types
│   │   ├── Lexer.java           # SQL tokenizer
│   │   ├── Parser.java          # Recursive descent parser
│   │   └── ast/                 # AST node classes
│   │       ├── SelectStatement.java
│   │       ├── Expression.java
│   │       ├── ColumnExpression.java
│   │       ├── AggregateExpression.java
│   │       ├── BinaryExpression.java
│   │       └── ...
│   ├── planner/
│   │   ├── QueryPlanner.java    # AST → DAG conversion
│   │   ├── ExecutionPlan.java   # DAG container
│   │   └── ExecutionStage.java  # Stage definition
│   ├── coordinator/
│   │   ├── Coordinator.java     # Central orchestrator
│   │   ├── Task.java            # Task representation
│   │   └── WorkerInfo.java      # Worker state
│   ├── worker/
│   │   └── Worker.java          # Task executor
│   ├── network/
│   │   ├── Message.java         # Protocol messages
│   │   └── NetworkServer.java   # TCP server
│   └── Main.java                # Entry point
├── data/orders/                 # Sample partitioned data
│   ├── orders_partition_1.csv
│   ├── orders_partition_2.csv
│   └── orders_partition_3.csv
└── pom.xml
```

## Quick Start

### Build

```bash
mvn clean package
```

### Run Demo (All-in-one)

```bash
java -jar target/mini-query-engine-1.0.0.jar demo
```

### Run Distributed Mode

Terminal 1 - Start Coordinator:
```bash
java -jar target/mini-query-engine-1.0.0.jar coordinator 8080
```

Terminal 2-4 - Start Workers:
```bash
java -jar target/mini-query-engine-1.0.0.jar worker localhost 9001 localhost 8080
java -jar target/mini-query-engine-1.0.0.jar worker localhost 9002 localhost 8080
java -jar target/mini-query-engine-1.0.0.jar worker localhost 9003 localhost 8080
```

## Example Queries

```sql
-- Simple select
SELECT * FROM orders

-- Filter
SELECT city, amount FROM orders WHERE amount > 200

-- Aggregation with GROUP BY
SELECT city, COUNT(*) AS count, SUM(amount) AS total 
FROM orders 
WHERE status = 'completed' 
GROUP BY city
```

## Execution Flow

1. **Parse**: SQL → Tokens → AST
2. **Plan**: AST → DAG of execution stages
3. **Distribute**: Create tasks for each data partition
4. **Execute**: Workers process tasks in parallel
5. **Aggregate**: Combine results from all workers
6. **Return**: Final result to client

## Fault Tolerance

- Workers send heartbeats every 3 seconds
- Coordinator marks worker DEAD after 10s timeout
- Tasks from dead workers are automatically reassigned
- Failed tasks retry up to 3 times

## Key Concepts Demonstrated

| Concept | Implementation |
|---------|----------------|
| Multi-threaded Java | Coordinator managing concurrent workers |
| Distributed coordination | Task scheduling without external framework |
| Fault detection | Heartbeat-based health monitoring |
| DAG execution | Stage-based query planning (like Spark) |
| Network programming | Java sockets for coordinator-worker communication |

## Resume Bullet Point

> Built a distributed SQL query engine in Java — query parser, DAG-based execution planner, coordinator-worker architecture with heartbeat-based fault detection and automatic task reassignment on worker failure

## Technologies

- Java 17
- Maven
- SLF4J + Logback (logging)
- Gson (JSON serialization)
- JUnit 5 (testing)

## License

MIT
