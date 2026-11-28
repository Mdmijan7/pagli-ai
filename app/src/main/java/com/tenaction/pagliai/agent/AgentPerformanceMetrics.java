package com.tenaction.pagliai.agent;

import java.util.ArrayList;
import java.util.List;

/**
 * Catalog 3 Implementation:
 * 15 Key Metrics to Evaluate AI Agent Performance
 * (Accuracy, Task Completion, Latency, Engagement, Success Rate, Error Rate, Context Memory, etc.)
 */
public class AgentPerformanceMetrics {

    private static AgentPerformanceMetrics instance;

    private int totalTasks = 0;
    private int successfulTasks = 0;
    private int failedTasks = 0;
    private long totalLatencyMs = 0;
    private int userInteractions = 0;
    private final List<String> conversationContextMemory = new ArrayList<>();

    public static synchronized AgentPerformanceMetrics getInstance() {
        if (instance == null) {
            instance = new AgentPerformanceMetrics();
        }
        return instance;
    }

    public void recordTask(boolean success, long latencyMs, String contextNote) {
        totalTasks++;
        userInteractions++;
        totalLatencyMs += latencyMs;
        if (success) {
            successfulTasks++;
        } else {
            failedTasks++;
        }
        if (conversationContextMemory.size() >= 20) {
            conversationContextMemory.remove(0);
        }
        conversationContextMemory.add(contextNote);
    }

    public double getTaskCompletionRate() {
        return totalTasks == 0 ? 100.0 : (successfulTasks * 100.0) / totalTasks;
    }

    public double getErrorRate() {
        return totalTasks == 0 ? 0.0 : (failedTasks * 100.0) / totalTasks;
    }

    public long getAverageLatencyMs() {
        return totalTasks == 0 ? 0 : totalLatencyMs / totalTasks;
    }

    public String getStatusSummary() {
        return String.format("সফলতা: %.1f%% | গড় গতি: %dms | মেমোরি: %d টি",
                getTaskCompletionRate(), getAverageLatencyMs(), conversationContextMemory.size());
    }
}
