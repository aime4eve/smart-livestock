import 'package:flutter/material.dart';
import 'package:hkt_livestock_agentic/core/theme/app_radius.dart';

/// O8 toast: bottom, dark, one at a time, 2.2s.
class SiteToast {
  const SiteToast._();

  static void show(BuildContext context, String message) {
    final messenger = ScaffoldMessenger.maybeOf(context);
    if (messenger == null) return;
    messenger
      ..clearSnackBars()
      ..showSnackBar(
        SnackBar(
          key: const ValueKey('site-toast'),
          content: Text(
            message,
            style: const TextStyle(color: Colors.white, fontSize: 11),
          ),
          backgroundColor: const Color(0xEB1E281E),
          behavior: SnackBarBehavior.floating,
          margin: const EdgeInsets.fromLTRB(16, 0, 16, 18),
          shape: RoundedRectangleBorder(borderRadius: AppRadius.smAll),
          duration: const Duration(milliseconds: 2200),
        ),
      );
  }
}
