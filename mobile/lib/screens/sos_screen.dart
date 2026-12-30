import 'package:flutter/material.dart';
import 'package:provider/provider.dart';
import 'package:safora_mobile/state/auth_provider.dart';
import 'package:safora_mobile/state/navigation_provider.dart';
import 'package:safora_mobile/state/safety_circle_provider.dart';

class SosScreen extends StatefulWidget {
  const SosScreen({super.key});

  @override
  State<SosScreen> createState() => _SosScreenState();
}

class _SosScreenState extends State<SosScreen> {
  final _noteCtrl = TextEditingController();

  @override
  void dispose() {
    _noteCtrl.dispose();
    super.dispose();
  }

  Future<void> _confirmAndTrigger() async {
    final confirmed = await showDialog<bool>(
      context: context,
      builder: (ctx) => AlertDialog(
        title: const Text('Confirm Emergency SOS'),
        content: const Text(
          'This will record an active SOS event with your current coordinates. Confirm only if you need assistance.',
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(ctx, false),
            child: const Text('Cancel'),
          ),
          FilledButton(
            style: FilledButton.styleFrom(backgroundColor: Colors.red.shade700),
            onPressed: () => Navigator.pop(ctx, true),
            child: const Text('Confirm SOS'),
          ),
        ],
      ),
    );

    if (confirmed != true || !mounted) return;
    final nav = context.read<NavigationProvider>();
    final pos = nav.effectiveOrigin;
    if (pos == null) {
      ScaffoldMessenger.of(context).showSnackBar(
        const SnackBar(
            content: Text('Location unavailable. Enable GPS before sending SOS.')),
      );
      return;
    }
    final circle = context.read<SafetyCircleProvider>();
    final event = await circle.triggerSos(
      latitude: pos.latitude,
      longitude: pos.longitude,
      note: _noteCtrl.text.trim(),
      confirmed: true,
    );
    if (!mounted) return;
    if (event != null) {
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(content: Text('${event.status}: ${event.notice}')),
      );
    } else {
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(content: Text(circle.error ?? 'Failed to trigger SOS')),
      );
    }
  }

  @override
  Widget build(BuildContext context) {
    final auth = context.watch<AuthProvider>();
    final circle = context.watch<SafetyCircleProvider>();

    return Scaffold(
      appBar: AppBar(title: const Text('Emergency SOS')),
      body: Padding(
        padding: const EdgeInsets.all(20),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            if (!auth.isAuthenticated)
              const Card(
                child: Padding(
                  padding: EdgeInsets.all(14),
                  child: Text('Please sign in to send SOS events to your account.'),
                ),
              ),
            TextField(
              controller: _noteCtrl,
              decoration: const InputDecoration(
                labelText: 'Optional note for responders / contacts',
              ),
            ),
            const SizedBox(height: 20),
            FilledButton.icon(
              style: FilledButton.styleFrom(
                backgroundColor: Colors.red.shade700,
                padding: const EdgeInsets.symmetric(vertical: 18),
              ),
              onPressed: (!auth.isAuthenticated || circle.isLoading)
                  ? null
                  : _confirmAndTrigger,
              icon: const Icon(Icons.sos),
              label: const Text('Activate SOS (Confirmation Required)'),
            ),
            const SizedBox(height: 20),
            Text('Recent SOS Events',
                style: Theme.of(context).textTheme.titleMedium),
            const SizedBox(height: 8),
            Expanded(
              child: ListView.builder(
                itemCount: circle.sosHistory.length,
                itemBuilder: (context, index) {
                  final e = circle.sosHistory[index];
                  return ListTile(
                    leading: const Icon(Icons.warning_amber_rounded,
                        color: Colors.red),
                    title: Text('${e.status} · ${e.deliveryStatus}'),
                    subtitle: Text(e.notice),
                  );
                },
              ),
            ),
          ],
        ),
      ),
    );
  }
}
