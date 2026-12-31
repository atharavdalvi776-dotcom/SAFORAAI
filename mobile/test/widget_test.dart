import 'dart:async';

import 'package:flutter/material.dart';
import 'package:flutter_map/flutter_map.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:latlong2/latlong.dart';
import 'package:provider/provider.dart';
import 'package:safora_mobile/models/geospatial_models.dart';
import 'package:safora_mobile/models/route_models.dart';
import 'package:safora_mobile/repositories/geospatial_repository.dart';
import 'package:safora_mobile/repositories/route_repository.dart';
import 'package:safora_mobile/screens/destination_search_screen.dart';
import 'package:safora_mobile/screens/map_screen.dart';
import 'package:safora_mobile/screens/navigation_status_screen.dart';
import 'package:safora_mobile/screens/route_comparison_screen.dart';
import 'package:safora_mobile/services/api_client.dart';
import 'package:safora_mobile/services/location_permission_service.dart';
import 'package:safora_mobile/state/navigation_provider.dart';
import 'package:safora_mobile/widgets/route_summary_card.dart';
import 'package:safora_mobile/widgets/safety_score_badge.dart';

class _FakeGeospatialRepository extends GeospatialRepository {
  _FakeGeospatialRepository() : super(ApiClient());

  @override
  Future<List<EmergencyPoiItem>> fetchNearbyEmergencyPois({
    required double latitude,
    required double longitude,
    double radiusMeters = 3000,
    String? category,
  }) async =>
      const [];

  @override
  Future<List<StreetlightItem>> fetchNearbyStreetlights({
    required double latitude,
    required double longitude,
    double radiusMeters = 500,
  }) async =>
      const [];

  @override
  Future<List<GeocodingPlace>> searchPlaces(String query) async {
    if (query.toLowerCase().contains('baner')) {
      return const [
        GeocodingPlace(
          displayName: 'Baner, Pune, Maharashtra',
          position: LatLng(18.5590, 73.7868),
          type: 'suburb',
        ),
      ];
    }
    return const [];
  }
}

class _FakeLocationService extends LocationPermissionService {
  _FakeLocationService({this.granted = false});

  final bool granted;
  final StreamController<LatLng> _controller =
      StreamController<LatLng>.broadcast();

  void emitPosition(LatLng pos) => _controller.add(pos);

  @override
  Stream<LatLng> positionStream({int distanceFilterMeters = 15}) =>
      _controller.stream;

  @override
  Future<LocationResult> resolveCurrentLocation() async => granted
      ? const LocationResult(
          position: LatLng(18.5308, 73.8475),
          permissionGranted: true,
          statusMessage: 'Your current location',
        )
      : const LocationResult(
          position: null,
          permissionGranted: false,
          statusMessage:
              'Location permission denied. Enable permission or choose a starting place.',
        );
}

class _FakeRouteRepository extends RouteRepository {
  _FakeRouteRepository() : super(ApiClient());

  double? lastOriginLat;
  double? lastDestLat;

  @override
  Future<RouteComparison> compareRoutes({
    required double originLat,
    required double originLng,
    required double destinationLat,
    required double destinationLng,
    String travelMode = 'WALKING',
  }) async {
    lastOriginLat = originLat;
    lastDestLat = destinationLat;
    const route = ScoredRoute(
      routeIndex: 0,
      categories: ['FASTEST', 'SAFEST', 'BALANCED'],
      travelMode: 'WALKING',
      distanceMeters: 1000,
      durationSeconds: 700,
      geometry: [],
      streetNames: ['FC Road'],
      safetyScore: 75,
      confidence: 'MEDIUM',
      factors: SafetyFactors(),
      explanation: [],
      missingDataNotices: [],
    );
    return const RouteComparison(
      cityCode: 'pune',
      travelMode: 'WALKING',
      provider: 'OpenRouteService',
      disclaimer: 'Estimates only.',
      fastestRoute: route,
      safestRoute: route,
      balancedRoute: route,
      allRoutes: [route],
    );
  }
}

void main() {
  test('RouteComparison.fromJson parses fastest, safest, and balanced routes', () {
    final json = {
      'cityCode': 'pune',
      'travelMode': 'WALKING',
      'provider': 'OSRM',
      'disclaimer': 'Estimates only.',
      'fastestRoute': {
        'routeIndex': 0,
        'categories': ['FASTEST'],
        'travelMode': 'WALKING',
        'distanceMeters': 950.0,
        'durationSeconds': 660.0,
        'geometry': [
          {'latitude': 18.5204, 'longitude': 73.8567},
          {'latitude': 18.5308, 'longitude': 73.8475},
        ],
        'streetNames': ['FC Road'],
        'safetyScore': 68,
        'confidence': 'MEDIUM',
        'factors': {
          'streetlightCoverage': 70,
          'roadCharacteristics': 80,
          'crimeRisk': null,
          'emergencyAccess': 65,
        },
        'explanation': ['Mapped streetlights available.'],
        'missingDataNotices': ['Crime-risk unavailable.'],
      },
      'safestRoute': {
        'routeIndex': 0,
        'categories': ['SAFEST'],
        'travelMode': 'WALKING',
        'distanceMeters': 950.0,
        'durationSeconds': 660.0,
        'geometry': [],
        'streetNames': [],
        'safetyScore': 68,
        'confidence': 'MEDIUM',
        'factors': {},
        'explanation': [],
        'missingDataNotices': [],
      },
      'balancedRoute': {
        'routeIndex': 0,
        'categories': ['BALANCED'],
        'travelMode': 'WALKING',
        'distanceMeters': 950.0,
        'durationSeconds': 660.0,
        'geometry': [],
        'streetNames': [],
        'safetyScore': 68,
        'confidence': 'MEDIUM',
        'factors': {},
        'explanation': [],
        'missingDataNotices': [],
      },
      'allRoutes': [],
    };

    final comparison = RouteComparison.fromJson(json);
    expect(comparison.cityCode, 'pune');
    expect(comparison.fastestRoute.safetyScore, 68);
    expect(comparison.fastestRoute.factors.crimeRisk, isNull);
    expect(comparison.fastestRoute.geometry.length, 2);
  });

  testWidgets('SafetyScoreBadge and RouteSummaryCard render route details',
      (WidgetTester tester) async {
    const route = ScoredRoute(
      routeIndex: 0,
      categories: ['SAFEST', 'BALANCED'],
      travelMode: 'WALKING',
      distanceMeters: 1200,
      durationSeconds: 900,
      geometry: [],
      streetNames: ['JM Road'],
      safetyScore: 82,
      confidence: 'MEDIUM',
      factors: SafetyFactors(streetlightCoverage: 85),
      explanation: ['Good lighting'],
      missingDataNotices: ['Crime-risk unavailable'],
    );

    var tapped = false;
    await tester.pumpWidget(
      MaterialApp(
        home: Scaffold(
          body: Column(
            children: [
              const SafetyScoreBadge(score: 82, confidence: 'MEDIUM'),
              RouteSummaryCard(route: route, onTap: () => tapped = true),
            ],
          ),
        ),
      ),
    );

    expect(find.text('82 / 100'), findsNWidgets(2));
    expect(find.text('SAFEST · BALANCED'), findsOneWidget);
    expect(find.text('Crime-risk unavailable'), findsOneWidget);

    await tester.tap(find.byType(RouteSummaryCard));
    expect(tapped, isTrue);
  });

  testWidgets(
      'MapScreen supports destination search selection and My Location fallback',
      (WidgetTester tester) async {
    final navProvider = NavigationProvider(
      RouteRepository(ApiClient()),
      _FakeGeospatialRepository(),
      _FakeLocationService(),
    );

    await tester.pumpWidget(
      ChangeNotifierProvider.value(
        value: navProvider,
        child: MaterialApp(key: UniqueKey(), home: const MapScreen()),
      ),
    );
    await tester.pump(const Duration(milliseconds: 100));
    await tester.pump(const Duration(milliseconds: 100));

    // Search for Baner and select from dropdown
    await tester.enterText(find.byType(TextField), 'Baner');
    await tester.tap(find.byTooltip('Search'));
    await tester.pumpAndSettle();

    expect(find.text('Baner, Pune, Maharashtra'), findsOneWidget);
    await tester.tap(find.text('Baner, Pune, Maharashtra'));
    await tester.pump();

    expect(navProvider.destination, const LatLng(18.5590, 73.7868));
    expect(find.byKey(const ValueKey('destination-marker')), findsOneWidget);

    // Tap My Location FAB with denied permission -> shows graceful SnackBar
    await tester.tap(find.byTooltip('My Location'));
    await tester.pump();
    expect(
      find.text(
          'Location permission denied. Enable permission or choose a starting place.'),
      findsOneWidget,
    );
  });

  testWidgets(
      'DestinationSearchScreen uses GPS origin and geocoded destination without lat/lng fields',
      (WidgetTester tester) async {
    final routeRepo = _FakeRouteRepository();
    final navProvider = NavigationProvider(
      routeRepo,
      _FakeGeospatialRepository(),
      _FakeLocationService(granted: true),
    );

    await tester.pumpWidget(
      ChangeNotifierProvider.value(
        value: navProvider,
        child: MaterialApp(
          home: const DestinationSearchScreen(),
          routes: {
            '/route-comparison': (_) => const Scaffold(body: Text('Comparison')),
          },
        ),
      ),
    );
    await tester.pumpAndSettle();

    expect(find.text('Your current location'), findsOneWidget);
    expect(find.text('Latitude'), findsNothing);
    expect(find.text('Longitude'), findsNothing);

    await tester.enterText(
      find.widgetWithText(TextField, 'Destination'),
      'Baner',
    );
    await tester.tap(find.byTooltip('Search destination'));
    await tester.pumpAndSettle();

    expect(find.text('Baner, Pune, Maharashtra'), findsOneWidget);
    await tester.tap(find.text('Baner, Pune, Maharashtra'));
    await tester.pumpAndSettle();

    await tester.tap(find.text('Find Safe Routes'));
    await tester.pumpAndSettle();

    expect(routeRepo.lastOriginLat, 18.5308);
    expect(routeRepo.lastDestLat, 18.5590);
    expect(find.text('Comparison'), findsOneWidget);
  });

  test('formatFriendlyError maps ApiException and network errors cleanly', () {
    expect(
      formatFriendlyError(ApiException(503, 'Routing engine unreachable')),
      'Service is temporarily unavailable. Please try again shortly.',
    );
    expect(
      formatFriendlyError(ApiException(400, 'Invalid email or password')),
      'Invalid email or password',
    );
    expect(
      formatFriendlyError(Exception('SocketException: Connection refused')),
      'Unable to reach the SaforaAI server. Check your connection.',
    );
  });

  testWidgets(
      'RouteComparisonScreen deduplicates recommendations and MapScreen renders all distinct polylines',
      (WidgetTester tester) async {
    const r0 = ScoredRoute(
      routeIndex: 0,
      categories: ['FASTEST', 'SAFEST', 'BALANCED'],
      travelMode: 'WALKING',
      distanceMeters: 2414,
      durationSeconds: 1738,
      geometry: [LatLng(18.5308, 73.8475), LatLng(18.5158, 73.8419)],
      streetNames: ['Ganeshkhind Road'],
      safetyScore: 35,
      confidence: 'INSUFFICIENT_DATA',
      factors: SafetyFactors(),
      explanation: [],
      missingDataNotices: ['No streetlight data'],
    );
    const r1 = ScoredRoute(
      routeIndex: 1,
      categories: [],
      travelMode: 'WALKING',
      distanceMeters: 2866,
      durationSeconds: 2063,
      geometry: [
        LatLng(18.5308, 73.8475),
        LatLng(18.5250, 73.8450),
        LatLng(18.5158, 73.8419),
      ],
      streetNames: ['Gokhale Path'],
      safetyScore: 35,
      confidence: 'INSUFFICIENT_DATA',
      factors: SafetyFactors(),
      explanation: [],
      missingDataNotices: ['No streetlight data'],
    );
    const r2 = ScoredRoute(
      routeIndex: 2,
      categories: [],
      travelMode: 'WALKING',
      distanceMeters: 2800,
      durationSeconds: 2015,
      geometry: [
        LatLng(18.5308, 73.8475),
        LatLng(18.5220, 73.8410),
        LatLng(18.5158, 73.8419),
      ],
      streetNames: ['Chaturshringi Road'],
      safetyScore: 35,
      confidence: 'INSUFFICIENT_DATA',
      factors: SafetyFactors(),
      explanation: [],
      missingDataNotices: ['No streetlight data'],
    );

    final multiRouteRepo = _MultiRouteRepository(
      const RouteComparison(
        cityCode: 'pune',
        travelMode: 'WALKING',
        provider: 'OpenRouteService',
        disclaimer: 'Estimates only.',
        fastestRoute: r0,
        safestRoute: r0,
        balancedRoute: r0,
        allRoutes: [r0, r1, r2],
      ),
    );

    final navProvider = NavigationProvider(
      multiRouteRepo,
      _FakeGeospatialRepository(),
      _FakeLocationService(granted: true),
    );
    await navProvider.refreshCurrentLocation();
    navProvider.setDestination(const LatLng(18.5158, 73.8419), 'Deccan');
    await navProvider.calculateSafetyRoutes();

    // 1. Verify RouteComparisonScreen renders 3 distinct cards without duplicates
    await tester.pumpWidget(
      ChangeNotifierProvider.value(
        value: navProvider,
        child: MaterialApp(
          home: const RouteComparisonScreen(),
          routes: {
            '/route-details': (_) => const Scaffold(body: Text('Details')),
          },
        ),
      ),
    );

    expect(find.byKey(const ValueKey('route-card-0')), findsOneWidget);
    expect(find.byKey(const ValueKey('route-card-1')), findsOneWidget);
    expect(find.byKey(const ValueKey('route-card-2')), findsOneWidget);
    expect(find.text('SAFEST · BALANCED · FASTEST'), findsOneWidget);
    expect(find.text('Alternative 1'), findsOneWidget);
    expect(find.text('Alternative 2'), findsOneWidget);
    expect(find.text('Insufficient safety evidence'), findsNWidgets(3));

    // Selecting Alternative 1 updates selectedRoute
    await tester.tap(find.byKey(const ValueKey('route-card-1')));
    await tester.pumpAndSettle();
    expect(navProvider.selectedRoute?.routeIndex, 1);

    // 2. Verify MapScreen renders all 3 distinct polylines with selected highlighted
    await tester.pumpWidget(
      ChangeNotifierProvider.value(
        value: navProvider,
        child: MaterialApp(key: UniqueKey(), home: const MapScreen()),
      ),
    );
    await tester.pump(const Duration(milliseconds: 100));
    await tester.pump(const Duration(milliseconds: 100));

    final polylineLayer = tester.widget<PolylineLayer>(
      find.byWidgetPredicate((w) => w is PolylineLayer),
    );
    expect(polylineLayer.polylines.length, 3);
    expect(polylineLayer.polylines.last.strokeWidth, 6.0);
    expect(polylineLayer.polylines.first.strokeWidth, 4.0);
  });

  testWidgets(
      'NavigationStatusScreen recalculates safe route from current position',
      (WidgetTester tester) async {
    const initialRoute = ScoredRoute(
      routeIndex: 0,
      categories: ['SAFEST'],
      travelMode: 'WALKING',
      distanceMeters: 2000,
      durationSeconds: 1500,
      geometry: [LatLng(18.5308, 73.8475), LatLng(18.5158, 73.8419)],
      streetNames: ['FC Road'],
      safetyScore: 62,
      confidence: 'MEDIUM',
      factors: SafetyFactors(),
      explanation: [],
      missingDataNotices: [],
    );
    const reroutedRoute = ScoredRoute(
      routeIndex: 0,
      categories: ['SAFEST'],
      travelMode: 'WALKING',
      distanceMeters: 1650,
      durationSeconds: 1200,
      geometry: [LatLng(18.5260, 73.8450), LatLng(18.5158, 73.8419)],
      streetNames: ['JM Road'],
      safetyScore: 78,
      confidence: 'HIGH',
      factors: SafetyFactors(),
      explanation: [],
      missingDataNotices: [],
    );

    final repo = _MultiRouteRepository(
      const RouteComparison(
        cityCode: 'pune',
        travelMode: 'WALKING',
        provider: 'OpenRouteService',
        disclaimer: '',
        fastestRoute: initialRoute,
        safestRoute: initialRoute,
        balancedRoute: initialRoute,
        allRoutes: [initialRoute],
      ),
      reroutedComparison: const RouteComparison(
        cityCode: 'pune',
        travelMode: 'WALKING',
        provider: 'OpenRouteService',
        disclaimer: '',
        fastestRoute: reroutedRoute,
        safestRoute: reroutedRoute,
        balancedRoute: reroutedRoute,
        allRoutes: [reroutedRoute],
      ),
    );

    final navProvider = NavigationProvider(
      repo,
      _FakeGeospatialRepository(),
      _FakeLocationService(granted: true),
    );

    // Without destination, reroute returns false with friendly error
    expect(await navProvider.rerouteFromCurrentPosition(), isFalse);
    expect(navProvider.error, 'Please choose a destination first.');

    await navProvider.refreshCurrentLocation();
    navProvider.setDestination(const LatLng(18.5158, 73.8419), 'Deccan');
    await navProvider.calculateSafetyRoutes();

    await tester.pumpWidget(
      ChangeNotifierProvider.value(
        value: navProvider,
        child: const MaterialApp(home: NavigationStatusScreen()),
      ),
    );

    expect(find.text('25 min · Safety 62/100 (MEDIUM)'), findsOneWidget);
    expect(find.text('Recalculate Safe Route'), findsOneWidget);

    await tester.tap(find.text('Recalculate Safe Route'));
    await tester.pumpAndSettle();

    expect(repo.rerouteCalls, 1);
    expect(find.text('20 min · Safety 78/100 (HIGH)'), findsOneWidget);
    expect(
      find.text('Route recalculated from your current location.'),
      findsOneWidget,
    );
  });

  testWidgets(
      'NavigationStatusScreen supports live navigation and auto-reroutes off route',
      (WidgetTester tester) async {
    const initialRoute = ScoredRoute(
      routeIndex: 0,
      categories: ['SAFEST'],
      travelMode: 'WALKING',
      distanceMeters: 2000,
      durationSeconds: 1500,
      geometry: [LatLng(18.5308, 73.8475), LatLng(18.5158, 73.8419)],
      streetNames: ['FC Road'],
      safetyScore: 62,
      confidence: 'MEDIUM',
      factors: SafetyFactors(),
      explanation: [],
      missingDataNotices: [],
    );
    const reroutedRoute = ScoredRoute(
      routeIndex: 0,
      categories: ['SAFEST'],
      travelMode: 'WALKING',
      distanceMeters: 1500,
      durationSeconds: 1100,
      geometry: [LatLng(18.5400, 73.8600), LatLng(18.5158, 73.8419)],
      streetNames: ['Bund Garden Road'],
      safetyScore: 81,
      confidence: 'HIGH',
      factors: SafetyFactors(),
      explanation: [],
      missingDataNotices: [],
    );

    final repo = _MultiRouteRepository(
      const RouteComparison(
        cityCode: 'pune',
        travelMode: 'WALKING',
        provider: 'OpenRouteService',
        disclaimer: '',
        fastestRoute: initialRoute,
        safestRoute: initialRoute,
        balancedRoute: initialRoute,
        allRoutes: [initialRoute],
      ),
      reroutedComparison: const RouteComparison(
        cityCode: 'pune',
        travelMode: 'WALKING',
        provider: 'OpenRouteService',
        disclaimer: '',
        fastestRoute: reroutedRoute,
        safestRoute: reroutedRoute,
        balancedRoute: reroutedRoute,
        allRoutes: [reroutedRoute],
      ),
    );

    final locationService = _FakeLocationService(granted: true);
    final navProvider = NavigationProvider(
      repo,
      _FakeGeospatialRepository(),
      locationService,
    );

    await navProvider.refreshCurrentLocation();
    navProvider.setDestination(const LatLng(18.5158, 73.8419), 'Deccan');
    await navProvider.calculateSafetyRoutes();

    await tester.pumpWidget(
      ChangeNotifierProvider.value(
        value: navProvider,
        child: const MaterialApp(home: NavigationStatusScreen()),
      ),
    );

    expect(find.text('Start Live Navigation'), findsOneWidget);
    await tester.tap(find.text('Start Live Navigation'));
    await tester.pumpAndSettle();
    expect(find.text('Stop Live Navigation'), findsOneWidget);

    // Emit an off-route GPS position (>80m away from initialRoute geometry)
    locationService.emitPosition(const LatLng(18.5400, 73.8600));
    await tester.pumpAndSettle();

    expect(repo.rerouteCalls, 1);
    expect(navProvider.selectedRoute?.safetyScore, 81);

    await tester.ensureVisible(find.text('Stop Live Navigation'));
    await tester.tap(find.text('Stop Live Navigation'));
    await tester.pumpAndSettle();
    expect(navProvider.isNavigating, isFalse);
    expect(find.text('Start Live Navigation'), findsOneWidget);
  });

  testWidgets('SafetyScoreBadge renders GOOD, MODERATE, LOW, and INSUFFICIENT_DATA thresholds',
      (WidgetTester tester) async {
    await tester.pumpWidget(
      const MaterialApp(
        home: Scaffold(
          body: Column(
            children: [
              SafetyScoreBadge(score: 65, confidence: 'MEDIUM'),
              SafetyScoreBadge(score: 55, confidence: 'LOW'),
              SafetyScoreBadge(score: 45, confidence: 'LOW'),
              SafetyScoreBadge(score: 70, confidence: 'INSUFFICIENT_DATA'),
            ],
          ),
        ),
      ),
    );

    expect(find.text('GOOD'), findsOneWidget);
    expect(find.text('MODERATE'), findsOneWidget);
    expect(find.text('LOW'), findsOneWidget);
    expect(find.text('Insufficient safety evidence'), findsOneWidget);
  });
}

class _MultiRouteRepository extends RouteRepository {
  _MultiRouteRepository(this._comparison, {this.reroutedComparison})
      : super(ApiClient());

  final RouteComparison _comparison;
  final RouteComparison? reroutedComparison;
  int rerouteCalls = 0;

  @override
  Future<RouteComparison> compareRoutes({
    required double originLat,
    required double originLng,
    required double destinationLat,
    required double destinationLng,
    String travelMode = 'WALKING',
  }) async =>
      _comparison;

  @override
  Future<RouteComparison> rerouteFromPosition({
    required double currentLat,
    required double currentLng,
    required double destinationLat,
    required double destinationLng,
    String travelMode = 'WALKING',
  }) async {
    rerouteCalls++;
    return reroutedComparison ?? _comparison;
  }
}
