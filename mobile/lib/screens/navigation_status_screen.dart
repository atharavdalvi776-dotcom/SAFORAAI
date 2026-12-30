import 'package:flutter/material.dart';
import 'package:provider/provider.dart';
import 'package:safora_mobile/routing/app_router.dart';
import 'package:safora_mobile/state/navigation_provider.dart';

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

    return Scaffold(
      appBar: AppBar(title: const Text('Active Navigation')),
      body: Padding(
        padding: const EdgeInsets.all(20),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            Card(
              child: ListTile(
                leading: const Icon(Icons.navigation, color: Colors.blue),
                title: Text(nav.destinationLabel),
                subtitle: Text(route == null
                    ? 'No route selected'
                    : '${(route.durationSeconds / 60).round()} min · Safety ${route.safetyScore}/100 (${route.confidence})'),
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
            const SizedBox(height: 16),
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
            const Spacer(),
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
}
