import 'package:flutter/material.dart';
import 'package:provider/provider.dart';
import 'package:safora_mobile/routing/app_router.dart';
import 'package:safora_mobile/state/auth_provider.dart';

class ProfileScreen extends StatelessWidget {
  const ProfileScreen({super.key});

  @override
  Widget build(BuildContext context) {
    final auth = context.watch<AuthProvider>();
    final user = auth.user;

    return Scaffold(
      appBar: AppBar(title: const Text('Profile')),
      body: user == null
          ? Center(
              child: FilledButton(
                onPressed: () => Navigator.pushNamed(context, AppRoutes.login),
                child: const Text('Sign In'),
              ),
            )
          : ListView(
              padding: const EdgeInsets.all(20),
              children: [
                ListTile(
                  leading: const Icon(Icons.person),
                  title: Text(user.fullName),
                  subtitle: Text(user.email),
                ),
                ListTile(
                  leading: const Icon(Icons.location_city),
                  title: const Text('Preferred City'),
                  subtitle: Text(user.preferredCityCode.toUpperCase()),
                ),
                const SizedBox(height: 20),
                OutlinedButton(
                  onPressed: () async {
                    await auth.logout();
                    if (context.mounted) {
                      Navigator.pushNamedAndRemoveUntil(
                          context, AppRoutes.onboarding, (_) => false);
                    }
                  },
                  child: const Text('Log Out'),
                ),
              ],
            ),
    );
  }
}
