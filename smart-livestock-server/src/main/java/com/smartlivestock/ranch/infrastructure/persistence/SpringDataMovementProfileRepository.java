package com.smartlivestock.ranch.infrastructure.persistence;

import com.smartlivestock.ranch.infrastructure.persistence.entity.MovementProfileJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SpringDataMovementProfileRepository
        extends JpaRepository<MovementProfileJpaEntity, Long> {
}
