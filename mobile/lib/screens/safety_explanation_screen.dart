import 'package:flutter/material.dart';
import 'package:provider/provider.dart';
import 'package:safora_mobile/state/navigation_provider.dart';

class SafetyExplanationScreen extends StatelessWidget {
  const SafetyExplanationScreen({super.key});

  @override
  Widget build(BuildContext context) {
    final route = context.watch<NavigationProvider>().selectedRoute;
    if (route == null) {
      return Scaffold(
        appBar: AppBar(title: const Text('Safety Explanation')),
        body: const Center(child: Text('No route selected.')),
      );
    }

    final f = route.factors;
    return Scaffold(
      appBar: AppBar(title: const Text('Safety Score Breakdown')),
      body: ListView(
        padding: const EdgeInsets.all(16),
        children: [
          _FactorTile('Streetlight Coverage', f.streetlightCoverage),
          _FactorTile('Road Characteristics', f.roadCharacteristics),
          _FactorTile('Emergency Access', f.emergencyAccess),
          _FactorTile('Crime-Risk Assessment', f.crimeRisk),
          const Divider(height: 28),
          Text('Evidence & Findings',
              style: Theme.of(context).textTheme.titleMedium),
          ...route.explanation.map((e) => ListTile(
                leading: const Icon(Icons.check_circle_outline),
                title: Text(e),
              )),
          if (route.missingDataNotices.isNotEmpty) ...[
            const SizedBox(height: 12),
            Text('Missing or Unverified Data',
                style: Theme.of(context).textTheme.titleMedium),
            ...route.missingDataNotices.map((n) => ListTile(
                  leading: Icon(Icons.info_outline,
                      color: Colors.amber.shade800),
                  title: Text(n),
                )),
          ],
        ],
      ),
    );
  }
}

class _FactorTile extends StatelessWidget {
  const _FactorTile(this.label, this.score);

  final String label;
  final int? score;

  @override
  Widget build(BuildContext context) {
    return ListTile(
      title: Text(label),
      trailing: Text(
        score == null ? 'Unavailable' : '$score / 100',
        style: TextStyle(
          fontWeight: FontWeight.w700,
          color: score == null ? Colors.grey : null,
        ),
      ),
    );
  }
}
