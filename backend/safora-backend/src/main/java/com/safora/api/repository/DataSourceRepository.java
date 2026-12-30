package com.safora.api.repository;

import com.safora.api.model.DataSource;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Repository for {@link DataSource} dataset metadata records.
 */
public interface DataSourceRepository extends JpaRepository<DataSource, Long> {

	Optional<DataSource> findByCode(String code);
}
