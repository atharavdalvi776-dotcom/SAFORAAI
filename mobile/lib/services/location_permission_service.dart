import 'package:geolocator/geolocator.dart';
import 'package:latlong2/latlong.dart';

class LocationResult {
  const LocationResult({
    required this.position,
    required this.permissionGranted,
    required this.statusMessage,
  });

  final LatLng? position;
  final bool permissionGranted;
  final String statusMessage;
}

class LocationPermissionService {
  Future<LocationResult> resolveCurrentLocation() async {
    try {
      final serviceEnabled = await Geolocator.isLocationServiceEnabled();
      if (!serviceEnabled) {
        return const LocationResult(
          position: null,
          permissionGranted: false,
          statusMessage:
              'Location services are disabled. Enable GPS or search a starting place.',
        );
      }

      var permission = await Geolocator.checkPermission();
      if (permission == LocationPermission.denied) {
        permission = await Geolocator.requestPermission();
      }
      if (permission == LocationPermission.denied ||
          permission == LocationPermission.deniedForever) {
        return const LocationResult(
          position: null,
          permissionGranted: false,
          statusMessage:
              'Location permission denied. Enable permission or choose a starting place.',
        );
      }

      final pos = await _readCurrentOrLastPosition();
      if (pos == null) {
        return const LocationResult(
          position: null,
          permissionGranted: true,
          statusMessage:
              'Unable to read GPS location. Move near a window or choose a starting place.',
        );
      }
      return LocationResult(
        position: LatLng(pos.latitude, pos.longitude),
        permissionGranted: true,
        statusMessage: 'Your current location',
      );
    } catch (_) {
      return const LocationResult(
        position: null,
        permissionGranted: false,
        statusMessage:
            'Unable to read GPS location. Choose a starting place instead.',
      );
    }
  }

  Stream<LatLng> positionStream({int distanceFilterMeters = 15}) {
    final settings = LocationSettings(
      accuracy: LocationAccuracy.high,
      distanceFilter: distanceFilterMeters,
    );
    return Geolocator.getPositionStream(locationSettings: settings)
        .map((pos) => LatLng(pos.latitude, pos.longitude));
  }

  Future<Position?> _readCurrentOrLastPosition() async {
    try {
      return await Geolocator.getCurrentPosition(
        locationSettings: const LocationSettings(
          accuracy: LocationAccuracy.high,
          timeLimit: Duration(seconds: 12),
        ),
      );
    } catch (_) {
      return Geolocator.getLastKnownPosition();
    }
  }
}
