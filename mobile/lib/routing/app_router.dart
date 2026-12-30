import 'package:flutter/material.dart';
import 'package:safora_mobile/screens/destination_search_screen.dart';
import 'package:safora_mobile/screens/emergency_services_screen.dart';
import 'package:safora_mobile/screens/home_screen.dart';
import 'package:safora_mobile/screens/journey_sharing_screen.dart';
import 'package:safora_mobile/screens/login_screen.dart';
import 'package:safora_mobile/screens/map_screen.dart';
import 'package:safora_mobile/screens/navigation_status_screen.dart';
import 'package:safora_mobile/screens/onboarding_screen.dart';
import 'package:safora_mobile/screens/profile_screen.dart';
import 'package:safora_mobile/screens/register_screen.dart';
import 'package:safora_mobile/screens/route_alternatives_screen.dart';
import 'package:safora_mobile/screens/route_comparison_screen.dart';
import 'package:safora_mobile/screens/route_details_screen.dart';
import 'package:safora_mobile/screens/safety_explanation_screen.dart';
import 'package:safora_mobile/screens/settings_screen.dart';
import 'package:safora_mobile/screens/sos_screen.dart';
import 'package:safora_mobile/screens/splash_screen.dart';
import 'package:safora_mobile/screens/trusted_contacts_screen.dart';

class AppRoutes {
  static const splash = '/';
  static const onboarding = '/onboarding';
  static const login = '/login';
  static const register = '/register';
  static const home = '/home';
  static const map = '/map';
  static const destinationSearch = '/destination-search';
  static const routeAlternatives = '/route-alternatives';
  static const routeComparison = '/route-comparison';
  static const routeDetails = '/route-details';
  static const safetyExplanation = '/safety-explanation';
  static const emergencyServices = '/emergency-services';
  static const sos = '/sos';
  static const trustedContacts = '/trusted-contacts';
  static const journeySharing = '/journey-sharing';
  static const profile = '/profile';
  static const settings = '/settings';
  static const navigationStatus = '/navigation-status';
}

class AppRouter {
  static Map<String, WidgetBuilder> get routes => {
        AppRoutes.splash: (_) => const SplashScreen(),
        AppRoutes.onboarding: (_) => const OnboardingScreen(),
        AppRoutes.login: (_) => const LoginScreen(),
        AppRoutes.register: (_) => const RegisterScreen(),
        AppRoutes.home: (_) => const HomeScreen(),
        AppRoutes.map: (_) => const MapScreen(),
        AppRoutes.destinationSearch: (_) => const DestinationSearchScreen(),
        AppRoutes.routeAlternatives: (_) => const RouteAlternativesScreen(),
        AppRoutes.routeComparison: (_) => const RouteComparisonScreen(),
        AppRoutes.routeDetails: (_) => const RouteDetailsScreen(),
        AppRoutes.safetyExplanation: (_) => const SafetyExplanationScreen(),
        AppRoutes.emergencyServices: (_) => const EmergencyServicesScreen(),
        AppRoutes.sos: (_) => const SosScreen(),
        AppRoutes.trustedContacts: (_) => const TrustedContactsScreen(),
        AppRoutes.journeySharing: (_) => const JourneySharingScreen(),
        AppRoutes.profile: (_) => const ProfileScreen(),
        AppRoutes.settings: (_) => const SettingsScreen(),
        AppRoutes.navigationStatus: (_) => const NavigationStatusScreen(),
      };
}
