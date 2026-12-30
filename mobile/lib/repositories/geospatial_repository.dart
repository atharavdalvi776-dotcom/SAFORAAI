import 'package:safora_mobile/models/geospatial_models.dart';
import 'package:safora_mobile/services/api_client.dart';

class GeospatialRepository {
  GeospatialRepository(this._apiClient);

  final ApiClient _apiClient;

  Future<List<EmergencyPoiItem>> fetchNearbyEmergencyPois({
    required double latitude,
    required double longitude,
    double radiusMeters = 3000,
    String? category,
  }) async {
    final query = StringBuffer(
      '/api/geospatial/emergency-pois/nearby?latitude=$latitude&longitude=$longitude&radiusMeters=$radiusMeters',
    );
    if (category != null && category.isNotEmpty) {
      query.write('&category=$category');
    }
    final list = await _apiClient.get(query.toString()) as List<dynamic>;
    return list
        .map((e) => EmergencyPoiItem.fromJson(e as Map<String, dynamic>))
        .toList();
  }

  Future<List<StreetlightItem>> fetchNearbyStreetlights({
    required double latitude,
    required double longitude,
    double radiusMeters = 500,
  }) async {
    final list = await _apiClient.get(
      '/api/geospatial/streetlights/nearby?latitude=$latitude&longitude=$longitude&radiusMeters=$radiusMeters',
    ) as List<dynamic>;
    return list
        .map((e) => StreetlightItem.fromJson(e as Map<String, dynamic>))
        .toList();
  }

  Future<List<GeocodingPlace>> searchPlaces(String query) async {
    final encoded = Uri.encodeQueryComponent(query);
    final list = await _apiClient
        .get('/api/geospatial/geocode?query=$encoded&limit=5') as List<dynamic>;
    return list
        .map((e) => GeocodingPlace.fromJson(e as Map<String, dynamic>))
        .toList();
  }
}
