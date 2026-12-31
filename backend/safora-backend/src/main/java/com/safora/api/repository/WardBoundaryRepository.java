package com.safora.api.repository;

import com.safora.api.model.WardBoundary;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WardBoundaryRepository extends JpaRepository<WardBoundary, Long> {

	long countByCityCode(String cityCode);

	Optional<WardBoundary> findByCityCodeAndWardName(String cityCode, String wardName);

	List<WardBoundary> findByCityCode(String cityCode);
}
