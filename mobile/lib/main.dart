import 'package:flutter/material.dart';
import 'package:provider/provider.dart';
import 'package:safora_mobile/repositories/auth_repository.dart';
import 'package:safora_mobile/repositories/geospatial_repository.dart';
import 'package:safora_mobile/repositories/route_repository.dart';
import 'package:safora_mobile/repositories/safety_circle_repository.dart';
import 'package:safora_mobile/routing/app_router.dart';
import 'package:safora_mobile/services/api_client.dart';
import 'package:safora_mobile/services/location_permission_service.dart';
import 'package:safora_mobile/state/auth_provider.dart';
import 'package:safora_mobile/state/navigation_provider.dart';
import 'package:safora_mobile/state/safety_circle_provider.dart';

void main() {
  final apiClient = ApiClient();
  final authRepo = AuthRepository(apiClient);
  final routeRepo = RouteRepository(apiClient);
  final geoRepo = GeospatialRepository(apiClient);
  final safetyCircleRepo = SafetyCircleRepository(apiClient);
  final locationService = LocationPermissionService();

  runApp(
    SaforaApp(
      authProvider: AuthProvider(authRepo),
      navigationProvider:
          NavigationProvider(routeRepo, geoRepo, locationService),
      safetyCircleProvider: SafetyCircleProvider(safetyCircleRepo),
    ),
  );
}

class SaforaApp extends StatelessWidget {
  const SaforaApp({
    super.key,
    required this.authProvider,
    required this.navigationProvider,
    required this.safetyCircleProvider,
  });

  final AuthProvider authProvider;
  final NavigationProvider navigationProvider;
  final SafetyCircleProvider safetyCircleProvider;

  @override
  Widget build(BuildContext context) {
    return MultiProvider(
      providers: [
        ChangeNotifierProvider.value(value: authProvider),
        ChangeNotifierProvider.value(value: navigationProvider),
        ChangeNotifierProvider.value(value: safetyCircleProvider),
      ],
      child: MaterialApp(
        title: 'SaforaAI',
        debugShowCheckedModeBanner: false,
        theme: ThemeData(
          useMaterial3: true,
          colorSchemeSeed: const Color(0xFF0D6E6E),
        ),
        initialRoute: AppRoutes.splash,
        routes: AppRouter.routes,
      ),
    );
  }
}
