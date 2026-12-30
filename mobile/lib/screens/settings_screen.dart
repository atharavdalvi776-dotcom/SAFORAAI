import 'package:flutter/material.dart';
import 'package:provider/provider.dart';
import 'package:safora_mobile/config/app_config.dart';
import 'package:safora_mobile/state/navigation_provider.dart';

class SettingsScreen extends StatelessWidget {
  const SettingsScreen({super.key});

  @override
  Widget build(BuildContext context) {
    final nav = context.watch<NavigationProvider>();
    return Scaffold(
      appBar: AppBar(title: const Text('Settings')),
      body: ListView(
        children: [
          ListTile(
            title: const Text('Backend API URL'),
            subtitle: Text(AppConfig.apiBaseUrl),
          ),
          ListTile(
            title: const Text('Location Permission Status'),
            subtitle: Text(nav.locationStatus),
            trailing: TextButton(
              onPressed: nav.refreshCurrentLocation,
              child: const Text('Refresh'),
            ),
          ),
          const ListTile(
            title: Text('Safety Disclaimer'),
            subtitle: Text(
              'SaforaAI scores are estimates from available datasets and never guarantee route safety.',
            ),
          ),
        ],
      ),
    );
  }
}
