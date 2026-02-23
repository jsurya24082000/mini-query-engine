package com.queryengine.worker;

import com.queryengine.network.Message;
import com.queryengine.planner.ExecutionStage;

import com.queryengine.util.SimpleLogger;

import java.io.*;
import java.net.Socket;
import java.util.*;
import java.util.concurrent.*;
import java.util.stream.Collectors;

/**
 * Worker node that executes tasks assigned by the coordinator.
 * Handles data scanning, filtering, projection, and aggregation.
 */
public class Worker {
    
    private static final SimpleLogger logger = SimpleLogger.getLogger(Worker.class);
    
    private static final long HEARTBEAT_INTERVAL_MS = 3000;
    
    private final String host;
    private final int port;
    private final String coordinatorHost;
    private final int coordinatorPort;
    
    private String workerId;
    private Socket socket;
    private BufferedReader reader;
    private PrintWriter writer;
    private ScheduledExecutorService scheduler;
    private ExecutorService taskExecutor;
    private volatile boolean running;
    
    public Worker(String host, int port, String coordinatorHost, int coordinatorPort) {
        this.host = host;
        this.port = port;
        this.coordinatorHost = coordinatorHost;
        this.coordinatorPort = coordinatorPort;
    }
    
    public void start() throws IOException {
        logger.info("Starting Worker on {}:{}", host, port);
        
        // Connect to coordinator
        socket = new Socket(coordinatorHost, coordinatorPort);
        reader = new BufferedReader(new InputStreamReader(socket.getInputStream()));
        writer = new PrintWriter(new OutputStreamWriter(socket.getOutputStream()), true);
        
        scheduler = Executors.newScheduledThreadPool(1);
        taskExecutor = Executors.newFixedThreadPool(4);
        running = true;
        
        // Register with coordinator
        register();
        
        // Start heartbeat
        scheduler.scheduleAtFixedRate(
            this::sendHeartbeat,
            HEARTBEAT_INTERVAL_MS,
            HEARTBEAT_INTERVAL_MS,
            TimeUnit.MILLISECONDS
        );
        
        // Start message listener
        new Thread(this::listenForMessages).start();
        
        logger.info("Worker started and registered with coordinator");
    }
    
    public void stop() {
        logger.info("Stopping Worker...");
        running = false;
        
        if (scheduler != null) {
            scheduler.shutdown();
        }
        if (taskExecutor != null) {
            taskExecutor.shutdown();
        }
        
        try {
            if (socket != null) {
                socket.close();
            }
        } catch (IOException e) {
            logger.error("Error closing socket", e);
        }
        
        logger.info("Worker stopped");
    }
    
    private void register() {
        Message message = new Message(Message.Type.WORKER_REGISTER);
        message.setData("host", host);
        message.setData("port", String.valueOf(port));
        sendMessage(message);
    }
    
    private void sendHeartbeat() {
        if (workerId != null) {
            Message message = new Message(Message.Type.HEARTBEAT);
            message.setData("workerId", workerId);
            sendMessage(message);
        }
    }
    
    private void sendMessage(Message message) {
        writer.println(message.toJson());
    }
    
    private void listenForMessages() {
        try {
            while (running) {
                String line = reader.readLine();
                if (line != null) {
                    Message message = Message.fromJson(line);
                    handleMessage(message);
                }
            }
        } catch (IOException e) {
            if (running) {
                logger.error("Error reading from coordinator", e);
            }
        }
    }
    
    private void handleMessage(Message message) {
        logger.debug("Received message: {}", message.getType());
        
        switch (message.getType()) {
            case WORKER_REGISTERED -> {
                workerId = message.getData("workerId");
                logger.info("Registered with workerId: {}", workerId);
            }
            case TASK_ASSIGN -> handleTaskAssign(message);
            case SHUTDOWN -> stop();
            default -> logger.warn("Unknown message type: {}", message.getType());
        }
    }
    
    private void handleTaskAssign(Message message) {
        String taskId = message.getData("taskId");
        String stageType = message.getData("stageType");
        String partitionPath = message.getData("partitionPath");
        String filterCondition = message.getData("filterCondition");
        String columnsStr = message.getData("columns");
        String groupByStr = message.getData("groupByColumns");
        String aggregationsStr = message.getData("aggregations");
        
        logger.info("Received task: {} type={} partition={}", taskId, stageType, partitionPath);
        
        taskExecutor.submit(() -> {
            try {
                String result = executeTask(
                    stageType, partitionPath, filterCondition,
                    columnsStr, groupByStr, aggregationsStr
                );
                
                Message response = new Message(Message.Type.TASK_COMPLETE);
                response.setData("taskId", taskId);
                response.setData("result", result);
                sendMessage(response);
                
                logger.info("Task {} completed", taskId);
                
            } catch (Exception e) {
                logger.error("Task {} failed", taskId, e);
                
                Message response = new Message(Message.Type.TASK_FAILED);
                response.setData("taskId", taskId);
                response.setData("error", e.getMessage());
                sendMessage(response);
            }
        });
    }
    
    private String executeTask(String stageType, String partitionPath, String filterCondition,
                               String columnsStr, String groupByStr, String aggregationsStr) throws Exception {
        
        ExecutionStage.StageType type = ExecutionStage.StageType.valueOf(stageType);
        
        List<String> columns = columnsStr != null ? Arrays.asList(columnsStr.split(",")) : null;
        List<String> groupByColumns = groupByStr != null ? Arrays.asList(groupByStr.split(",")) : null;
        List<String> aggregations = aggregationsStr != null ? Arrays.asList(aggregationsStr.split(",")) : null;
        
        // Read CSV data
        List<Map<String, String>> data = readCsvFile(partitionPath);
        logger.info("Read {} rows from {}", data.size(), partitionPath);
        
        // Apply filter if present
        if (filterCondition != null && !filterCondition.isEmpty()) {
            data = applyFilter(data, filterCondition);
            logger.info("After filter: {} rows", data.size());
        }
        
        // Apply projection if columns specified
        if (columns != null && !columns.isEmpty() && !columns.contains("*")) {
            data = applyProjection(data, columns);
        }
        
        // Apply aggregation if GROUP BY present
        if (groupByColumns != null && !groupByColumns.isEmpty()) {
            data = applyAggregation(data, groupByColumns, aggregations);
            logger.info("After aggregation: {} groups", data.size());
        }
        
        // Convert result to JSON
        return convertToJson(data);
    }
    
    private List<Map<String, String>> readCsvFile(String path) throws IOException {
        List<Map<String, String>> data = new ArrayList<>();
        
        try (BufferedReader br = new BufferedReader(new FileReader(path))) {
            String headerLine = br.readLine();
            if (headerLine == null) return data;
            
            String[] headers = headerLine.split(",");
            
            String line;
            while ((line = br.readLine()) != null) {
                String[] values = line.split(",", -1);
                Map<String, String> row = new HashMap<>();
                
                for (int i = 0; i < headers.length && i < values.length; i++) {
                    row.put(headers[i].trim(), values[i].trim());
                }
                
                data.add(row);
            }
        }
        
        return data;
    }
    
    private List<Map<String, String>> applyFilter(List<Map<String, String>> data, String condition) {
        // Simple filter parser: column = 'value' or column > number
        return data.stream()
            .filter(row -> evaluateCondition(row, condition))
            .collect(Collectors.toList());
    }
    
    private boolean evaluateCondition(Map<String, String> row, String condition) {
        // Parse simple conditions like "city = 'NYC'" or "amount > 100"
        condition = condition.trim();
        
        // Remove outer parentheses
        while (condition.startsWith("(") && condition.endsWith(")")) {
            condition = condition.substring(1, condition.length() - 1).trim();
        }
        
        // Handle AND
        if (condition.toUpperCase().contains(" AND ")) {
            String[] parts = condition.split("(?i) AND ");
            return Arrays.stream(parts).allMatch(p -> evaluateCondition(row, p));
        }
        
        // Handle OR
        if (condition.toUpperCase().contains(" OR ")) {
            String[] parts = condition.split("(?i) OR ");
            return Arrays.stream(parts).anyMatch(p -> evaluateCondition(row, p));
        }
        
        // Parse comparison operators
        String[] operators = {">=", "<=", "!=", "<>", "=", ">", "<"};
        
        for (String op : operators) {
            int idx = condition.indexOf(op);
            if (idx > 0) {
                String column = condition.substring(0, idx).trim();
                String value = condition.substring(idx + op.length()).trim();
                
                // Remove quotes from string values
                if (value.startsWith("'") && value.endsWith("'")) {
                    value = value.substring(1, value.length() - 1);
                }
                
                String rowValue = row.get(column);
                if (rowValue == null) return false;
                
                return compareValues(rowValue, op, value);
            }
        }
        
        return true; // Default to true if can't parse
    }
    
    private boolean compareValues(String rowValue, String operator, String compareValue) {
        try {
            // Try numeric comparison
            double rowNum = Double.parseDouble(rowValue);
            double compareNum = Double.parseDouble(compareValue);
            
            return switch (operator) {
                case "=" -> rowNum == compareNum;
                case "!=", "<>" -> rowNum != compareNum;
                case ">" -> rowNum > compareNum;
                case "<" -> rowNum < compareNum;
                case ">=" -> rowNum >= compareNum;
                case "<=" -> rowNum <= compareNum;
                default -> false;
            };
        } catch (NumberFormatException e) {
            // String comparison
            int cmp = rowValue.compareTo(compareValue);
            return switch (operator) {
                case "=" -> cmp == 0;
                case "!=", "<>" -> cmp != 0;
                case ">" -> cmp > 0;
                case "<" -> cmp < 0;
                case ">=" -> cmp >= 0;
                case "<=" -> cmp <= 0;
                default -> false;
            };
        }
    }
    
    private List<Map<String, String>> applyProjection(List<Map<String, String>> data, List<String> columns) {
        return data.stream()
            .map(row -> {
                Map<String, String> projected = new HashMap<>();
                for (String col : columns) {
                    if (row.containsKey(col)) {
                        projected.put(col, row.get(col));
                    }
                }
                return projected;
            })
            .collect(Collectors.toList());
    }
    
    private List<Map<String, String>> applyAggregation(List<Map<String, String>> data,
                                                        List<String> groupByColumns,
                                                        List<String> aggregations) {
        // Group data
        Map<String, List<Map<String, String>>> groups = data.stream()
            .collect(Collectors.groupingBy(row -> {
                return groupByColumns.stream()
                    .map(col -> row.getOrDefault(col, ""))
                    .collect(Collectors.joining("|"));
            }));
        
        // Compute aggregations for each group
        List<Map<String, String>> result = new ArrayList<>();
        
        for (Map.Entry<String, List<Map<String, String>>> entry : groups.entrySet()) {
            Map<String, String> aggregatedRow = new HashMap<>();
            List<Map<String, String>> groupRows = entry.getValue();
            
            // Add group by columns
            if (!groupRows.isEmpty()) {
                for (String col : groupByColumns) {
                    aggregatedRow.put(col, groupRows.get(0).get(col));
                }
            }
            
            // Compute aggregations
            if (aggregations != null) {
                for (String agg : aggregations) {
                    computeAggregation(aggregatedRow, groupRows, agg);
                }
            }
            
            result.add(aggregatedRow);
        }
        
        return result;
    }
    
    private void computeAggregation(Map<String, String> result, List<Map<String, String>> rows, String aggExpr) {
        // Parse aggregation expression like "COUNT(*)" or "SUM(amount)"
        String upper = aggExpr.toUpperCase();
        String alias = aggExpr;
        
        // Check for AS alias
        if (upper.contains(" AS ")) {
            int asIdx = upper.indexOf(" AS ");
            alias = aggExpr.substring(asIdx + 4).trim();
            aggExpr = aggExpr.substring(0, asIdx).trim();
            upper = aggExpr.toUpperCase();
        }
        
        if (upper.startsWith("COUNT(")) {
            result.put(alias, String.valueOf(rows.size()));
        } else if (upper.startsWith("SUM(")) {
            String col = extractColumn(aggExpr);
            double sum = rows.stream()
                .mapToDouble(r -> parseDouble(r.get(col)))
                .sum();
            result.put(alias, String.valueOf(sum));
        } else if (upper.startsWith("AVG(")) {
            String col = extractColumn(aggExpr);
            double avg = rows.stream()
                .mapToDouble(r -> parseDouble(r.get(col)))
                .average()
                .orElse(0);
            result.put(alias, String.valueOf(avg));
        } else if (upper.startsWith("MIN(")) {
            String col = extractColumn(aggExpr);
            double min = rows.stream()
                .mapToDouble(r -> parseDouble(r.get(col)))
                .min()
                .orElse(0);
            result.put(alias, String.valueOf(min));
        } else if (upper.startsWith("MAX(")) {
            String col = extractColumn(aggExpr);
            double max = rows.stream()
                .mapToDouble(r -> parseDouble(r.get(col)))
                .max()
                .orElse(0);
            result.put(alias, String.valueOf(max));
        }
    }
    
    private String extractColumn(String aggExpr) {
        int start = aggExpr.indexOf('(') + 1;
        int end = aggExpr.indexOf(')');
        return aggExpr.substring(start, end).trim();
    }
    
    private double parseDouble(String value) {
        try {
            return value != null ? Double.parseDouble(value) : 0;
        } catch (NumberFormatException e) {
            return 0;
        }
    }
    
    private String convertToJson(List<Map<String, String>> data) {
        StringBuilder sb = new StringBuilder();
        sb.append("[");
        
        for (int i = 0; i < data.size(); i++) {
            if (i > 0) sb.append(",");
            sb.append("{");
            
            Map<String, String> row = data.get(i);
            int j = 0;
            for (Map.Entry<String, String> entry : row.entrySet()) {
                if (j > 0) sb.append(",");
                sb.append("\"").append(entry.getKey()).append("\":\"").append(entry.getValue()).append("\"");
                j++;
            }
            
            sb.append("}");
        }
        
        sb.append("]");
        return sb.toString();
    }
    
    public String getWorkerId() {
        return workerId;
    }
}
