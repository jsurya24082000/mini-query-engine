package com.queryengine.network;

import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;

/**
 * Message format for communication between coordinator and workers.
 */
public class Message implements Serializable {
    
    private static final long serialVersionUID = 1L;
    
    public enum Type {
        // Worker registration
        WORKER_REGISTER,
        WORKER_REGISTERED,
        WORKER_DEREGISTER,
        
        // Heartbeat
        HEARTBEAT,
        HEARTBEAT_ACK,
        
        // Task management
        TASK_ASSIGN,
        TASK_ACCEPT,
        TASK_COMPLETE,
        TASK_FAILED,
        TASK_PROGRESS,
        
        // Data transfer
        DATA_REQUEST,
        DATA_RESPONSE,
        
        // Control
        SHUTDOWN,
        ERROR
    }
    
    private final Type type;
    private final long timestamp;
    private final Map<String, String> data;
    
    public Message(Type type) {
        this.type = type;
        this.timestamp = System.currentTimeMillis();
        this.data = new HashMap<>();
    }
    
    public Type getType() {
        return type;
    }
    
    public long getTimestamp() {
        return timestamp;
    }
    
    public Map<String, String> getData() {
        return data;
    }
    
    public void setData(String key, String value) {
        if (value != null) {
            data.put(key, value);
        }
    }
    
    public String getData(String key) {
        return data.get(key);
    }
    
    public String toJson() {
        StringBuilder sb = new StringBuilder();
        sb.append("{\"type\":\"").append(type.name()).append("\"");
        sb.append(",\"timestamp\":").append(timestamp);
        sb.append(",\"data\":{");
        int i = 0;
        for (Map.Entry<String, String> entry : data.entrySet()) {
            if (i > 0) sb.append(",");
            sb.append("\"").append(escapeJson(entry.getKey())).append("\":\"")
              .append(escapeJson(entry.getValue())).append("\"");
            i++;
        }
        sb.append("}}");
        return sb.toString();
    }
    
    private static String escapeJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r");
    }
    
    public static Message fromJson(String json) {
        // Simple JSON parser for our message format
        try {
            String typeStr = extractValue(json, "type");
            Type type = Type.valueOf(typeStr);
            Message msg = new Message(type);
            
            // Extract data map
            int dataStart = json.indexOf("\"data\":{");
            if (dataStart >= 0) {
                int dataEnd = json.lastIndexOf("}");
                String dataSection = json.substring(dataStart + 8, dataEnd);
                
                // Parse key-value pairs
                int pos = 0;
                while (pos < dataSection.length()) {
                    int keyStart = dataSection.indexOf("\"", pos);
                    if (keyStart < 0) break;
                    int keyEnd = dataSection.indexOf("\"", keyStart + 1);
                    if (keyEnd < 0) break;
                    String key = dataSection.substring(keyStart + 1, keyEnd);
                    
                    int valueStart = dataSection.indexOf("\"", keyEnd + 2);
                    if (valueStart < 0) break;
                    int valueEnd = findClosingQuote(dataSection, valueStart + 1);
                    if (valueEnd < 0) break;
                    String value = unescapeJson(dataSection.substring(valueStart + 1, valueEnd));
                    
                    msg.setData(key, value);
                    pos = valueEnd + 1;
                }
            }
            
            return msg;
        } catch (Exception e) {
            throw new RuntimeException("Failed to parse JSON: " + json, e);
        }
    }
    
    private static int findClosingQuote(String s, int start) {
        for (int i = start; i < s.length(); i++) {
            if (s.charAt(i) == '"' && (i == 0 || s.charAt(i - 1) != '\\')) {
                return i;
            }
        }
        return -1;
    }
    
    private static String extractValue(String json, String key) {
        String search = "\"" + key + "\":\"";
        int start = json.indexOf(search);
        if (start < 0) return null;
        start += search.length();
        int end = json.indexOf("\"", start);
        return json.substring(start, end);
    }
    
    private static String unescapeJson(String s) {
        return s.replace("\\n", "\n").replace("\\r", "\r").replace("\\\"", "\"").replace("\\\\", "\\");
    }
    
    @Override
    public String toString() {
        return String.format("Message[type=%s, data=%s]", type, data);
    }
}
