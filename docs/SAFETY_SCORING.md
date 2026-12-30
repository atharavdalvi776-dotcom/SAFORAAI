# SaforaAI Explainable Safety Scoring Formula

## 1. Core Principles
- **Never guarantee safety:** Every comparison response includes a disclaimer stating that scores are estimates based on available datasets.
- **Missing data is never treated as safe:** Missing crime-risk, streetlight, or road-lighting records produce `null` factor scores, lower `SafetyConfidence`, and explicit `missingDataNotices`.

## 2. Factors & Weights
| Factor | Weight | Source |
| :--- | :--- | :--- |
| `streetlightCoverage` | `0.35` | `streetlights` within corridor (`ST_DWithin`), weighted by `OPERATIONAL` vs `UNKNOWN` vs `NON_OPERATIONAL` and penalized if unverified |
| `roadCharacteristics` | `0.25` | `road_segments` intersecting corridor (`highway_type` + road dataset's own `lit_status`) |
| `emergencyAccess` | `0.20` | `emergency_pois` within corridor per km |
| `crimeRisk` | `0.20` | `RiskAssessmentProvider` (Python FastAPI ML service in Phase 6; `null` when unavailable) |

## 3. Confidence & Uncertainty Dampening
- **`HIGH`:** All 4 factors available and fresh (`<= 180` days). Certainty factor `1.00`.
- **`MEDIUM`:** 3 factors available and fresh. Certainty factor `0.90`.
- **`LOW`:** 2 factors available or any stale records (`> 180` days). Certainty factor `0.75`.
- **`INSUFFICIENT_DATA`:** `<= 1` factor available. Certainty factor `0.50`.

The final score pulls raw weighted averages toward `50` by the certainty factor (and defaults to `35` when zero datasets are available, so unmapped routes never outrank routes with positive safety evidence):
$$\text{safetyScore} = \text{clamp}\!\left(\text{round}\!\left(50 + (\text{rawAvg} - 50) \times \text{certaintyFactor}\right), 0, 100\right)$$

## 4. Route Selection
- **FASTEST:** Minimum `durationSeconds`.
- **SAFEST:** Maximum `safetyScore` (tie-broken by shorter duration).
- **BALANCED:** Maximizes `0.60 * safetyScore + 0.40 * timeEfficiency`, where `timeEfficiency = min(100, (minDuration / duration) * 100)`.
