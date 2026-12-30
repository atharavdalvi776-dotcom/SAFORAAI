import 'package:flutter/material.dart';
import 'package:provider/provider.dart';
import 'package:safora_mobile/routing/app_router.dart';
import 'package:safora_mobile/state/navigation_provider.dart';
import 'package:safora_mobile/widgets/safety_score_badge.dart';

class RouteDetailsScreen extends StatelessWidget {
  const RouteDetailsScreen({super.key});

  @override
  Widget build(BuildContext context) {
    final route = context.watch<NavigationProvider>().selectedRoute;
    if (route == null) {
      return Scaffold(
        appBar: AppBar(title: const Text('Route Details')),
        body: const Center(child: Text('No route selected.')),
      );
    }

    return Scaffold(
      appBar: AppBar(title: const Text('Route Details')),
      body: ListView(
        padding: const EdgeInsets.all(16),
        children: [
          Row(
            children: [
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(
                      route.categories.isEmpty
                          ? 'Candidate Route'
                          : route.categories.join(' · '),
                      style: Theme.of(context).textTheme.titleLarge,
                    ),
                    Text(
                      '${(route.durationSeconds / 60).round()} min · ${(route.distanceMeters / 1000).toStringAsFixed(2)} km',
                    ),
                  ],
                ),
              ),
              SafetyScoreBadge(
                score: route.safetyScore,
                confidence: route.confidence,
              ),
            ],
          ),
          const SizedBox(height: 16),
          OutlinedButton.icon(
            onPressed: () =>
                Navigator.pushNamed(context, AppRoutes.safetyExplanation),
            icon: const Icon(Icons.analytics_outlined),
            label: const Text('View Full Safety Score Explanation'),
          ),
          const SizedBox(height: 12),
          FilledButton.icon(
            onPressed: () =>
                Navigator.pushNamed(context, AppRoutes.navigationStatus),
            icon: const Icon(Icons.navigation),
            label: const Text('Navigate This Route'),
          ),
          const SizedBox(height: 20),
          Text('Streets (${route.streetNames.length})',
              style: Theme.of(context).textTheme.titleMedium),
          const SizedBox(height: 8),
          ...route.streetNames.map((s) => ListTile(
                dense: true,
                leading: const Icon(Icons.turn_right, size: 18),
                title: Text(s),
              )),
        ],
      ),
    );
  }
}
