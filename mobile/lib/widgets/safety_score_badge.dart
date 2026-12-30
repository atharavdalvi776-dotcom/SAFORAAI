import 'package:flutter/material.dart';

class SafetyScoreBadge extends StatelessWidget {
  const SafetyScoreBadge({
    super.key,
    required this.score,
    required this.confidence,
  });

  final int score;
  final String confidence;

  @override
  Widget build(BuildContext context) {
    final isInsufficient = confidence == 'INSUFFICIENT_DATA';
    final color = isInsufficient
        ? Colors.blueGrey.shade700
        : switch (score) {
            >= 75 => const Color(0xFF1B8A5A),
            >= 50 => const Color(0xFFD9822B),
            _ => const Color(0xFFC0392B),
          };
    final confidenceLabel = isInsufficient
        ? 'Insufficient safety evidence'
        : confidence.replaceAll('_', ' ');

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
            confidenceLabel,
            textAlign: TextAlign.center,
            style: TextStyle(
              color: color,
              fontSize: 10,
              fontWeight: FontWeight.w600,
            ),
          ),
        ],
      ),
    );
  }
}
