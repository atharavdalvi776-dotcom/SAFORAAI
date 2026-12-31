import 'package:flutter/material.dart';
import 'package:provider/provider.dart';
import 'package:safora_mobile/models/route_models.dart';
import 'package:safora_mobile/routing/app_router.dart';
import 'package:safora_mobile/state/navigation_provider.dart';
import 'package:safora_mobile/widgets/glass_container.dart';

class NavigationStatusScreen extends StatelessWidget {
  const NavigationStatusScreen({super.key});

  Future<void> _handleReroute(
    BuildContext context,
    NavigationProvider nav,
  ) async {
    final ok = await nav.rerouteFromCurrentPosition();
    if (!context.mounted) return;
    if (ok) {
      ScaffoldMessenger.of(context).showSnackBar(
        const SnackBar(
          content: Text('Route recalculated from your current location.'),
        ),
      );
    }
  }

  @override
  Widget build(BuildContext context) {
    final nav = context.watch<NavigationProvider>();
    final route = nav.selectedRoute;

    return GlassBackground(
      child: Scaffold(
        backgroundColor: Colors.transparent,
        appBar: AppBar(title: const Text('Active Navigation')),
        body: ListView(
        padding: const EdgeInsets.all(20),
        children: [
          Card(
            child: ListTile(
              leading: Icon(
                nav.isNavigating ? Icons.gps_fixed : Icons.navigation,
                color: nav.isOffRoute ? Colors.orange : Colors.blue,
              ),
              title: Text(nav.destinationLabel),
              subtitle: Text(_buildSubtitle(nav, route)),
              trailing: nav.isOffRoute
                  ? const Chip(label: Text('Off route'))
                  : null,
            ),
          ),
          if (nav.error != null) ...[
            const SizedBox(height: 12),
            Card(
              color: Colors.red.shade50,
              child: Padding(
                padding: const EdgeInsets.all(12),
                child: Text(
                  nav.error!,
                  style: TextStyle(color: Colors.red.shade900),
                ),
              ),
            ),
          ],
          const SizedBox(height: 12),
          SwitchListTile(
            contentPadding: EdgeInsets.zero,
            title: const Text('Auto-reroute when off route'),
            subtitle: const Text(
              'Recalculates from live GPS if you move >80m away from the route.',
            ),
            value: nav.autoRerouteEnabled,
            onChanged: nav.setAutoReroute,
          ),
          const SizedBox(height: 8),
          FilledButton.icon(
            onPressed: route == null
                ? null
                : () => nav.isNavigating
                    ? nav.stopLiveNavigation()
                    : nav.startLiveNavigation(),
            icon: Icon(nav.isNavigating ? Icons.stop : Icons.play_arrow),
            label: Text(
              nav.isNavigating
                  ? 'Stop Live Navigation'
                  : 'Start Live Navigation',
            ),
          ),
          const SizedBox(height: 12),
          FilledButton.tonalIcon(
            onPressed:
                nav.isLoading ? null : () => _handleReroute(context, nav),
            icon: nav.isLoading
                ? const SizedBox(
                    width: 18,
                    height: 18,
                    child: CircularProgressIndicator(strokeWidth: 2),
                  )
                : const Icon(Icons.alt_route),
            label: Text(
              nav.isLoading
                  ? 'Recalculating Route...'
                  : 'Recalculate Safe Route',
            ),
          ),
          const SizedBox(height: 12),
          OutlinedButton.icon(
            onPressed: () =>
                Navigator.pushNamed(context, AppRoutes.journeySharing),
            icon: const Icon(Icons.share_location),
            label: const Text('Share Live Journey'),
          ),
          const SizedBox(height: 12),
          OutlinedButton.icon(
            onPressed: () => Navigator.pushNamed(context, AppRoutes.map),
            icon: const Icon(Icons.map),
            label: const Text('View Route on Map'),
          ),
          const SizedBox(height: 24),
          FilledButton.icon(
            style: FilledButton.styleFrom(backgroundColor: Colors.red.shade700),
            onPressed: () => Navigator.pushNamed(context, AppRoutes.sos),
            icon: const Icon(Icons.sos),
            label: const Text('Emergency SOS'),
          ),
        ],
      ),
    ),
    );
  }

  String _buildSubtitle(NavigationProvider nav, ScoredRoute? route) {
    if (route == null) return 'No route selected';
    final base =
        '${(route.durationSeconds / 60).round()} min · Safety ${route.safetyScore}/100 (${route.confidence})';
    final remaining = nav.distanceToDestinationMeters;
    if (nav.isNavigating && remaining != null) {
      final km = (remaining / 1000).toStringAsFixed(2);
      return '$base\nLive tracking · $km km remaining';
    }
    return base;
  }
}
