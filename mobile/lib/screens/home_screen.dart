import 'package:flutter/material.dart';
import 'package:flutter_map/flutter_map.dart';
import 'package:latlong2/latlong.dart';
import 'package:provider/provider.dart';
import 'package:safora_mobile/config/app_config.dart';
import 'package:safora_mobile/routing/app_router.dart';
import 'package:safora_mobile/state/navigation_provider.dart';

class HomeScreen extends StatefulWidget {
  const HomeScreen({super.key});

  @override
  State<HomeScreen> createState() => _HomeScreenState();
}

class _HomeScreenState extends State<HomeScreen> {
  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addPostFrameCallback((_) {
      context.read<NavigationProvider>().refreshCurrentLocation();
    });
  }

  @override
  Widget build(BuildContext context) {
    final nav = context.watch<NavigationProvider>();
    return Scaffold(
      appBar: AppBar(
        title: const Text('SaforaAI · Pune'),
        actions: [
          IconButton(
            icon: const Icon(Icons.person_outline),
            onPressed: () => Navigator.pushNamed(context, AppRoutes.profile),
          ),
          IconButton(
            icon: const Icon(Icons.settings_outlined),
            onPressed: () => Navigator.pushNamed(context, AppRoutes.settings),
          ),
        ],
      ),
      body: ListView(
        padding: const EdgeInsets.all(16),
        children: [
          Card(
            child: ListTile(
              leading: const Icon(Icons.search),
              title: Text(nav.destinationLabel),
              subtitle: Text(nav.locationStatus),
              trailing: const Icon(Icons.arrow_forward_ios, size: 16),
              onTap: () =>
                  Navigator.pushNamed(context, AppRoutes.destinationSearch),
            ),
          ),
          const SizedBox(height: 12),
          SizedBox(
            height: 220,
            child: ClipRRect(
              borderRadius: BorderRadius.circular(16),
              child: FlutterMap(
                options: MapOptions(
                  initialCenter: nav.currentPosition ??
                      const LatLng(
                          AppConfig.puneCenterLat, AppConfig.puneCenterLng),
                  initialZoom: 13.0,
                ),
                children: [
                  TileLayer(
                    urlTemplate:
                        'https://tile.openstreetmap.org/{z}/{x}/{y}.png',
                    userAgentPackageName: 'com.safora.safora_mobile',
                  ),
                  if (nav.currentPosition != null)
                    MarkerLayer(
                      markers: [
                        Marker(
                          point: nav.currentPosition!,
                          width: 40,
                          height: 40,
                          child: const Icon(
                            Icons.my_location,
                            color: Colors.blue,
                            size: 30,
                          ),
                        ),
                      ],
                    ),
                ],
              ),
            ),
          ),
          const SizedBox(height: 16),
          Wrap(
            spacing: 10,
            runSpacing: 10,
            children: [
              FilledButton.icon(
                onPressed: () => Navigator.pushNamed(context, AppRoutes.map),
                icon: const Icon(Icons.map_outlined),
                label: const Text('Full Map'),
              ),
              FilledButton.tonalIcon(
                onPressed: () =>
                    Navigator.pushNamed(context, AppRoutes.routeComparison),
                icon: const Icon(Icons.compare_arrows),
                label: const Text('Compare Routes'),
              ),
              FilledButton.tonalIcon(
                onPressed: () =>
                    Navigator.pushNamed(context, AppRoutes.emergencyServices),
                icon: const Icon(Icons.local_hospital_outlined),
                label: const Text('Emergency POIs'),
              ),
              FilledButton.tonalIcon(
                onPressed: () =>
                    Navigator.pushNamed(context, AppRoutes.journeySharing),
                icon: const Icon(Icons.share_location),
                label: const Text('Journey Share'),
              ),
              FilledButton.tonalIcon(
                onPressed: () =>
                    Navigator.pushNamed(context, AppRoutes.trustedContacts),
                icon: const Icon(Icons.group_outlined),
                label: const Text('Safety Circle'),
              ),
            ],
          ),
          const SizedBox(height: 20),
          FilledButton.icon(
            style: FilledButton.styleFrom(
              backgroundColor: Colors.red.shade700,
              padding: const EdgeInsets.symmetric(vertical: 16),
            ),
            onPressed: () => Navigator.pushNamed(context, AppRoutes.sos),
            icon: const Icon(Icons.sos),
            label: const Text('Emergency SOS'),
          ),
        ],
      ),
    );
  }
}
