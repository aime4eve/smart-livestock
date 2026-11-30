package com.smartlivestock.ranch.domain.repository;

import com.smartlivestock.ranch.domain.model.MovementProfile;

import java.util.Optional;

/** Per-animal movement profiles (issue #23). */
public interface MovementProfileRepository {

    Optional<MovementProfile> findById(Long livestockId);

    MovementProfile save(MovementProfile profile);
}
