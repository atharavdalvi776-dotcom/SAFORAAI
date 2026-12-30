import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import 'package:safora_mobile/models/auth_models.dart';
import 'package:safora_mobile/services/api_client.dart';

class AuthRepository {
  AuthRepository(this._apiClient, {FlutterSecureStorage? storage})
      : _storage = storage ?? const FlutterSecureStorage();

  static const _accessTokenKey = 'safora_access_token';
  static const _refreshTokenKey = 'safora_refresh_token';

  final ApiClient _apiClient;
  final FlutterSecureStorage _storage;

  Future<AuthSession> register({
    required String fullName,
    required String email,
    required String password,
    String? phone,
  }) async {
    final json = await _apiClient.post('/api/auth/register', {
      'fullName': fullName,
      'email': email,
      'password': password,
      if (phone != null && phone.isNotEmpty) 'phone': phone,
    }) as Map<String, dynamic>;
    final session = AuthSession.fromJson(json);
    await _persistSession(session);
    return session;
  }

  Future<AuthSession> login({
    required String email,
    required String password,
  }) async {
    final json = await _apiClient.post('/api/auth/login', {
      'email': email,
      'password': password,
    }) as Map<String, dynamic>;
    final session = AuthSession.fromJson(json);
    await _persistSession(session);
    return session;
  }

  Future<UserProfile?> restoreProfile() async {
    final token = await _storage.read(key: _accessTokenKey);
    if (token == null || token.isEmpty) {
      return null;
    }
    _apiClient.setAccessToken(token);
    try {
      final json = await _apiClient.get('/api/users/me') as Map<String, dynamic>;
      return UserProfile.fromJson(json);
    } catch (_) {
      final refreshed = await _tryRefresh();
      return refreshed?.user;
    }
  }

  Future<UserProfile> updateProfile({
    required String fullName,
    String? phone,
    required String preferredCityCode,
  }) async {
    final json = await _apiClient.put('/api/users/me', {
      'fullName': fullName,
      'phone': phone,
      'preferredCityCode': preferredCityCode,
    }) as Map<String, dynamic>;
    return UserProfile.fromJson(json);
  }

  Future<void> logout() async {
    final refreshToken = await _storage.read(key: _refreshTokenKey);
    if (refreshToken != null && refreshToken.isNotEmpty) {
      try {
        await _apiClient.post('/api/auth/logout', {'refreshToken': refreshToken});
      } catch (_) {}
    }
    _apiClient.setAccessToken(null);
    await _storage.delete(key: _accessTokenKey);
    await _storage.delete(key: _refreshTokenKey);
  }

  Future<AuthSession?> _tryRefresh() async {
    final refreshToken = await _storage.read(key: _refreshTokenKey);
    if (refreshToken == null || refreshToken.isEmpty) {
      return null;
    }
    try {
      final json = await _apiClient.post(
        '/api/auth/refresh',
        {'refreshToken': refreshToken},
      ) as Map<String, dynamic>;
      final session = AuthSession.fromJson(json);
      await _persistSession(session);
      return session;
    } catch (_) {
      await logout();
      return null;
    }
  }

  Future<void> _persistSession(AuthSession session) async {
    _apiClient.setAccessToken(session.accessToken);
    await _storage.write(key: _accessTokenKey, value: session.accessToken);
    await _storage.write(key: _refreshTokenKey, value: session.refreshToken);
  }
}
