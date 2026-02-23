package com.queryengine.util;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Simple logger implementation without external dependencies.
 */
public class SimpleLogger {
    
    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("HH:mm:ss.SSS");
    
    private final String name;
    
    public SimpleLogger(String name) {
        this.name = name;
    }
    
    public SimpleLogger(Class<?> clazz) {
        this.name = clazz.getSimpleName();
    }
    
    public void info(String message, Object... args) {
        log("INFO", message, args);
    }
    
    public void debug(String message, Object... args) {
        log("DEBUG", message, args);
    }
    
    public void warn(String message, Object... args) {
        log("WARN", message, args);
    }
    
    public void error(String message, Object... args) {
        log("ERROR", message, args);
    }
    
    public void error(String message, Throwable t) {
        log("ERROR", message);
        t.printStackTrace(System.err);
    }
    
    private void log(String level, String message, Object... args) {
        String timestamp = LocalDateTime.now().format(FORMATTER);
        String thread = Thread.currentThread().getName();
        String formattedMessage = formatMessage(message, args);
        System.out.printf("%s [%s] %-5s %s - %s%n", timestamp, thread, level, name, formattedMessage);
    }
    
    private String formatMessage(String message, Object... args) {
        if (args == null || args.length == 0) {
            return message;
        }
        
        StringBuilder sb = new StringBuilder();
        int argIndex = 0;
        int i = 0;
        
        while (i < message.length()) {
            if (i < message.length() - 1 && message.charAt(i) == '{' && message.charAt(i + 1) == '}') {
                if (argIndex < args.length) {
                    sb.append(args[argIndex++]);
                } else {
                    sb.append("{}");
                }
                i += 2;
            } else {
                sb.append(message.charAt(i));
                i++;
            }
        }
        
        return sb.toString();
    }
    
    public static SimpleLogger getLogger(Class<?> clazz) {
        return new SimpleLogger(clazz);
    }
}
