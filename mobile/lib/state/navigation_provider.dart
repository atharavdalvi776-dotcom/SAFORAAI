import 'package:flutter/foundation.dart';
import 'package:latlong2/latlong.dart';
import 'package:safora_mobile/config/app_config.dart';
import 'package:safora_mobile/models/geospatial_models.dart';
import 'package:safora_mobile/models/route_models.dart';
import 'package:safora_mobile/repositories/geospatial_repository.dart';
import 'package:safora_mobile/repositories/route_repository.dart';
import 'package:safora_mobile/services/api_client.dart';
import 'package:safora_mobile/services/location_permission_service.dart';

class NavigationProvider extends ChangeNotifier {
  NavigationProvider(
    this._routeRepository,
    this._geospatialRepository,
    this._locationService,
  );

  final RouteRepository _routeRepository;
  final GeospatialRepository _geospatialRepository;
  final LocationPermissionService _locationService;

  LatLng? _currentPosition;
  LatLng? _originOverride;
  String? _originOverrideLabel;
  LatLng? _destination;
  String _destinationLabel = 'Select destination';
  String _locationStatus = 'Checking GPS location...';
  bool _locationPermissionGranted = false;
  String _travelMode = 'WALKING';

  RouteComparison? _comparison;
  ScoredRoute? _selectedRoute;
  List<EmergencyPoiItem> _emergencyPois = const [];
  List<StreetlightItem> _streetlights = const [];
  List<GeocodingPlace> _searchResults = const [];
  bool _loading = false;
  String? _error;

  LatLng? get currentPosition => _currentPosition;
  LatLng? get effectiveOrigin => _originOverride ?? _currentPosition;
  bool get hasCustomOrigin => _originOverride != null;
  String get originLabel {
    if (_originOverride != null) {
      return _originOverrideLabel ?? 'Selected starting place';
    }
    if (_currentPosition != null) {
      return 'Your current location';
    }
    return 'Current location unavailable';
  }

  LatLng? get destination => _destination;
  String get destinationLabel => _destinationLabel;
  String get locationStatus => _locationStatus;
  bool get locationPermissionGranted => _locationPermissionGranted;
  String get travelMode => _travelMode;
  RouteComparison? get comparison => _comparison;
  ScoredRoute? get selectedRoute => _selectedRoute;
  List<EmergencyPoiItem> get emergencyPois => _emergencyPois;
  List<StreetlightItem> get streetlights => _streetlights;
  List<GeocodingPlace> get searchResults => _searchResults;
  bool get isLoading => _loading;
  String? get error => _error;

  Future<void> refreshCurrentLocation() async {
    final result = await _locationService.resolveCurrentLocation();
    _currentPosition = result.position;
    _locationPermissionGranted = result.permissionGranted;
    _locationStatus = result.statusMessage;
    notifyListeners();
  }

  void setTravelMode(String mode) {
    _travelMode = mode;
    notifyListeners();
  }

  void setOrigin(LatLng target, String label) {
    _originOverride = target;
    _originOverrideLabel = label;
    notifyListeners();
  }

  void useCurrentLocationAsOrigin() {
    _originOverride = null;
    _originOverrideLabel = null;
    notifyListeners();
  }

  void setDestination(LatLng target, String label) {
    _destination = target;
    _destinationLabel = label;
    notifyListeners();
  }

  void clearSearchResults() {
    _searchResults = const [];
    _error = null;
    notifyListeners();
  }

  void selectRoute(ScoredRoute route) {
    _selectedRoute = route;
    notifyListeners();
  }

  Future<bool> calculateSafetyRoutes() async {
    final origin = effectiveOrigin;
    if (origin == null) {
      _error =
          'Starting location unavailable. Enable GPS or search for a starting place.';
      notifyListeners();
      return false;
    }
    if (_destination == null) {
      _error = 'Please choose a destination first.';
      notifyListeners();
      return false;
    }
    _loading = true;
    _error = null;
    notifyListeners();
    try {
      _comparison = await _routeRepository.compareRoutes(
        originLat: origin.latitude,
        originLng: origin.longitude,
        destinationLat: _destination!.latitude,
        destinationLng: _destination!.longitude,
        travelMode: _travelMode,
      );
      _selectedRoute = _comparison!.safestRoute;
      return true;
    } catch (e) {
      _error = formatFriendlyError(e);
      return false;
    } finally {
      _loading = false;
      notifyListeners();
    }
  }

  Future<bool> rerouteFromCurrentPosition() async {
    if (_destination == null) {
      _error = 'Please choose a destination first.';
      notifyListeners();
      return false;
    }
    _loading = true;
    _error = null;
    notifyListeners();
    try {
      await refreshCurrentLocation();
      final position = _currentPosition ?? _originOverride;
      if (position == null) {
        _error = 'Current GPS location unavailable. Enable GPS to reroute.';
        return false;
      }
      _comparison = await _routeRepository.rerouteFromPosition(
        currentLat: position.latitude,
        currentLng: position.longitude,
        destinationLat: _destination!.latitude,
        destinationLng: _destination!.longitude,
        travelMode: _travelMode,
      );
      _selectedRoute = _comparison!.safestRoute;
      return true;
    } catch (e) {
      _error = formatFriendlyError(e);
      return false;
    } finally {
      _loading = false;
      notifyListeners();
    }
  }

  Future<void> loadNearbySafetyContext({String? category}) async {
    final center = effectiveOrigin ??
        const LatLng(AppConfig.puneCenterLat, AppConfig.puneCenterLng);
    _loading = true;
    _error = null;
    notifyListeners();
    try {
      _emergencyPois = await _geospatialRepository.fetchNearbyEmergencyPois(
        latitude: center.latitude,
        longitude: center.longitude,
        category: category,
      );
      _streetlights = await _geospatialRepository.fetchNearbyStreetlights(
        latitude: center.latitude,
        longitude: center.longitude,
      );
    } catch (e) {
      _error = formatFriendlyError(e);
    } finally {
      _loading = false;
      notifyListeners();
    }
  }

  Future<void> searchDestinationPlaces(String query) async {
    if (query.trim().isEmpty) return;
    _loading = true;
    _error = null;
    notifyListeners();
    try {
      _searchResults = await _geospatialRepository.searchPlaces(query);
    } catch (e) {
      _error = formatFriendlyError(e);
      _searchResults = const [];
    } finally {
      _loading = false;
      notifyListeners();
    }
  }
}
