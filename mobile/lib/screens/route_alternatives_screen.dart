import 'package:flutter/material.dart';
import 'package:provider/provider.dart';
import 'package:safora_mobile/routing/app_router.dart';
import 'package:safora_mobile/state/navigation_provider.dart';
import 'package:safora_mobile/widgets/route_summary_card.dart';

class RouteAlternativesScreen extends StatelessWidget {
  const RouteAlternativesScreen({super.key});

  @override
  Widget build(BuildContext context) {
    final nav = context.watch<NavigationProvider>();
    final comparison = nav.comparison;

    return Scaffold(
      appBar: AppBar(title: const Text('All Route Alternatives')),
      body: comparison == null
          ? const Center(child: Text('Calculate a route first.'))
          : ListView.separated(
              padding: const EdgeInsets.all(16),
              itemCount: comparison.allRoutes.length,
              separatorBuilder: (_, _) => const SizedBox(height: 10),
              itemBuilder: (context, index) {
                final route = comparison.allRoutes[index];
                return RouteSummaryCard(
                  route: route,
                  isSelected: nav.selectedRoute?.routeIndex == route.routeIndex,
                  onTap: () {
                    nav.selectRoute(route);
                    Navigator.pushNamed(context, AppRoutes.routeDetails);
                  },
                );
              },
            ),
    );
  }
}
