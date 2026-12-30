import 'package:safora_mobile/models/safety_circle_models.dart';
import 'package:safora_mobile/services/api_client.dart';

class SafetyCircleRepository {
  SafetyCircleRepository(this._apiClient);

  final ApiClient _apiClient;

  Future<List<TrustedContactItem>> listContacts() async {
    final list = await _apiClient.get('/api/trusted-contacts') as List<dynamic>;
    return list
        .map((e) => TrustedContactItem.fromJson(e as Map<String, dynamic>))
        .toList();
  }

  Future<TrustedContactItem> addContact({
    required String name,
    required String phone,
    String? email,
    String? relationship,
  }) async {
    final json = await _apiClient.post('/api/trusted-contacts', {
      'name': name,
      'phone': phone,
      if (email != null && email.isNotEmpty) 'email': email,
      if (relationship != null && relationship.isNotEmpty)
        'relationship': relationship,
    }) as Map<String, dynamic>;
    return TrustedContactItem.fromJson(json);
  }

  Future<void> deleteContact(int id) async {
    await _apiClient.delete('/api/trusted-contacts/$id');
  }

  Future<JourneyItem> startJourney({
    required double originLat,
    required double originLng,
    required double destLat,
    required double destLng,
    required bool consentGiven,
  }) async {
    final json = await _apiClient.post('/api/journeys/start', {
      'originLatitude': originLat,
      'originLongitude': originLng,
      'destinationLatitude': destLat,
      'destinationLongitude': destLng,
      'consentGiven': consentGiven,
    }) as Map<String, dynamic>;
    return JourneyItem.fromJson(json);
  }

  Future<JourneyItem> completeJourney(int journeyId) async {
    final json = await _apiClient
        .post('/api/journeys/$journeyId/complete', {}) as Map<String, dynamic>;
    return JourneyItem.fromJson(json);
  }

  Future<SosEventItem> triggerSos({
    required double latitude,
    required double longitude,
    String? note,
    required bool confirmed,
  }) async {
    final json = await _apiClient.post('/api/sos/trigger', {
      'latitude': latitude,
      'longitude': longitude,
      if (note != null && note.isNotEmpty) 'note': note,
      'confirmed': confirmed,
    }) as Map<String, dynamic>;
    return SosEventItem.fromJson(json);
  }

  Future<List<SosEventItem>> getSosHistory() async {
    final list = await _apiClient.get('/api/sos/history') as List<dynamic>;
    return list
        .map((e) => SosEventItem.fromJson(e as Map<String, dynamic>))
        .toList();
  }
}
