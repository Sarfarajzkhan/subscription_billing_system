package com.subscript.subscription.service.service.impl;

import com.subscript.subscription.service.service.interfaces.AuditLogService;

import com.subscript.subscription.api.model.AuditLog;
import com.subscript.subscription.api.model.User;
import com.subscript.subscription.service.repository.AuditLogRepository;
import com.subscript.subscription.service.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AuditLogServiceImpl implements AuditLogService {

    private final AuditLogRepository auditLogRepository;
    private final UserRepository userRepository;

    // Log any action — called from other services when important things happen
    public AuditLog log(Integer userId, String action, String entityType,
            Integer entityId, String description) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found: " + userId));

        AuditLog log = new AuditLog();
        log.setUser(user);
        log.setAction(action);
        log.setEntityType(entityType);
        log.setEntityId(entityId);
        log.setDescription(description);
        return auditLogRepository.save(log);
    }

    public List<AuditLog> getAllLogs() {
        return auditLogRepository.findAllByOrderByCreatedAtDesc();
    }

    // Optional filters applied over the newest-first list. A null/blank filter
    // is ignored, so GET /api/audit-logs with no params returns everything.
    public List<AuditLog> getLogs(String action, String entityType, Integer userId) {
        return auditLogRepository.findAllByOrderByCreatedAtDesc().stream()
                .filter(l -> action == null || action.isBlank()
                        || action.equalsIgnoreCase(l.getAction()))
                .filter(l -> entityType == null || entityType.isBlank()
                        || entityType.equalsIgnoreCase(l.getEntityType()))
                .filter(l -> userId == null
                        || (l.getUser() != null && userId.equals(l.getUser().getUserId())))
                .toList();
    }

    public List<AuditLog> getLogsByUser(Integer userId) {
        return auditLogRepository.findByUser_UserIdOrderByCreatedAtDesc(userId);
    }

    public AuditLog getLogById(Integer id) {
        return auditLogRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Log not found: " + id));
    }

    // Audit logs should never be deleted in a real app
    // But we add it for completeness during testing
    public void deleteLog(Integer id) {
        getLogById(id);
        auditLogRepository.deleteById(id);
    }
}