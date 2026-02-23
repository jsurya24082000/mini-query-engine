package com.queryengine.coordinator;

import com.queryengine.parser.Lexer;
import com.queryengine.parser.Parser;
import com.queryengine.parser.Token;
import com.queryengine.parser.ast.SelectStatement;
import com.queryengine.planner.ExecutionPlan;
import com.queryengine.planner.ExecutionStage;
import com.queryengine.planner.QueryPlanner;
import com.queryengine.network.Message;
import com.queryengine.network.NetworkServer;

import com.queryengine.util.SimpleLogger;

import java.io.File;
import java.util.*;
import java.util.concurrent.*;
import java.util.stream.Collectors;

/**
 * Coordinator node that manages query execution across workers.
 * Handles query parsing, planning, task distribution, and fault tolerance.
 */
public class Coordinator {
    
    private static final SimpleLogger logger = SimpleLogger.getLogger(Coordinator.class);
    
    private static final long HEARTBEAT_TIMEOUT_MS = 10000; // 10 seconds
    private static final long HEARTBEAT_CHECK_INTERVAL_MS = 3000; // 3 seconds
    private static final int MAX_TASK_RETRIES = 3;
    
    private final int port;
    private final QueryPlanner planner;
    private final Map<String, WorkerInfo> workers;
    private final Map<String, Task> tasks;
    private final Map<String, ExecutionPlan> activePlans;
    private final Map<String, List<String>> planResults;
    private final BlockingQueue<Task> pendingTasks;
    
    private NetworkServer server;
    private ScheduledExecutorService scheduler;
    private ExecutorService taskExecutor;
    private volatile boolean running;
    
    public Coordinator(int port) {
        this.port = port;
        this.planner = new QueryPlanner();
        this.workers = new ConcurrentHashMap<>();
        this.tasks = new ConcurrentHashMap<>();
        this.activePlans = new ConcurrentHashMap<>();
        this.planResults = new ConcurrentHashMap<>();
        this.pendingTasks = new LinkedBlockingQueue<>();
        this.running = false;
    }
    
    public void start() throws Exception {
        logger.info("Starting Coordinator on port {}", port);
        
        server = new NetworkServer(port, this::handleMessage);
        server.start();
        
        scheduler = Executors.newScheduledThreadPool(2);
        taskExecutor = Executors.newFixedThreadPool(4);
        
        // Start heartbeat checker
        scheduler.scheduleAtFixedRate(
            this::checkWorkerHeartbeats,
            HEARTBEAT_CHECK_INTERVAL_MS,
            HEARTBEAT_CHECK_INTERVAL_MS,
            TimeUnit.MILLISECONDS
        );
        
        // Start task scheduler
        scheduler.scheduleAtFixedRate(
            this::schedulePendingTasks,
            1000,
            500,
            TimeUnit.MILLISECONDS
        );
        
        running = true;
        logger.info("Coordinator started successfully");
    }
    
    public void stop() {
        logger.info("Stopping Coordinator...");
        running = false;
        
        if (scheduler != null) {
            scheduler.shutdown();
        }
        if (taskExecutor != null) {
            taskExecutor.shutdown();
        }
        if (server != null) {
            server.stop();
        }
        
        logger.info("Coordinator stopped");
    }
    
    /**
     * Execute a SQL query and return results.
     */
    public CompletableFuture<List<String>> executeQuery(String sql, String dataPath) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                logger.info("Executing query: {}", sql);
                
                // Parse query
                Lexer lexer = new Lexer(sql);
                List<Token> tokens = lexer.tokenize();
                Parser parser = new Parser(tokens);
                SelectStatement statement = parser.parse();
                
                logger.info("Parsed AST: {}", statement);
                
                // Create execution plan
                ExecutionPlan plan = planner.createPlan(statement);
                activePlans.put(plan.getPlanId(), plan);
                planResults.put(plan.getPlanId(), new CopyOnWriteArrayList<>());
                
                logger.info("Created execution plan:\n{}", plan);
                
                // Create tasks for each partition
                List<String> partitions = getDataPartitions(dataPath);
                logger.info("Found {} data partitions", partitions.size());
                
                for (ExecutionStage stage : plan.getStages()) {
                    if (stage.getType() == ExecutionStage.StageType.SCAN) {
                        for (int i = 0; i < partitions.size(); i++) {
                            Task task = new Task(plan.getPlanId(), stage, i, partitions.get(i));
                            tasks.put(task.getTaskId(), task);
                            pendingTasks.offer(task);
                        }
                    }
                }
                
                // Wait for all tasks to complete
                waitForPlanCompletion(plan.getPlanId());
                
                return planResults.get(plan.getPlanId());
                
            } catch (Exception e) {
                logger.error("Query execution failed", e);
                throw new RuntimeException("Query execution failed: " + e.getMessage(), e);
            }
        }, taskExecutor);
    }
    
    private List<String> getDataPartitions(String dataPath) {
        List<String> partitions = new ArrayList<>();
        File dir = new File(dataPath);
        
        if (dir.isDirectory()) {
            File[] files = dir.listFiles((d, name) -> name.endsWith(".csv"));
            if (files != null) {
                for (File file : files) {
                    partitions.add(file.getAbsolutePath());
                }
            }
        } else if (dir.isFile()) {
            partitions.add(dataPath);
        }
        
        if (partitions.isEmpty()) {
            partitions.add(dataPath); // Fallback
        }
        
        return partitions;
    }
    
    private void waitForPlanCompletion(String planId) {
        long startTime = System.currentTimeMillis();
        long timeout = 60000; // 60 seconds
        
        while (System.currentTimeMillis() - startTime < timeout) {
            List<Task> planTasks = tasks.values().stream()
                .filter(t -> t.getPlanId().equals(planId))
                .collect(Collectors.toList());
            
            boolean allComplete = planTasks.stream()
                .allMatch(t -> t.getStatus() == Task.Status.COMPLETED || 
                              t.getStatus() == Task.Status.FAILED);
            
            if (allComplete) {
                logger.info("Plan {} completed", planId);
                return;
            }
            
            try {
                Thread.sleep(100);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        
        logger.warn("Plan {} timed out", planId);
    }
    
    private void handleMessage(Message message, String clientId) {
        logger.debug("Received message: {} from {}", message.getType(), clientId);
        
        switch (message.getType()) {
            case WORKER_REGISTER -> handleWorkerRegister(message, clientId);
            case HEARTBEAT -> handleHeartbeat(message, clientId);
            case TASK_COMPLETE -> handleTaskComplete(message);
            case TASK_FAILED -> handleTaskFailed(message);
            default -> logger.warn("Unknown message type: {}", message.getType());
        }
    }
    
    private void handleWorkerRegister(Message message, String clientId) {
        String host = message.getData().get("host");
        int workerPort = Integer.parseInt(message.getData().get("port"));
        
        WorkerInfo worker = new WorkerInfo(host, workerPort);
        workers.put(worker.getWorkerId(), worker);
        
        // Register the worker-to-client mapping for task routing
        server.registerWorker(worker.getWorkerId(), clientId);
        
        logger.info("Worker registered: {}", worker);
        
        // Send registration confirmation
        Message response = new Message(Message.Type.WORKER_REGISTERED);
        response.setData("workerId", worker.getWorkerId());
        server.sendMessage(clientId, response);
    }
    
    private void handleHeartbeat(Message message, String clientId) {
        String workerId = message.getData().get("workerId");
        WorkerInfo worker = workers.get(workerId);
        
        if (worker != null) {
            worker.updateHeartbeat();
            worker.setStatus(WorkerInfo.Status.ACTIVE);
        }
    }
    
    private void handleTaskComplete(Message message) {
        String taskId = message.getData().get("taskId");
        String result = message.getData().get("result");
        
        Task task = tasks.get(taskId);
        if (task != null) {
            task.complete(result);
            
            WorkerInfo worker = workers.get(task.getAssignedWorkerId());
            if (worker != null) {
                worker.decrementActiveTasks();
                worker.incrementCompletedTasks();
            }
            
            // Store result
            List<String> results = planResults.get(task.getPlanId());
            if (results != null && result != null) {
                results.add(result);
            }
            
            logger.info("Task completed: {}", task);
        }
    }
    
    private void handleTaskFailed(Message message) {
        String taskId = message.getData().get("taskId");
        String error = message.getData().get("error");
        
        Task task = tasks.get(taskId);
        if (task != null) {
            task.fail(error);
            
            WorkerInfo worker = workers.get(task.getAssignedWorkerId());
            if (worker != null) {
                worker.decrementActiveTasks();
                worker.incrementFailedTasks();
            }
            
            logger.warn("Task failed: {} - {}", task, error);
            
            // Retry if under limit
            if (task.getRetryCount() < MAX_TASK_RETRIES) {
                task.resetForRetry();
                pendingTasks.offer(task);
                logger.info("Retrying task: {} (attempt {})", task, task.getRetryCount());
            }
        }
    }
    
    private void checkWorkerHeartbeats() {
        for (WorkerInfo worker : workers.values()) {
            if (!worker.isAlive(HEARTBEAT_TIMEOUT_MS) && worker.getStatus() != WorkerInfo.Status.DEAD) {
                logger.warn("Worker {} missed heartbeat, marking as DEAD", worker);
                worker.setStatus(WorkerInfo.Status.DEAD);
                
                // Reassign tasks from dead worker
                reassignTasksFromWorker(worker.getWorkerId());
            }
        }
    }
    
    private void reassignTasksFromWorker(String workerId) {
        List<Task> workerTasks = tasks.values().stream()
            .filter(t -> workerId.equals(t.getAssignedWorkerId()))
            .filter(t -> t.getStatus() == Task.Status.ASSIGNED || t.getStatus() == Task.Status.RUNNING)
            .collect(Collectors.toList());
        
        for (Task task : workerTasks) {
            logger.info("Reassigning task {} from dead worker {}", task.getTaskId(), workerId);
            task.resetForRetry();
            pendingTasks.offer(task);
        }
    }
    
    private void schedulePendingTasks() {
        List<WorkerInfo> availableWorkers = workers.values().stream()
            .filter(w -> w.getStatus() == WorkerInfo.Status.ACTIVE)
            .filter(w -> w.getActiveTasks() < 4) // Max 4 concurrent tasks per worker
            .collect(Collectors.toList());
        
        if (availableWorkers.isEmpty()) {
            return;
        }
        
        int workerIndex = 0;
        while (!pendingTasks.isEmpty() && workerIndex < availableWorkers.size()) {
            Task task = pendingTasks.poll();
            if (task == null) break;
            
            WorkerInfo worker = availableWorkers.get(workerIndex % availableWorkers.size());
            assignTaskToWorker(task, worker);
            workerIndex++;
        }
    }
    
    private void assignTaskToWorker(Task task, WorkerInfo worker) {
        task.assignTo(worker.getWorkerId());
        worker.incrementActiveTasks();
        
        Message message = new Message(Message.Type.TASK_ASSIGN);
        message.setData("taskId", task.getTaskId());
        message.setData("stageType", task.getStage().getType().name());
        message.setData("partitionPath", task.getDataPartitionPath());
        message.setData("filterCondition", task.getStage().getFilterCondition());
        
        if (task.getStage().getColumns() != null) {
            message.setData("columns", String.join(",", task.getStage().getColumns()));
        }
        if (task.getStage().getGroupByColumns() != null) {
            message.setData("groupByColumns", String.join(",", task.getStage().getGroupByColumns()));
        }
        if (task.getStage().getAggregations() != null) {
            message.setData("aggregations", String.join(",", task.getStage().getAggregations()));
        }
        
        server.sendToWorker(worker.getWorkerId(), message);
        logger.info("Assigned {} to {}", task, worker);
    }
    
    public Map<String, WorkerInfo> getWorkers() {
        return Collections.unmodifiableMap(workers);
    }
    
    public Map<String, Task> getTasks() {
        return Collections.unmodifiableMap(tasks);
    }
    
    public int getActiveWorkerCount() {
        return (int) workers.values().stream()
            .filter(w -> w.getStatus() == WorkerInfo.Status.ACTIVE)
            .count();
    }
}
