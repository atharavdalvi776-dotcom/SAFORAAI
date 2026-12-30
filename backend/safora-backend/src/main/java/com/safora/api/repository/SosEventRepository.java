package com.safora.api.repository;

import com.safora.api.model.SosEvent;
import com.safora.api.model.SosStatus;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SosEventRepository extends JpaRepository<SosEvent, Long> {

	List<SosEvent> findAllByUserIdOrderByCreatedAtDesc(Long userId);

	Optional<SosEvent> findByIdAndUserId(Long id, Long userId);

	Optional<SosEvent> findFirstByUserIdAndStatusOrderByCreatedAtDesc(Long userId, SosStatus status);
}
