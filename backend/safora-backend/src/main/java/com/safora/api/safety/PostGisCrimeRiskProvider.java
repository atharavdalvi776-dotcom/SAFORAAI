package com.safora.api.safety;

import com.safora.api.dto.RoadSegmentResponse.CoordinatePoint;
import com.safora.api.model.CrimeRecord;
import com.safora.api.model.RoadSegment;
import com.safora.api.repository.CrimeRecordRepository;
import com.safora.api.routing.RoutingProvider.RawRouteCandidate;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * Computes evidence-based crime-risk scores from imported PostGIS {@link CrimeRecord} data.
 * Never assumes an area is safe when no crime dataset has been imported for the city.
 */
@Component("postGisCrimeRiskProvider")
public class PostGisCrimeRiskProvider implements RiskAssessmentProvider {

	private static final double CORRIDOR_BUFFER_METERS = 250.0;
	private final CrimeRecordRepository crimeRecordRepository;

	public PostGisCrimeRiskProvider(CrimeRecordRepository crimeRecordRepository) {
		this.crimeRecordRepository = crimeRecordRepository;
	}

	@Override
	public RiskAssessment assessRoute(
			String cityCode,
			RawRouteCandidate route,
			List<RoadSegment> intersectingRoads,
			int nearbyStreetlightsCount) {
		long totalCityRecords = crimeRecordRepository.countByCityCode(cityCode);
		if (totalCityRecords == 0) {
			return RiskAssessment.unavailable("No crime-risk dataset has been imported for this city.");
		}
		if (route.geometry() == null || route.geometry().size() < 2) {
			return RiskAssessment.unavailable("Route geometry unavailable for crime-risk evaluation.");
		}

		String lineWkt = toLineStringWkt(route.geometry());
		List<CrimeRecord> nearby = crimeRecordRepository.findWithinRouteCorridor(
				cityCode, lineWkt, CORRIDOR_BUFFER_METERS);

		int incidentCount = nearby.size();
		int weightedSeveritySum = nearby.stream().mapToInt(CrimeRecord::getSeverityWeight).sum();
		double distanceKm = Math.max(0.5, route.distanceMeters() / 1000.0);
		double severityPerKm = weightedSeveritySum / distanceKm;

		// 100 = 0 nearby incidents in a city with imported crime data;
		// decreases proportionally with severity density per km, bounded to [10, 100].
		int score = (int) Math.round(Math.max(10.0, Math.min(100.0, 100.0 - (severityPerKm * 8.0))));

		String note = incidentCount == 0
				? String.format(Locale.ROOT,
						"0 recorded incidents within 250m (checked %d city crime records).", totalCityRecords)
				: String.format(Locale.ROOT,
						"%d recorded crime incident(s) (weighted severity %d) within 250m of route.",
						incidentCount, weightedSeveritySum);

		return new RiskAssessment(true, score, "postgis-crime-records-v1", note);
	}

	private String toLineStringWkt(List<CoordinatePoint> points) {
		String coords = points.stream()
				.map(p -> String.format(Locale.ROOT, "%.7f %.7f", p.longitude(), p.latitude()))
				.collect(Collectors.joining(", "));
		return "LINESTRING(" + coords + ")";
	}
}
