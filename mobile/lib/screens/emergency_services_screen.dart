import 'package:flutter/material.dart';
import 'package:provider/provider.dart';
import 'package:safora_mobile/state/navigation_provider.dart';

class EmergencyServicesScreen extends StatefulWidget {
  const EmergencyServicesScreen({super.key});

  @override
  State<EmergencyServicesScreen> createState() =>
      _EmergencyServicesScreenState();
}

class _EmergencyServicesScreenState extends State<EmergencyServicesScreen> {
  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addPostFrameCallback((_) {
      context.read<NavigationProvider>().loadNearbySafetyContext();
    });
  }

  @override
  Widget build(BuildContext context) {
    final nav = context.watch<NavigationProvider>();
    return Scaffold(
      appBar: AppBar(title: const Text('Nearby Emergency Services')),
      body: nav.isLoading
          ? const Center(child: CircularProgressIndicator())
          : nav.emergencyPois.isEmpty
              ? const Center(
                  child: Text('No mapped emergency POIs found nearby.'),
                )
              : ListView.builder(
                  padding: const EdgeInsets.all(12),
                  itemCount: nav.emergencyPois.length,
                  itemBuilder: (context, index) {
                    final poi = nav.emergencyPois[index];
                    return Card(
                      child: ListTile(
                        leading: const Icon(Icons.local_hospital,
                            color: Colors.redAccent),
                        title: Text(poi.name),
                        subtitle: Text(
                            '${poi.category} · ${poi.verificationStatus}'),
                        trailing: poi.phone != null ? Text(poi.phone!) : null,
                      ),
                    );
                  },
                ),
    );
  }
}
