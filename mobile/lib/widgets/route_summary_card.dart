import 'package:flutter/material.dart';
import 'package:safora_mobile/models/route_models.dart';
import 'package:safora_mobile/widgets/safety_score_badge.dart';

class RouteSummaryCard extends StatelessWidget {
  const RouteSummaryCard({
    super.key,
    required this.route,
    required this.onTap,
    this.isSelected = false,
    this.titleOverride,
  });

  final ScoredRoute route;
  final VoidCallback onTap;
  final bool isSelected;
  final String? titleOverride;

  @override
  Widget build(BuildContext context) {
    final minutes = (route.durationSeconds / 60).round();
    final km = (route.distanceMeters / 1000).toStringAsFixed(2);
    final label = titleOverride ??
        (route.categories.isEmpty
            ? 'Alternative ${route.routeIndex + 1}'
            : route.categories.join(' · '));

    return Card(
      elevation: isSelected ? 3 : 1,
      shape: RoundedRectangleBorder(
        borderRadius: BorderRadius.circular(16),
        side: BorderSide(
          color: isSelected
              ? Theme.of(context).colorScheme.primary
              : Colors.grey.shade300,
          width: isSelected ? 2 : 1,
        ),
      ),
      child: InkWell(
        borderRadius: BorderRadius.circular(16),
        onTap: onTap,
        child: Padding(
          padding: const EdgeInsets.all(14),
          child: Row(
            children: [
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(
                      label,
                      style: Theme.of(context)
                          .textTheme
                          .titleSmall
                          ?.copyWith(fontWeight: FontWeight.w700),
                    ),
                    const SizedBox(height: 6),
                    Text('$minutes min · $km km · ${route.travelMode}'),
                    if (route.streetNames.isNotEmpty) ...[
                      const SizedBox(height: 4),
                      Text(
                        'Via ${route.streetNames.take(2).join(', ')}',
                        style: Theme.of(context).textTheme.bodySmall,
                        maxLines: 1,
                        overflow: TextOverflow.ellipsis,
                      ),
                    ],
                    const SizedBox(height: 6),
                    Wrap(
                      spacing: 6,
                      runSpacing: 4,
                      children: [
                        _factorPill(
                            'Lights', route.factors.streetlightCoverage),
                        _factorPill('Roads', route.factors.roadCharacteristics),
                        _factorPill('SOS/POI', route.factors.emergencyAccess),
                        _factorPill('Crime', route.factors.crimeRisk),
                      ],
                    ),
                    if (route.missingDataNotices.isNotEmpty) ...[
                      const SizedBox(height: 4),
                      Text(
                        route.missingDataNotices.first,
                        style: Theme.of(context)
                            .textTheme
                            .bodySmall
                            ?.copyWith(color: Colors.amber.shade900),
                        maxLines: 1,
                        overflow: TextOverflow.ellipsis,
                      ),
                    ],
                  ],
                ),
              ),
              const SizedBox(width: 12),
              SafetyScoreBadge(
                score: route.safetyScore,
                confidence: route.confidence,
                classification: route.classification,
              ),
            ],
          ),
        ),
      ),
    );
  }

  Widget _factorPill(String label, int? value) {
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 6, vertical: 2),
      decoration: BoxDecoration(
        color: Colors.grey.shade100,
        borderRadius: BorderRadius.circular(8),
        border: Border.all(color: Colors.grey.shade300),
      ),
      child: Text(
        '$label: ${value ?? 'N/A'}',
        style: const TextStyle(fontSize: 10, fontWeight: FontWeight.w500),
      ),
    );
  }
}
