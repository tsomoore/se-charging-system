package com.bupt.charging.entity;

import lombok.Getter;
import lombok.Setter;
import javax.persistence.*;
import com.bupt.charging.config.TimeProvider;
import java.time.LocalDateTime;

@MappedSuperclass
@Getter
@Setter
public abstract class BaseEntity {

    @Column(updatable = false)
    protected LocalDateTime createdAt;

    protected LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = TimeProvider.now();
        this.updatedAt = TimeProvider.now();
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = TimeProvider.now();
    }
}
