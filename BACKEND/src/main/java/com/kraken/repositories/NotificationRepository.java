package com.kraken.repositories;

import com.kraken.models.Notification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import java.util.List;
// import java.util.Optional;
import java.util.Optional;
/**
 * Este repositorio facilita la gestión de notificaciones de manera estructurada, permitiendo consultas específicas por usuario o ejecución de prueba, así como
 * operaciones de actualización masiva (marcar como leídas) y borrado lógico.
 */

@Repository
public interface NotificationRepository extends JpaRepository<Notification, String> {

    List<Notification> findByUserIdAndDeletedAtIsNull(String userId);
    
    List<Notification> findByUserIdAndIsReadAndDeletedAtIsNull(String userId, boolean isRead);

    Optional <Notification> findByIdAndDeletedAtIsNull(String id);
    
    List<Notification> findByTestExecutionIdAndDeletedAtIsNull(String testExecutionId);

    List<Notification> findByUserIdAndIsReadFalseAndDeletedAtIsNull(String userId);

    @Modifying
    @Query("UPDATE Notification n SET n.isRead = true WHERE n.userId = :userId AND n.isRead = false")
    void markAllAsRead(String userId);

    @Modifying
    @Query("UPDATE Notification n SET n.deletedAt = CURRENT_TIMESTAMP WHERE n.id = :id")
    void softDelete(String id);
}
