import 'package:latlong2/latlong.dart';

class EmergencyPoiItem {
  const EmergencyPoiItem({
    required this.id,
    required this.name,
    required this.category,
    required this.position,
    this.phone,
    this.address,
    required this.verificationStatus,
  });

  final int id;
  final String name;
  final String category;
  final LatLng position;
  final String? phone;
  final String? address;
  final String verificationStatus;

  factory EmergencyPoiItem.fromJson(Map<String, dynamic> json) {
    return EmergencyPoiItem(
      id: (json['id'] as num).toInt(),
      name: json['name'] as String,
      category: json['category'] as String,
      position: LatLng(
        (json['latitude'] as num).toDouble(),
        (json['longitude'] as num).toDouble(),
      ),
      phone: json['phone'] as String?,
      address: json['address'] as String?,
      verificationStatus: json['verificationStatus'] as String? ?? 'UNVERIFIED',
    );
  }
}

class StreetlightItem {
  const StreetlightItem({
    required this.id,
    required this.operationalStatus,
    required this.verificationStatus,
    required this.position,
  });

  final int id;
  final String operationalStatus;
  final String verificationStatus;
  final LatLng position;

  factory StreetlightItem.fromJson(Map<String, dynamic> json) {
    return StreetlightItem(
      id: (json['id'] as num).toInt(),
      operationalStatus: json['operationalStatus'] as String? ?? 'UNKNOWN',
      verificationStatus: json['verificationStatus'] as String? ?? 'UNVERIFIED',
      position: LatLng(
        (json['latitude'] as num).toDouble(),
        (json['longitude'] as num).toDouble(),
      ),
    );
  }
}

class GeocodingPlace {
  const GeocodingPlace({
    required this.displayName,
    required this.position,
    required this.type,
  });

  final String displayName;
  final LatLng position;
  final String type;

  factory GeocodingPlace.fromJson(Map<String, dynamic> json) {
    return GeocodingPlace(
      displayName: json['displayName'] as String? ?? '',
      position: LatLng(
        (json['latitude'] as num).toDouble(),
        (json['longitude'] as num).toDouble(),
      ),
      type: json['type'] as String? ?? 'place',
    );
  }
}
