import 'package:flutter/material.dart';
import 'package:provider/provider.dart';
import 'package:safora_mobile/models/geospatial_models.dart';
import 'package:safora_mobile/routing/app_router.dart';
import 'package:safora_mobile/state/navigation_provider.dart';

enum _SearchTarget { origin, destination }

class DestinationSearchScreen extends StatefulWidget {
  const DestinationSearchScreen({super.key});

  @override
  State<DestinationSearchScreen> createState() =>
      _DestinationSearchScreenState();
}

class _DestinationSearchScreenState extends State<DestinationSearchScreen> {
  final _originCtrl = TextEditingController();
  final _destinationCtrl = TextEditingController();
  _SearchTarget? _activeSearchTarget;
  bool _hasSearched = false;

  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addPostFrameCallback((_) {
      final nav = context.read<NavigationProvider>();
      if (nav.destination != null) {
        _destinationCtrl.text = nav.destinationLabel;
      }
      if (nav.currentPosition == null) {
        nav.refreshCurrentLocation();
      }
    });
  }

  @override
  void dispose() {
    _originCtrl.dispose();
    _destinationCtrl.dispose();
    super.dispose();
  }

  Future<void> _searchPlaces(_SearchTarget target, String rawQuery) async {
    final query = rawQuery.trim();
    if (query.isEmpty) {
      setState(() {
        _activeSearchTarget = null;
        _hasSearched = false;
      });
      context.read<NavigationProvider>().clearSearchResults();
      return;
    }
    setState(() {
      _activeSearchTarget = target;
      _hasSearched = true;
    });
    await context.read<NavigationProvider>().searchDestinationPlaces(query);
  }

  void _selectSuggestion(GeocodingPlace place) {
    final nav = context.read<NavigationProvider>();
    if (_activeSearchTarget == _SearchTarget.origin) {
      nav.setOrigin(place.position, place.displayName);
      _originCtrl.text = place.displayName;
    } else {
      nav.setDestination(place.position, place.displayName);
      _destinationCtrl.text = place.displayName;
    }
    setState(() {
      _activeSearchTarget = null;
      _hasSearched = false;
    });
    nav.clearSearchResults();
    FocusScope.of(context).unfocus();
  }

  Future<void> _findSafeRoutes() async {
    final nav = context.read<NavigationProvider>();
    final ok = await nav.calculateSafetyRoutes();
    if (!mounted) return;
    if (ok) {
      Navigator.pushReplacementNamed(context, AppRoutes.routeComparison);
    } else {
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(content: Text(nav.error ?? 'Unable to calculate routes')),
      );
    }
  }

  @override
  Widget build(BuildContext context) {
    final nav = context.watch<NavigationProvider>();
    final canCalculate =
        !nav.isLoading && nav.effectiveOrigin != null && nav.destination != null;

    return Scaffold(
      appBar: AppBar(title: const Text('Plan Safe Route')),
      body: ListView(
        padding: const EdgeInsets.all(16),
        children: [
          Card(
            child: Padding(
              padding: const EdgeInsets.all(12),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Row(
                    children: [
                      Icon(
                        nav.hasCustomOrigin
                            ? Icons.place_outlined
                            : Icons.my_location,
                        color: nav.effectiveOrigin != null
                            ? Colors.blue
                            : Colors.grey,
                      ),
                      const SizedBox(width: 8),
                      Expanded(
                        child: Column(
                          crossAxisAlignment: CrossAxisAlignment.start,
                          children: [
                            const Text(
                              'Starting location',
                              style: TextStyle(
                                fontSize: 12,
                                fontWeight: FontWeight.w600,
                              ),
                            ),
                            Text(nav.originLabel),
                          ],
                        ),
                      ),
                      if (nav.hasCustomOrigin)
                        TextButton(
                          onPressed: () {
                            _originCtrl.clear();
                            nav.useCurrentLocationAsOrigin();
                          },
                          child: const Text('Use GPS'),
                        )
                      else
                        IconButton(
                          tooltip: 'Refresh GPS',
                          icon: const Icon(Icons.refresh),
                          onPressed: nav.refreshCurrentLocation,
                        ),
                    ],
                  ),
                  if (!nav.hasCustomOrigin && nav.currentPosition == null) ...[
                    const SizedBox(height: 6),
                    Text(
                      nav.locationStatus,
                      style: TextStyle(
                        color: Colors.amber.shade900,
                        fontSize: 12,
                      ),
                    ),
                  ],
                  const SizedBox(height: 8),
                  TextField(
                    controller: _originCtrl,
                    textInputAction: TextInputAction.search,
                    onSubmitted: (q) => _searchPlaces(_SearchTarget.origin, q),
                    decoration: InputDecoration(
                      isDense: true,
                      hintText: 'Or search a different starting place...',
                      prefixIcon: const Icon(Icons.trip_origin, size: 18),
                      suffixIcon: IconButton(
                        tooltip: 'Search starting place',
                        icon: const Icon(Icons.search),
                        onPressed: () => _searchPlaces(
                            _SearchTarget.origin, _originCtrl.text),
                      ),
                      border: const OutlineInputBorder(),
                    ),
                  ),
                ],
              ),
            ),
          ),
          const SizedBox(height: 12),
          TextField(
            controller: _destinationCtrl,
            textInputAction: TextInputAction.search,
            onSubmitted: (q) => _searchPlaces(_SearchTarget.destination, q),
            decoration: InputDecoration(
              labelText: 'Destination',
              hintText: 'Search Pune locality or place (e.g. Baner, Kothrud)',
              prefixIcon: const Icon(Icons.location_pin, color: Colors.red),
              suffixIcon: IconButton(
                tooltip: 'Search destination',
                icon: const Icon(Icons.search),
                onPressed: () => _searchPlaces(
                    _SearchTarget.destination, _destinationCtrl.text),
              ),
              border: const OutlineInputBorder(),
            ),
          ),
          const SizedBox(height: 8),
          Align(
            alignment: Alignment.centerRight,
            child: TextButton.icon(
              onPressed: () => Navigator.pushNamed(context, AppRoutes.map),
              icon: const Icon(Icons.map_outlined),
              label: const Text('Or pick destination on map'),
            ),
          ),
          if (nav.isLoading && _activeSearchTarget != null)
            const Padding(
              padding: EdgeInsets.symmetric(vertical: 8),
              child: LinearProgressIndicator(),
            ),
          if (_activeSearchTarget != null && !nav.isLoading)
            _buildSuggestionsCard(nav),
          if (nav.error != null && _activeSearchTarget == null)
            Padding(
              padding: const EdgeInsets.only(top: 8),
              child: Text(
                nav.error!,
                style: const TextStyle(color: Colors.red),
              ),
            ),
          const SizedBox(height: 16),
          SegmentedButton<String>(
            segments: const [
              ButtonSegment(value: 'WALKING', label: Text('Walking')),
              ButtonSegment(value: 'DRIVING', label: Text('Driving')),
            ],
            selected: {nav.travelMode},
            onSelectionChanged: (s) => nav.setTravelMode(s.first),
          ),
          const SizedBox(height: 20),
          FilledButton.icon(
            onPressed: canCalculate ? _findSafeRoutes : null,
            icon: nav.isLoading && _activeSearchTarget == null
                ? const SizedBox(
                    height: 18,
                    width: 18,
                    child: CircularProgressIndicator(strokeWidth: 2),
                  )
                : const Icon(Icons.shield_outlined),
            label: const Text('Find Safe Routes'),
          ),
        ],
      ),
    );
  }

  Widget _buildSuggestionsCard(NavigationProvider nav) {
    if (nav.error != null) {
      return Card(
        child: Padding(
          padding: const EdgeInsets.all(12),
          child: Text(nav.error!, style: const TextStyle(color: Colors.red)),
        ),
      );
    }
    if (_hasSearched && nav.searchResults.isEmpty) {
      return const Card(
        child: Padding(
          padding: EdgeInsets.all(12),
          child: Text('No matching Pune places found. Try another search.'),
        ),
      );
    }
    return Card(
      child: ListView.separated(
        shrinkWrap: true,
        physics: const NeverScrollableScrollPhysics(),
        itemCount: nav.searchResults.length,
        separatorBuilder: (_, _) => const Divider(height: 1),
        itemBuilder: (context, index) {
          final place = nav.searchResults[index];
          return ListTile(
            dense: true,
            leading: const Icon(Icons.place_outlined),
            title: Text(
              place.displayName,
              maxLines: 2,
              overflow: TextOverflow.ellipsis,
            ),
            subtitle: Text(place.type),
            onTap: () => _selectSuggestion(place),
          );
        },
      ),
    );
  }
}
