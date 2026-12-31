import 'package:flutter/material.dart';
import 'package:provider/provider.dart';
import 'package:safora_mobile/models/route_models.dart';
import 'package:safora_mobile/routing/app_router.dart';
import 'package:safora_mobile/state/navigation_provider.dart';
import 'package:safora_mobile/widgets/glass_container.dart';
import 'package:safora_mobile/widgets/route_summary_card.dart';

class RouteComparisonScreen extends StatelessWidget {
  const RouteComparisonScreen({super.key});

  @override
  Widget build(BuildContext context) {
    final nav = context.watch<NavigationProvider>();
    final comparison = nav.comparison;

    return GlassBackground(
      child: Scaffold(
        backgroundColor: Colors.transparent,
        appBar: AppBar(
          title: const Text('Route Safety Comparison'),
          actions: [
            TextButton(
              onPressed: () =>
                  Navigator.pushNamed(context, AppRoutes.routeAlternatives),
              child: const Text('All'),
            ),
          ],
        ),
        body: comparison == null
            ? Center(
                child: FilledButton(
                  onPressed: () =>
                      Navigator.pushNamed(context, AppRoutes.destinationSearch),
                  child: const Text('Choose Destination'),
                ),
              )
            : _buildComparisonList(context, nav, comparison),
      ),
    );
  }

  Widget _buildComparisonList(
    BuildContext context,
    NavigationProvider nav,
    RouteComparison comparison,
  ) {
    final distinctRoutes = _deduplicateRoutes(comparison);
    var alternativeCounter = 0;

    return ListView(
      padding: const EdgeInsets.all(16),
      children: [
        if (comparison.disclaimer.isNotEmpty)
          GlassCard(
            tintColor: const Color(0xFFFEF3C7),
            borderColor: const Color(0xFFF59E0B).withValues(alpha: 0.45),
            padding: const EdgeInsets.all(12),
            child: Row(
              children: [
                Icon(Icons.info_outline, color: Colors.amber.shade900),
                const SizedBox(width: 10),
                Expanded(child: Text(comparison.disclaimer)),
              ],
            ),
          ),
        const SizedBox(height: 12),
        for (final route in distinctRoutes) ...[
          Builder(
            builder: (context) {
              final labels = _labelsForRoute(comparison, route);
              final title = labels.isNotEmpty
                  ? labels.join(' · ')
                  : 'Alternative ${++alternativeCounter}';
              return RouteSummaryCard(
                key: ValueKey('route-card-${route.routeIndex}'),
                route: route,
                titleOverride: title,
                isSelected: nav.selectedRoute?.routeIndex == route.routeIndex,
                onTap: () {
                  nav.selectRoute(route);
                  Navigator.pushNamed(context, AppRoutes.routeDetails);
                },
              );
            },
          ),
          const SizedBox(height: 10),
        ],
        const SizedBox(height: 6),
        FilledButton.icon(
          onPressed: () =>
              Navigator.pushNamed(context, AppRoutes.navigationStatus),
          icon: const Icon(Icons.navigation_outlined),
          label: const Text('Start Selected Route'),
        ),
      ],
    );
  }

  List<ScoredRoute> _deduplicateRoutes(RouteComparison comparison) {
    final source = comparison.allRoutes.isNotEmpty
        ? comparison.allRoutes
        : [
            comparison.safestRoute,
            comparison.balancedRoute,
            comparison.fastestRoute,
          ];
    final seenIndexes = <int>{};
    final result = <ScoredRoute>[];
    for (final route in source) {
      if (seenIndexes.add(route.routeIndex)) {
        result.add(route);
      }
    }
    return result;
  }

  List<String> _labelsForRoute(RouteComparison comparison, ScoredRoute route) {
    final labels = <String>[];
    if (comparison.safestRoute.routeIndex == route.routeIndex) {
      labels.add('SAFEST');
    }
    if (comparison.balancedRoute.routeIndex == route.routeIndex) {
      labels.add('BALANCED');
    }
    if (comparison.fastestRoute.routeIndex == route.routeIndex) {
      labels.add('FASTEST');
    }
    return labels;
  }
}
