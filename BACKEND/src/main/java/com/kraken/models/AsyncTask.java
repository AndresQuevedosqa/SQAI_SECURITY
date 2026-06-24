package com.kraken.models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * Tarea asíncrona genérica para envolver llamadas lentas a n8n (similitud,
 * priorización) que exceden el timeout fijo de 45s del Azure SWA Linked Backend
 * (BUG-04). El cliente hace submit (202 + id) y luego polling del estado.
 *
 * <p>Getters/setters explícitos a propósito (sin Lombok) para evitar cualquier
 * ambigüedad en el build.
 */
@Entity
@Table(name = "async_task")
public class AsyncTask {

    @Id
    @Column(name = "id", length = 36)
    private String id;

    @Column(name = "task_type", nullable = false, length = 40)
    private String taskType;

    @Column(name = "status", nullable = false, length = 20)
    private String status;

    @Column(name = "result", columnDefinition = "LONGTEXT")
    private String result;

    @Column(name = "error_message", length = 2000)
    private String errorMessage;

    @Column(name = "created_by", length = 36)
    private String createdBy;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "started_at")
    private LocalDateTime startedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getTaskType() { return taskType; }
    public void setTaskType(String taskType) { this.taskType = taskType; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getResult() { return result; }
    public void setResult(String result) { this.result = result; }

    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }

    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getStartedAt() { return startedAt; }
    public void setStartedAt(LocalDateTime startedAt) { this.startedAt = startedAt; }

    public LocalDateTime getCompletedAt() { return completedAt; }
    public void setCompletedAt(LocalDateTime completedAt) { this.completedAt = completedAt; }
}
