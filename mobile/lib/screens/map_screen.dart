import 'package:flutter/material.dart';
import 'package:flutter_map/flutter_map.dart';
import 'package:latlong2/latlong.dart';
import 'package:provider/provider.dart';
import 'package:safora_mobile/models/geospatial_models.dart';
import 'package:safora_mobile/models/route_models.dart';
import 'package:safora_mobile/routing/app_router.dart';
import 'package:safora_mobile/state/navigation_provider.dart';

class MapScreen extends StatefulWidget {
  const MapScreen({super.key});

  @override
  State<MapScreen> createState() => _MapScreenState();
}

class _MapScreenState extends State<MapScreen> {
  static final LatLngBounds _puneBounds = LatLngBounds(
    const LatLng(18.4000, 73.6800),
    const LatLng(18.6800, 74.0200),
  );

  late final MapController _mapController;
  final TextEditingController _searchController = TextEditingController();
  bool _showDropdown = false;
  bool _hasSearched = false;

  @override
  void initState() {
    super.initState();
    _mapController = MapController();
    WidgetsBinding.instance.addPostFrameCallback((_) {
      context.read<NavigationProvider>().loadNearbySafetyContext();
    });
  }

  @override
  void dispose() {
    _mapController.dispose();
    _searchController.dispose();
    super.dispose();
  }

  Future<void> _recenterToMyLocation() async {
    final nav = context.read<NavigationProvider>();
    await nav.refreshCurrentLocation();
    if (!mounted) return;

    final target = nav.currentPosition;
    if (target != null && _puneBounds.contains(target)) {
      _mapController.move(target, 15.0);
    } else if (target == null) {
      _mapController.move(_puneBounds.center, 13.0);
    }

    if (!nav.locationPermissionGranted) {
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(content: Text(nav.locationStatus)),
      );
    }
  }

  void _handleMapTap(TapPosition _, LatLng point) {
    final label =
        'Pinned (${point.latitude.toStringAsFixed(4)}, ${point.longitude.toStringAsFixed(4)})';
    context.read<NavigationProvider>().setDestination(point, label);
    if (_showDropdown) {
      setState(() => _showDropdown = false);
    }
    FocusScope.of(context).unfocus();
  }

  Future<void> _runSearch() async {
    final query = _searchController.text.trim();
    if (query.isEmpty) {
      setState(() {
        _showDropdown = false;
        _hasSearched = false;
      });
      return;
    }
    setState(() {
      _showDropdown = true;
      _hasSearched = true;
    });
    await context.read<NavigationProvider>().searchDestinationPlaces(query);
  }

  void _selectSearchResult(GeocodingPlace place) {
    final nav = context.read<NavigationProvider>();
    nav.setDestination(place.position, place.displayName);
    _mapController.move(place.position, 15.0);
    _searchController.text = place.displayName;
    setState(() => _showDropdown = false);
    FocusScope.of(context).unfocus();
  }

  @override
  Widget build(BuildContext context) {
    final nav = context.watch<NavigationProvider>();
    final selected = nav.selectedRoute;

    return Scaffold(
      appBar: AppBar(
        title: const Text('Pune Safety Map'),
        actions: [
          IconButton(
            icon: const Icon(Icons.compare_arrows),
            onPressed: () =>
                Navigator.pushNamed(context, AppRoutes.routeComparison),
          ),
        ],
      ),
      floatingActionButton: FloatingActionButton(
        onPressed: _recenterToMyLocation,
        tooltip: 'My Location',
        child: const Icon(Icons.my_location),
      ),
      body: Stack(
        children: [
          FlutterMap(
            mapController: _mapController,
            options: MapOptions(
              initialCenter: (nav.effectiveOrigin != null &&
                      _puneBounds.contains(nav.effectiveOrigin!))
                  ? nav.effectiveOrigin!
                  : _puneBounds.center,
              initialZoom: 13.5,
              minZoom: 11.0,
              maxZoom: 18.0,
              cameraConstraint: CameraConstraint.contain(bounds: _puneBounds),
              onTap: _handleMapTap,
            ),
            children: [
              TileLayer(
                urlTemplate: 'https://tile.openstreetmap.org/{z}/{x}/{y}.png',
                userAgentPackageName: 'com.safora.safora_mobile',
              ),
              if (_buildPolylines(context, nav, selected).isNotEmpty)
                PolylineLayer(
                  polylines: _buildPolylines(context, nav, selected),
                ),
              MarkerLayer(
                markers: [
                  if (nav.effectiveOrigin != null)
                    Marker(
                      point: nav.effectiveOrigin!,
                      width: 36,
                      height: 36,
                      child: const Icon(Icons.my_location, color: Colors.blue),
                    ),
                  if (nav.destination != null)
                    Marker(
                      key: const ValueKey('destination-marker'),
                      point: nav.destination!,
                      width: 38,
                      height: 38,
                      child: const Icon(
                        Icons.location_pin,
                        color: Colors.red,
                        size: 36,
                      ),
                    ),
                  ...nav.emergencyPois.map(
                    (poi) => Marker(
                      point: poi.position,
                      width: 32,
                      height: 32,
                      child: Tooltip(
                        message: '${poi.name} (${poi.category})',
                        child: const Icon(
                          Icons.local_hospital,
                          color: Colors.green,
                        ),
                      ),
                    ),
                  ),
                  ...nav.streetlights.map(
                    (sl) => Marker(
                      point: sl.position,
                      width: 16,
                      height: 16,
                      child: Icon(
                        Icons.lightbulb,
                        size: 14,
                        color: sl.operationalStatus == 'OPERATIONAL'
                            ? Colors.amber
                            : Colors.grey,
                      ),
                    ),
                  ),
                ],
              ),
            ],
          ),
          Positioned(
            top: 12,
            left: 12,
            right: 12,
            child: Column(
              mainAxisSize: MainAxisSize.min,
              children: [
                Material(
                  elevation: 3,
                  borderRadius: BorderRadius.circular(14),
                  child: Column(
                    mainAxisSize: MainAxisSize.min,
                    children: [
                      TextField(
                        controller: _searchController,
                        textInputAction: TextInputAction.search,
                        onSubmitted: (_) => _runSearch(),
                        decoration: InputDecoration(
                          hintText: 'Search Pune destination (e.g. Baner)',
                          border: InputBorder.none,
                          contentPadding: const EdgeInsets.symmetric(
                            horizontal: 14,
                            vertical: 14,
                          ),
                          prefixIcon: const Icon(Icons.search),
                          suffixIcon: Row(
                            mainAxisSize: MainAxisSize.min,
                            children: [
                              if (_searchController.text.isNotEmpty)
                                IconButton(
                                  icon: const Icon(Icons.clear),
                                  onPressed: () {
                                    _searchController.clear();
                                    setState(() {
                                      _showDropdown = false;
                                      _hasSearched = false;
                                    });
                                  },
                                ),
                              IconButton(
                                icon: const Icon(Icons.arrow_forward),
                                tooltip: 'Search',
                                onPressed: _runSearch,
                              ),
                            ],
                          ),
                        ),
                      ),
                      if (nav.isLoading && _showDropdown)
                        const LinearProgressIndicator(minHeight: 2),
                    ],
                  ),
                ),
                if (_showDropdown) ...[
                  const SizedBox(height: 6),
                  Material(
                    elevation: 3,
                    borderRadius: BorderRadius.circular(12),
                    child: ConstrainedBox(
                      constraints: const BoxConstraints(maxHeight: 220),
                      child: _buildSearchDropdown(nav),
                    ),
                  ),
                ],
              ],
            ),
          ),
          if (nav.destination != null)
            Positioned(
              left: 12,
              right: 80,
              bottom: 16,
              child: Material(
                elevation: 2,
                borderRadius: BorderRadius.circular(12),
                child: Padding(
                  padding: const EdgeInsets.symmetric(
                    horizontal: 12,
                    vertical: 10,
                  ),
                  child: Row(
                    children: [
                      const Icon(Icons.location_pin, color: Colors.red),
                      const SizedBox(width: 8),
                      Expanded(
                        child: Text(
                          nav.destinationLabel,
                          maxLines: 2,
                          overflow: TextOverflow.ellipsis,
                          style: Theme.of(context).textTheme.bodyMedium,
                        ),
                      ),
                    ],
                  ),
                ),
              ),
            ),
        ],
      ),
    );
  }

  Widget _buildSearchDropdown(NavigationProvider nav) {
    if (nav.isLoading) {
      return const Padding(
        padding: EdgeInsets.all(14),
        child: Text('Searching Pune...'),
      );
    }
    if (nav.error != null) {
      return Padding(
        padding: const EdgeInsets.all(14),
        child: Text(
          'Search failed: ${nav.error}',
          style: const TextStyle(color: Colors.red),
        ),
      );
    }
    if (_hasSearched && nav.searchResults.isEmpty) {
      return const Padding(
        padding: EdgeInsets.all(14),
        child: Text('No matching Pune locations found.'),
      );
    }
    return ListView.separated(
      shrinkWrap: true,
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
          onTap: () => _selectSearchResult(place),
        );
      },
    );
  }

  List<Polyline> _buildPolylines(
    BuildContext context,
    NavigationProvider nav,
    ScoredRoute? selected,
  ) {
    final all = nav.comparison?.allRoutes ??
        (selected != null ? [selected] : const <ScoredRoute>[]);
    if (all.isEmpty) return const [];

    final seenGeometries = <String>{};
    final muted = <Polyline>[];
    Polyline? highlighted;

    for (final route in all) {
      if (route.geometry.isEmpty) continue;
      final key = route.geometry
          .map((p) =>
              '${p.latitude.toStringAsFixed(5)},${p.longitude.toStringAsFixed(5)}')
          .join(';');
      if (!seenGeometries.add(key)) continue;

      final isSelected = selected?.routeIndex == route.routeIndex;
      if (isSelected) {
        highlighted = Polyline(
          points: route.geometry,
          strokeWidth: 6,
          color: Theme.of(context).colorScheme.primary,
        );
      } else {
        muted.add(
          Polyline(
            points: route.geometry,
            strokeWidth: 4,
            color: Colors.blueGrey.withValues(alpha: 0.55),
          ),
        );
      }
    }

    return [
      ...muted,
      ?highlighted,
    ];
  }
}
