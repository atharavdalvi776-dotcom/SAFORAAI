import 'package:flutter/material.dart';

class SafetyScoreBadge extends StatelessWidget {
  const SafetyScoreBadge({
    super.key,
    required this.score,
    required this.confidence,
    this.classification,
  });

  final int score;
  final String confidence;
  final String? classification;

  @override
  Widget build(BuildContext context) {
    final isInsufficient = confidence == 'INSUFFICIENT_DATA' ||
        classification == 'INSUFFICIENT_DATA';
    final resolvedClass = isInsufficient
        ? 'INSUFFICIENT_DATA'
        : (classification ??
            (score > 60
                ? 'GOOD'
                : score >= 50
                    ? 'MODERATE'
                    : 'LOW'));
    final color = switch (resolvedClass) {
      'GOOD' => const Color(0xFF1B8A5A),
      'MODERATE' => const Color(0xFFD9822B),
      'LOW' => const Color(0xFFC0392B),
      _ => Colors.blueGrey.shade700,
    };
    final statusLabel = switch (resolvedClass) {
      'GOOD' => 'GOOD',
      'MODERATE' => 'MODERATE',
      'LOW' => 'LOW',
      _ => 'Insufficient safety evidence',
    };
    final confidenceLabel = isInsufficient
        ? null
        : 'Confidence: ${confidence.replaceAll('_', ' ')}';

    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 8),
      decoration: BoxDecoration(
        color: color.withValues(alpha: 0.12),
        borderRadius: BorderRadius.circular(14),
        border: Border.all(color: color.withValues(alpha: 0.4)),
      ),
      child: Column(
        mainAxisSize: MainAxisSize.min,
        children: [
          Text(
            '$score / 100',
            style: TextStyle(
              color: color,
              fontWeight: FontWeight.w700,
              fontSize: 16,
            ),
          ),
          Text(
            statusLabel,
            textAlign: TextAlign.center,
            style: TextStyle(
              color: color,
              fontSize: 11,
              fontWeight: FontWeight.w700,
            ),
          ),
          if (confidenceLabel != null)
            Text(
              confidenceLabel,
              textAlign: TextAlign.center,
              style: TextStyle(
                color: color.withValues(alpha: 0.9),
                fontSize: 9.5,
                fontWeight: FontWeight.w500,
              ),
            ),
        ],
      ),
    );
  }
}
