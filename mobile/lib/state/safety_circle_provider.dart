import 'package:flutter/foundation.dart';
import 'package:safora_mobile/models/safety_circle_models.dart';
import 'package:safora_mobile/repositories/safety_circle_repository.dart';
import 'package:safora_mobile/services/api_client.dart';

class SafetyCircleProvider extends ChangeNotifier {
  SafetyCircleProvider(this._repository);

  final SafetyCircleRepository _repository;

  List<TrustedContactItem> _contacts = const [];
  JourneyItem? _activeJourney;
  List<SosEventItem> _sosHistory = const [];
  bool _loading = false;
  String? _error;

  List<TrustedContactItem> get contacts => _contacts;
  JourneyItem? get activeJourney => _activeJourney;
  List<SosEventItem> get sosHistory => _sosHistory;
  bool get isLoading => _loading;
  String? get error => _error;

  Future<void> loadContacts() async {
    _loading = true;
    _error = null;
    notifyListeners();
    try {
      _contacts = await _repository.listContacts();
    } catch (e) {
      _error = formatFriendlyError(e);
    } finally {
      _loading = false;
      notifyListeners();
    }
  }

  Future<bool> addContact({
    required String name,
    required String phone,
    String? email,
    String? relationship,
  }) async {
    _loading = true;
    _error = null;
    notifyListeners();
    try {
      final created = await _repository.addContact(
        name: name,
        phone: phone,
        email: email,
        relationship: relationship,
      );
      _contacts = [..._contacts, created];
      return true;
    } catch (e) {
      _error = formatFriendlyError(e);
      return false;
    } finally {
      _loading = false;
      notifyListeners();
    }
  }

  Future<void> deleteContact(int id) async {
    await _repository.deleteContact(id);
    _contacts = _contacts.where((c) => c.id != id).toList();
    notifyListeners();
  }

  Future<bool> startJourney({
    required double originLat,
    required double originLng,
    required double destLat,
    required double destLng,
    required bool consentGiven,
  }) async {
    _loading = true;
    _error = null;
    notifyListeners();
    try {
      _activeJourney = await _repository.startJourney(
        originLat: originLat,
        originLng: originLng,
        destLat: destLat,
        destLng: destLng,
        consentGiven: consentGiven,
      );
      return true;
    } catch (e) {
      _error = formatFriendlyError(e);
      return false;
    } finally {
      _loading = false;
      notifyListeners();
    }
  }

  Future<void> completeActiveJourney() async {
    if (_activeJourney == null) return;
    _activeJourney = await _repository.completeJourney(_activeJourney!.id);
    notifyListeners();
  }

  Future<SosEventItem?> triggerSos({
    required double latitude,
    required double longitude,
    String? note,
    required bool confirmed,
  }) async {
    _loading = true;
    _error = null;
    notifyListeners();
    try {
      final event = await _repository.triggerSos(
        latitude: latitude,
        longitude: longitude,
        note: note,
        confirmed: confirmed,
      );
      _sosHistory = [event, ..._sosHistory];
      return event;
    } catch (e) {
      _error = formatFriendlyError(e);
      return null;
    } finally {
      _loading = false;
      notifyListeners();
    }
  }

  Future<void> loadSosHistory() async {
    _loading = true;
    notifyListeners();
    try {
      _sosHistory = await _repository.getSosHistory();
    } catch (e) {
      _error = formatFriendlyError(e);
    } finally {
      _loading = false;
      notifyListeners();
    }
  }
}
