class TrustedContactItem {
  const TrustedContactItem({
    required this.id,
    required this.name,
    required this.phone,
    this.email,
    this.relationship,
  });

  final int id;
  final String name;
  final String phone;
  final String? email;
  final String? relationship;

  factory TrustedContactItem.fromJson(Map<String, dynamic> json) {
    return TrustedContactItem(
      id: (json['id'] as num).toInt(),
      name: json['name'] as String,
      phone: json['phone'] as String,
      email: json['email'] as String?,
      relationship: json['relationship'] as String?,
    );
  }
}

class JourneyItem {
  const JourneyItem({
    required this.id,
    required this.shareCode,
    required this.status,
    required this.originLatitude,
    required this.originLongitude,
    required this.destinationLatitude,
    required this.destinationLongitude,
    this.currentLatitude,
    this.currentLongitude,
    required this.consentGiven,
  });

  final int id;
  final String shareCode;
  final String status;
  final double originLatitude;
  final double originLongitude;
  final double destinationLatitude;
  final double destinationLongitude;
  final double? currentLatitude;
  final double? currentLongitude;
  final bool consentGiven;

  factory JourneyItem.fromJson(Map<String, dynamic> json) {
    return JourneyItem(
      id: (json['id'] as num).toInt(),
      shareCode: json['shareCode'] as String,
      status: json['status'] as String,
      originLatitude: (json['originLatitude'] as num).toDouble(),
      originLongitude: (json['originLongitude'] as num).toDouble(),
      destinationLatitude: (json['destinationLatitude'] as num).toDouble(),
      destinationLongitude: (json['destinationLongitude'] as num).toDouble(),
      currentLatitude: (json['currentLatitude'] as num?)?.toDouble(),
      currentLongitude: (json['currentLongitude'] as num?)?.toDouble(),
      consentGiven: json['consentGiven'] as bool? ?? false,
    );
  }
}

class SosEventItem {
  const SosEventItem({
    required this.id,
    required this.latitude,
    required this.longitude,
    this.note,
    required this.status,
    required this.deliveryStatus,
    required this.trustedContactsCount,
    required this.notice,
    required this.createdAt,
  });

  final int id;
  final double latitude;
  final double longitude;
  final String? note;
  final String status;
  final String deliveryStatus;
  final int trustedContactsCount;
  final String notice;
  final String createdAt;

  factory SosEventItem.fromJson(Map<String, dynamic> json) {
    return SosEventItem(
      id: (json['id'] as num).toInt(),
      latitude: (json['latitude'] as num).toDouble(),
      longitude: (json['longitude'] as num).toDouble(),
      note: json['note'] as String?,
      status: json['status'] as String,
      deliveryStatus: json['deliveryStatus'] as String,
      trustedContactsCount: (json['trustedContactsCount'] as num?)?.toInt() ?? 0,
      notice: json['notice'] as String? ?? '',
      createdAt: json['createdAt'] as String? ?? '',
    );
  }
}
