package com.subscript.subscription.service.service.interfaces;

import com.subscript.subscription.api.model.AuditLog;
import java.util.List;

public interface AuditLogService {
    List<AuditLog> getAllLogs();
    /** All logs (newest first) filtered by the optional action / entityType / userId. */
    List<AuditLog> getLogs(String action, String entityType, Integer userId);
    AuditLog log(Integer userId, String action, String entityType, Integer entityId, String description);
    List<AuditLog> getLogsByUser(Integer userId);
    AuditLog getLogById(Integer id);
    void deleteLog(Integer id);
}
