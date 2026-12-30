import 'package:safora_mobile/models/route_models.dart';
import 'package:safora_mobile/services/api_client.dart';

class RouteRepository {
  RouteRepository(this._apiClient);

  final ApiClient _apiClient;

  Future<RouteComparison> compareRoutes({
    required double originLat,
    required double originLng,
    required double destinationLat,
    required double destinationLng,
    String travelMode = 'WALKING',
  }) async {
    final json = await _apiClient.post('/api/routes/compare', {
      'originLatitude': originLat,
      'originLongitude': originLng,
      'destinationLatitude': destinationLat,
      'destinationLongitude': destinationLng,
      'travelMode': travelMode,
      'alternatives': true,
    }) as Map<String, dynamic>;
    return RouteComparison.fromJson(json);
  }

  Future<RouteComparison> rerouteFromPosition({
    required double currentLat,
    required double currentLng,
    required double destinationLat,
    required double destinationLng,
    String travelMode = 'WALKING',
  }) async {
    final json = await _apiClient.post('/api/routes/reroute', {
      'currentLatitude': currentLat,
      'currentLongitude': currentLng,
      'destinationLatitude': destinationLat,
      'destinationLongitude': destinationLng,
      'travelMode': travelMode,
      'alternatives': true,
    }) as Map<String, dynamic>;
    return RouteComparison.fromJson(json);
  }
}
