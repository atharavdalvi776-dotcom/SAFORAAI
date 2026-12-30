import 'package:flutter/material.dart';
import 'package:provider/provider.dart';
import 'package:safora_mobile/state/auth_provider.dart';
import 'package:safora_mobile/state/safety_circle_provider.dart';

class TrustedContactsScreen extends StatefulWidget {
  const TrustedContactsScreen({super.key});

  @override
  State<TrustedContactsScreen> createState() => _TrustedContactsScreenState();
}

class _TrustedContactsScreenState extends State<TrustedContactsScreen> {
  final _nameCtrl = TextEditingController();
  final _phoneCtrl = TextEditingController();
  final _relCtrl = TextEditingController();

  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addPostFrameCallback((_) {
      if (context.read<AuthProvider>().isAuthenticated) {
        context.read<SafetyCircleProvider>().loadContacts();
      }
    });
  }

  @override
  void dispose() {
    _nameCtrl.dispose();
    _phoneCtrl.dispose();
    _relCtrl.dispose();
    super.dispose();
  }

  Future<void> _add() async {
    if (_nameCtrl.text.trim().isEmpty || _phoneCtrl.text.trim().isEmpty) return;
    final ok = await context.read<SafetyCircleProvider>().addContact(
          name: _nameCtrl.text.trim(),
          phone: _phoneCtrl.text.trim(),
          relationship: _relCtrl.text.trim(),
        );
    if (ok && mounted) {
      _nameCtrl.clear();
      _phoneCtrl.clear();
      _relCtrl.clear();
    }
  }

  @override
  Widget build(BuildContext context) {
    final auth = context.watch<AuthProvider>();
    final circle = context.watch<SafetyCircleProvider>();

    return Scaffold(
      appBar: AppBar(title: const Text('Safety Circle')),
      body: !auth.isAuthenticated
          ? const Center(child: Text('Sign in to manage trusted contacts.'))
          : Column(
              children: [
                Padding(
                  padding: const EdgeInsets.all(16),
                  child: Column(
                    children: [
                      TextField(
                        controller: _nameCtrl,
                        decoration:
                            const InputDecoration(labelText: 'Contact Name'),
                      ),
                      const SizedBox(height: 8),
                      TextField(
                        controller: _phoneCtrl,
                        decoration:
                            const InputDecoration(labelText: 'Phone Number'),
                        keyboardType: TextInputType.phone,
                      ),
                      const SizedBox(height: 8),
                      TextField(
                        controller: _relCtrl,
                        decoration: const InputDecoration(
                            labelText: 'Relationship (optional)'),
                      ),
                      const SizedBox(height: 12),
                      FilledButton(
                        onPressed: circle.isLoading ? null : _add,
                        child: const Text('Add Trusted Contact'),
                      ),
                    ],
                  ),
                ),
                const Divider(),
                Expanded(
                  child: ListView.builder(
                    itemCount: circle.contacts.length,
                    itemBuilder: (context, index) {
                      final c = circle.contacts[index];
                      return ListTile(
                        leading: const Icon(Icons.person),
                        title: Text(c.name),
                        subtitle: Text('${c.phone} · ${c.relationship ?? ''}'),
                        trailing: IconButton(
                          icon: const Icon(Icons.delete_outline),
                          onPressed: () => circle.deleteContact(c.id),
                        ),
                      );
                    },
                  ),
                ),
              ],
            ),
    );
  }
}
