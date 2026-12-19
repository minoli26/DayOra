package com.dayora.notification.prefs;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface NotificationTypeSettingRepository extends JpaRepository<NotificationTypeSetting, UUID> {

    List<NotificationTypeSetting> findByUserId(UUID userId);

    Optional<NotificationTypeSetting> findByUserIdAndType(UUID userId, NotificationType type);
}
