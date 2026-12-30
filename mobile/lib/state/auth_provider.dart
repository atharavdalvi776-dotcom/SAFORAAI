import 'package:flutter/foundation.dart';
import 'package:safora_mobile/models/auth_models.dart';
import 'package:safora_mobile/repositories/auth_repository.dart';
import 'package:safora_mobile/services/api_client.dart';

class AuthProvider extends ChangeNotifier {
  AuthProvider(this._repository);

  final AuthRepository _repository;

  UserProfile? _user;
  bool _loading = false;
  String? _error;

  UserProfile? get user => _user;
  bool get isAuthenticated => _user != null;
  bool get isLoading => _loading;
  String? get error => _error;

  Future<bool> restoreSession() async {
    _loading = true;
    notifyListeners();
    try {
      _user = await _repository.restoreProfile();
      _error = null;
      return _user != null;
    } finally {
      _loading = false;
      notifyListeners();
    }
  }

  Future<bool> login(String email, String password) async {
    _loading = true;
    _error = null;
    notifyListeners();
    try {
      final session = await _repository.login(email: email, password: password);
      _user = session.user;
      return true;
    } catch (e) {
      _error = formatFriendlyError(e);
      return false;
    } finally {
      _loading = false;
      notifyListeners();
    }
  }

  Future<bool> register({
    required String fullName,
    required String email,
    required String password,
    String? phone,
  }) async {
    _loading = true;
    _error = null;
    notifyListeners();
    try {
      final session = await _repository.register(
        fullName: fullName,
        email: email,
        password: password,
        phone: phone,
      );
      _user = session.user;
      return true;
    } catch (e) {
      _error = formatFriendlyError(e);
      return false;
    } finally {
      _loading = false;
      notifyListeners();
    }
  }

  Future<bool> updateProfile({
    required String fullName,
    String? phone,
    required String preferredCityCode,
  }) async {
    _loading = true;
    _error = null;
    notifyListeners();
    try {
      _user = await _repository.updateProfile(
        fullName: fullName,
        phone: phone,
        preferredCityCode: preferredCityCode,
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

  Future<void> logout() async {
    await _repository.logout();
    _user = null;
    notifyListeners();
  }
}
