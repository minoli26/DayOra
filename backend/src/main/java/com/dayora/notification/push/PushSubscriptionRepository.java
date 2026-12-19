package com.dayora.notification.push;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

public interface PushSubscriptionRepository extends JpaRepository<PushSubscription, UUID> {

    List<PushSubscription> findByUserId(UUID userId);

    @Modifying
    @Query("delete from PushSubscription s where s.endpoint = :endpoint")
    void deleteEndpoint(String endpoint);

    @Modifying
    @Query("delete from PushSubscription s where s.endpoint = :endpoint and s.userId = :userId")
    void deleteOwn(UUID userId, String endpoint);
}
