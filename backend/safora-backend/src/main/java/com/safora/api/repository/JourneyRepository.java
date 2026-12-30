package com.safora.api.repository;

import com.safora.api.model.Journey;
import com.safora.api.model.JourneyStatus;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface JourneyRepository extends JpaRepository<Journey, Long> {

	Optional<Journey> findFirstByUserIdAndStatusOrderByStartedAtDesc(Long userId, JourneyStatus status);

	Optional<Journey> findByIdAndUserId(Long id, Long userId);

	Optional<Journey> findByShareCode(String shareCode);
}
