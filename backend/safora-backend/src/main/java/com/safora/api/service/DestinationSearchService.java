package com.safora.api.service;

import com.safora.api.client.NominatimGeocodingClient;
import com.safora.api.config.RegionProperties;
import com.safora.api.dto.GeocodingResult;
import com.safora.api.repository.EmergencyPoiRepository;
import com.safora.api.repository.EmergencyPoiRepository.NamedPlaceCandidate;
import com.safora.api.repository.RoadSegmentRepository;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Service;

/**
 * Destination search service with spelling-tolerance and local PostGIS fallback.
 * Queries Nominatim first; when no exact matches are returned, corrects likely
 * Pune locality typos and searches local POIs and road names for related places.
 */
@Service
public class DestinationSearchService {

	private static final List<String> PUNE_LOCALITIES = List.of(
			"Hinjewadi", "Wakad", "Baner", "Aundh", "Kothrud", "Viman Nagar",
			"Shivajinagar", "Deccan", "Koregaon Park", "Hadapsar", "Swargate",
			"Katraj", "Karve Nagar", "Warje", "Bavdhan", "Pashan", "Yerawada",
			"Bibwewadi", "Dhankawadi", "Kondhwa", "Wanowrie", "Kharadi",
			"Magarpatta", "Pimpri", "Chinchwad", "Camp", "Sinhagad Road",
			"FC Road", "JM Road", "Bhosari", "Nigdi", "Kalyani Nagar");

	private final NominatimGeocodingClient geocodingClient;
	private final EmergencyPoiRepository emergencyPoiRepository;
	private final RoadSegmentRepository roadSegmentRepository;
	private final RegionProperties regionProperties;

	public DestinationSearchService(
			NominatimGeocodingClient geocodingClient,
			EmergencyPoiRepository emergencyPoiRepository,
			RoadSegmentRepository roadSegmentRepository,
			RegionProperties regionProperties) {
		this.geocodingClient = geocodingClient;
		this.emergencyPoiRepository = emergencyPoiRepository;
		this.roadSegmentRepository = roadSegmentRepository;
		this.regionProperties = regionProperties;
	}

	public List<GeocodingResult> searchPlaces(String query, int limit) {
		if (query == null || query.isBlank()) {
			return List.of();
		}
		int boundedLimit = Math.min(Math.max(limit, 1), 10);
		String trimmed = query.trim();

		List<GeocodingResult> primary = geocodingClient.search(trimmed, boundedLimit);
		if (!primary.isEmpty()) {
			return primary;
		}

		// 1. Try fuzzy-correcting against known Pune localities and retrying Nominatim once
		String bestLocality = findClosestLocality(trimmed);
		if (bestLocality != null) {
			List<GeocodingResult> corrected = geocodingClient.search(bestLocality + ", Pune", boundedLimit);
			if (!corrected.isEmpty()) {
				return corrected;
			}
		}

		// 2. Fall back to local PostGIS emergency POIs & road segments using 3-char tokens
		return searchLocalPostGisCandidates(trimmed, boundedLimit);
	}

	private String findClosestLocality(String query) {
		String normalized = normalize(query);
		if (normalized.length() < 3) {
			return null;
		}
		String best = null;
		double bestScore = 0.0;
		for (String locality : PUNE_LOCALITIES) {
			double sim = similarity(normalized, normalize(locality));
			if (sim > bestScore) {
				bestScore = sim;
				best = locality;
			}
		}
		return bestScore >= 0.60 ? best : null;
	}

	private List<GeocodingResult> searchLocalPostGisCandidates(String query, int limit) {
		String cityCode = regionProperties.defaultCityCode();
		List<String> patterns = extractSearchPatterns(query);
		Map<String, ScoredCandidate> deduped = new LinkedHashMap<>();

		for (String pattern : patterns) {
			collectCandidates(query, emergencyPoiRepository.findNamedCandidates(cityCode, pattern), deduped);
			collectCandidates(query, roadSegmentRepository.findNamedCandidates(cityCode, pattern), deduped);
		}

		String normalizedQuery = normalize(query);
		return deduped.values().stream()
				.filter(c -> c.similarity() >= 0.35 || normalize(c.result().displayName()).contains(normalizedQuery))
				.sorted(Comparator.comparingDouble(ScoredCandidate::similarity).reversed())
				.limit(limit)
				.map(ScoredCandidate::result)
				.toList();
	}

	private void collectCandidates(
			String query,
			List<NamedPlaceCandidate> rows,
			Map<String, ScoredCandidate> deduped) {
		String normQuery = normalize(query);
		for (NamedPlaceCandidate row : rows) {
			if (row.getName() == null || row.getLatitude() == null || row.getLongitude() == null) {
				continue;
			}
			String key = row.getName().toLowerCase(Locale.ROOT);
			double sim = Math.max(
					similarity(normQuery, normalize(row.getName())),
					bestTokenSimilarity(normQuery, normalize(row.getName())));
			GeocodingResult result = new GeocodingResult(
					row.getName() + ", Pune (related)",
					row.getLatitude(),
					row.getLongitude(),
					row.getPlaceType() != null ? row.getPlaceType() : "place");
			deduped.merge(key, new ScoredCandidate(result, sim),
					(a, b) -> a.similarity() >= b.similarity() ? a : b);
		}
	}

	private List<String> extractSearchPatterns(String query) {
		String clean = normalize(query).replace(" ", "");
		if (clean.length() <= 3) {
			return clean.isEmpty() ? List.of() : List.of(clean);
		}
		List<String> patterns = new ArrayList<>();
		patterns.add(clean.substring(0, 3));
		if (clean.length() >= 6) {
			patterns.add(clean.substring(clean.length() - 3));
		}
		return patterns;
	}

	private double bestTokenSimilarity(String query, String candidate) {
		double best = 0.0;
		for (String token : candidate.split("\\s+")) {
			if (!token.isEmpty()) {
				best = Math.max(best, similarity(query, token));
			}
		}
		return best;
	}

	static double similarity(String a, String b) {
		if (a.isEmpty() && b.isEmpty()) {
			return 1.0;
		}
		int maxLen = Math.max(a.length(), b.length());
		if (maxLen == 0) {
			return 0.0;
		}
		int dist = levenshtein(a, b);
		return 1.0 - ((double) dist / maxLen);
	}

	private static int levenshtein(String a, String b) {
		int[] prev = new int[b.length() + 1];
		int[] curr = new int[b.length() + 1];
		for (int j = 0; j <= b.length(); j++) {
			prev[j] = j;
		}
		for (int i = 1; i <= a.length(); i++) {
			curr[0] = i;
			for (int j = 1; j <= b.length(); j++) {
				int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
				curr[j] = Math.min(Math.min(curr[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost);
			}
			int[] tmp = prev;
			prev = curr;
			curr = tmp;
		}
		return prev[b.length()];
	}

	private String normalize(String raw) {
		return raw.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9\\s]+", " ").replaceAll("\\s+", " ").trim();
	}

	private record ScoredCandidate(GeocodingResult result, double similarity) {
	}
}
