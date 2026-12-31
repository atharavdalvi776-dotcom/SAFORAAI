import 'package:flutter/material.dart';
import 'package:provider/provider.dart';
import 'package:safora_mobile/state/navigation_provider.dart';
import 'package:safora_mobile/widgets/glass_container.dart';
import 'package:safora_mobile/widgets/safety_score_badge.dart';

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
    final km = (route.distanceMeters / 1000).toStringAsFixed(2);
    final mins = (route.durationSeconds / 60).round();

    return GlassBackground(
      child: Scaffold(
        backgroundColor: Colors.transparent,
        appBar: AppBar(title: const Text('Safety Score Breakdown')),
        body: ListView(
        padding: const EdgeInsets.all(16),
        children: [
          Card(
            child: Padding(
              padding: const EdgeInsets.all(16),
              child: Row(
                children: [
                  Expanded(
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Text(
                          'Route ${route.routeIndex + 1} · ${route.travelMode}',
                          style: Theme.of(context)
                              .textTheme
                              .titleMedium
                              ?.copyWith(fontWeight: FontWeight.w700),
                        ),
                        const SizedBox(height: 4),
                        Text('$mins min · $km km'),
                      ],
                    ),
                  ),
                  SafetyScoreBadge(
                    score: route.safetyScore,
                    confidence: route.confidence,
                    classification: route.classification,
                  ),
                ],
              ),
            ),
          ),
          const SizedBox(height: 14),
          Card(
            child: Padding(
              padding: const EdgeInsets.all(16),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text('Scoring Factors',
                      style: Theme.of(context)
                          .textTheme
                          .titleMedium
                          ?.copyWith(fontWeight: FontWeight.w700)),
                  const SizedBox(height: 12),
                  _FactorBar('Streetlight Coverage', f.streetlightCoverage,
                      Icons.lightbulb_outline),
                  _FactorBar('Road Characteristics', f.roadCharacteristics,
                      Icons.add_road),
                  _FactorBar('Emergency Access', f.emergencyAccess,
                      Icons.local_hospital_outlined),
                  _FactorBar('Crime-Risk Assessment', f.crimeRisk,
                      Icons.shield_outlined),
                ],
              ),
            ),
          ),
          const SizedBox(height: 14),
          if (route.explanation.isNotEmpty)
            Card(
              child: Padding(
                padding: const EdgeInsets.all(12),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Padding(
                      padding: const EdgeInsets.symmetric(
                          horizontal: 4, vertical: 4),
                      child: Text('Evidence & Findings',
                          style: Theme.of(context)
                              .textTheme
                              .titleMedium
                              ?.copyWith(fontWeight: FontWeight.w700)),
                    ),
                    ...route.explanation.map((e) => ListTile(
                          dense: true,
                          leading: const Icon(Icons.check_circle_outline,
                              color: Color(0xFF1B8A5A)),
                          title: Text(e),
                        )),
                  ],
                ),
              ),
            ),
          if (route.missingDataNotices.isNotEmpty) ...[
            const SizedBox(height: 14),
            Card(
              color: Colors.amber.shade50,
              child: Padding(
                padding: const EdgeInsets.all(12),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Padding(
                      padding: const EdgeInsets.symmetric(
                          horizontal: 4, vertical: 4),
                      child: Text('Missing or Unverified Data',
                          style: Theme.of(context)
                              .textTheme
                              .titleMedium
                              ?.copyWith(fontWeight: FontWeight.w700)),
                    ),
                    ...route.missingDataNotices.map((n) => ListTile(
                          dense: true,
                          leading: Icon(Icons.info_outline,
                              color: Colors.amber.shade800),
                          title: Text(n),
                        )),
                  ],
                ),
              ),
            ),
            const SizedBox(height: 24),
          ],
        ],
      ),
      ),
    );
  }
}

class _FactorBar extends StatelessWidget {
  const _FactorBar(this.label, this.score, this.icon);

  final String label;
  final int? score;
  final IconData icon;

  @override
  Widget build(BuildContext context) {
    final barColor = score == null
        ? Colors.grey.shade400
        : score! > 60
            ? const Color(0xFF1B8A5A)
            : score! >= 50
                ? const Color(0xFFD9822B)
                : const Color(0xFFC0392B);

    return Padding(
      padding: const EdgeInsets.only(bottom: 12),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Row(
            children: [
              Icon(icon, size: 16, color: Colors.grey.shade700),
              const SizedBox(width: 8),
              Expanded(
                child: Text(label,
                    style: const TextStyle(fontWeight: FontWeight.w600)),
              ),
              Text(
                score == null ? 'Unavailable' : '$score / 100',
                style: TextStyle(
                  fontWeight: FontWeight.w700,
                  color: score == null ? Colors.grey : barColor,
                ),
              ),
            ],
          ),
          const SizedBox(height: 6),
          ClipRRect(
            borderRadius: BorderRadius.circular(6),
            child: LinearProgressIndicator(
              value: score == null ? 0.0 : (score! / 100.0).clamp(0.0, 1.0),
              minHeight: 7,
              backgroundColor: Colors.grey.shade200,
              valueColor: AlwaysStoppedAnimation<Color>(barColor),
            ),
          ),
        ],
      ),
    );
  }
}
