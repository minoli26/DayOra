package com.dayora.balance.domain;

import com.dayora.balance.math.Dimension;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.Instant;
import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;

/** Custom weights of the Life Balance Score (E26-02), in percent, adding up to 100. */
@Getter
@Setter
@Entity
@Table(name = "life_balance_settings")
@EntityListeners(AuditingEntityListener.class)
public class BalanceWeights {

    @Id
    @Column(name = "user_id")
    private UUID userId;

    private int financial = 25;
    private int productivity = 25;
    private int learning = 25;
    private int wellbeing = 25;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public Map<Dimension, Integer> asMap() {
        Map<Dimension, Integer> m = new EnumMap<>(Dimension.class);
        m.put(Dimension.FINANCIAL, financial);
        m.put(Dimension.PRODUCTIVITY, productivity);
        m.put(Dimension.LEARNING, learning);
        m.put(Dimension.WELLBEING, wellbeing);
        return m;
    }

    public static Map<Dimension, Integer> defaults() {
        return new BalanceWeights().asMap();
    }
}
