import 'package:latlong2/latlong.dart';

class SafetyFactors {
  const SafetyFactors({
    this.streetlightCoverage,
    this.roadCharacteristics,
    this.crimeRisk,
    this.emergencyAccess,
  });

  final int? streetlightCoverage;
  final int? roadCharacteristics;
  final int? crimeRisk;
  final int? emergencyAccess;

  factory SafetyFactors.fromJson(Map<String, dynamic> json) {
    return SafetyFactors(
      streetlightCoverage: (json['streetlightCoverage'] as num?)?.toInt(),
      roadCharacteristics: (json['roadCharacteristics'] as num?)?.toInt(),
      crimeRisk: (json['crimeRisk'] as num?)?.toInt(),
      emergencyAccess: (json['emergencyAccess'] as num?)?.toInt(),
    );
  }
}

class ScoredRoute {
  const ScoredRoute({
    required this.routeIndex,
    required this.categories,
    required this.travelMode,
    required this.distanceMeters,
    required this.durationSeconds,
    required this.geometry,
    required this.streetNames,
    required this.safetyScore,
    required this.confidence,
    this.classification,
    required this.factors,
    required this.explanation,
    required this.missingDataNotices,
  });

  final int routeIndex;
  final List<String> categories;
  final String travelMode;
  final double distanceMeters;
  final double durationSeconds;
  final List<LatLng> geometry;
  final List<String> streetNames;
  final int safetyScore;
  final String confidence;
  final String? classification;
  final SafetyFactors factors;
  final List<String> explanation;
  final List<String> missingDataNotices;

  factory ScoredRoute.fromJson(Map<String, dynamic> json) {
    final rawGeometry = (json['geometry'] as List<dynamic>? ?? const []);
    final points = rawGeometry
        .map((item) => LatLng(
              (item['latitude'] as num).toDouble(),
              (item['longitude'] as num).toDouble(),
            ))
        .toList();

    return ScoredRoute(
      routeIndex: (json['routeIndex'] as num).toInt(),
      categories: (json['categories'] as List<dynamic>? ?? const [])
          .map((e) => e.toString())
          .toList(),
      travelMode: json['travelMode'] as String? ?? 'WALKING',
      distanceMeters: (json['distanceMeters'] as num).toDouble(),
      durationSeconds: (json['durationSeconds'] as num).toDouble(),
      geometry: points,
      streetNames: (json['streetNames'] as List<dynamic>? ?? const [])
          .map((e) => e.toString())
          .toList(),
      safetyScore: (json['safetyScore'] as num).toInt(),
      confidence: json['confidence'] as String? ?? 'INSUFFICIENT_DATA',
      classification: json['classification'] as String?,
      factors: SafetyFactors.fromJson(
          Map<String, dynamic>.from(json['factors'] as Map? ?? const {})),
      explanation: (json['explanation'] as List<dynamic>? ?? const [])
          .map((e) => e.toString())
          .toList(),
      missingDataNotices:
          (json['missingDataNotices'] as List<dynamic>? ?? const [])
              .map((e) => e.toString())
              .toList(),
    );
  }
}

class RouteComparison {
  const RouteComparison({
    required this.cityCode,
    required this.travelMode,
    required this.provider,
    required this.disclaimer,
    required this.fastestRoute,
    required this.safestRoute,
    required this.balancedRoute,
    required this.allRoutes,
  });

  final String cityCode;
  final String travelMode;
  final String provider;
  final String disclaimer;
  final ScoredRoute fastestRoute;
  final ScoredRoute safestRoute;
  final ScoredRoute balancedRoute;
  final List<ScoredRoute> allRoutes;

  factory RouteComparison.fromJson(Map<String, dynamic> json) {
    return RouteComparison(
      cityCode: json['cityCode'] as String? ?? 'pune',
      travelMode: json['travelMode'] as String? ?? 'WALKING',
      provider: json['provider'] as String? ?? 'OSRM',
      disclaimer: json['disclaimer'] as String? ?? '',
      fastestRoute:
          ScoredRoute.fromJson(json['fastestRoute'] as Map<String, dynamic>),
      safestRoute:
          ScoredRoute.fromJson(json['safestRoute'] as Map<String, dynamic>),
      balancedRoute:
          ScoredRoute.fromJson(json['balancedRoute'] as Map<String, dynamic>),
      allRoutes: (json['allRoutes'] as List<dynamic>? ?? const [])
          .map((e) => ScoredRoute.fromJson(e as Map<String, dynamic>))
          .toList(),
    );
  }
}
