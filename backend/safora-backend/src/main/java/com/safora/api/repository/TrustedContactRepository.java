package com.safora.api.repository;

import com.safora.api.model.TrustedContact;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TrustedContactRepository extends JpaRepository<TrustedContact, Long> {

	List<TrustedContact> findAllByUserIdOrderByIdAsc(Long userId);

	Optional<TrustedContact> findByIdAndUserId(Long id, Long userId);
}
