import 'package:flutter/material.dart';
import 'package:provider/provider.dart';
import 'package:safora_mobile/state/auth_provider.dart';
import 'package:safora_mobile/state/navigation_provider.dart';
import 'package:safora_mobile/state/safety_circle_provider.dart';

class JourneySharingScreen extends StatefulWidget {
  const JourneySharingScreen({super.key});

  @override
  State<JourneySharingScreen> createState() => _JourneySharingScreenState();
}

class _JourneySharingScreenState extends State<JourneySharingScreen> {
  bool _consentGiven = false;

  @override
  Widget build(BuildContext context) {
    final auth = context.watch<AuthProvider>();
    final nav = context.watch<NavigationProvider>();
    final circle = context.watch<SafetyCircleProvider>();
    final active = circle.activeJourney;

    return Scaffold(
      appBar: AppBar(title: const Text('Live Journey Sharing')),
      body: Padding(
        padding: const EdgeInsets.all(20),
        child: !auth.isAuthenticated
            ? const Center(child: Text('Sign in to share your live journey.'))
            : Column(
                crossAxisAlignment: CrossAxisAlignment.stretch,
                children: [
                  if (active != null && active.status == 'ACTIVE') ...[
                    Card(
                      color: Colors.green.shade50,
                      child: ListTile(
                        leading: const Icon(Icons.broadcast_on_personal,
                            color: Colors.green),
                        title: const Text('Live Location Sharing Active'),
                        subtitle: Text('Share code: ${active.shareCode}'),
                      ),
                    ),
                    const SizedBox(height: 16),
                    OutlinedButton(
                      onPressed: circle.completeActiveJourney,
                      child: const Text('Complete & Stop Sharing'),
                    ),
                  ] else ...[
                    CheckboxListTile(
                      value: _consentGiven,
                      onChanged: (v) =>
                          setState(() => _consentGiven = v ?? false),
                      title: const Text(
                        'I consent to share my live route coordinates with my Safety Circle.',
                      ),
                    ),
                    const SizedBox(height: 16),
                    FilledButton(
                      onPressed: (!_consentGiven ||
                              circle.isLoading ||
                              nav.effectiveOrigin == null)
                          ? null
                          : () {
                              final origin = nav.effectiveOrigin!;
                              final dest = nav.destination ?? origin;
                              circle.startJourney(
                                originLat: origin.latitude,
                                originLng: origin.longitude,
                                destLat: dest.latitude,
                                destLng: dest.longitude,
                                consentGiven: true,
                              );
                            },
                      child: const Text('Start Journey Sharing'),
                    ),
                  ],
                ],
              ),
      ),
    );
  }
}
