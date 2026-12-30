package com.safora.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.safora.api.config.RegionProperties;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class RegionPropertiesTest {

	@Autowired
	private RegionProperties regionProperties;

	@Test
	void puneRegionCoversMajorLocalitiesAndRejectsOutsideCoordinates() {
		assertEquals("pune", regionProperties.defaultCityCode());
		assertEquals("Pune", regionProperties.defaultCityName());

		// Hinjewadi, Viman Nagar, Katraj
		assertTrue(regionProperties.contains(18.5913, 73.7389));
		assertTrue(regionProperties.contains(18.5679, 73.9143));
		assertTrue(regionProperties.contains(18.4529, 73.8652));

		// Outside Pune (e.g., Mumbai)
		assertFalse(regionProperties.contains(19.0760, 72.8777));
	}
}
