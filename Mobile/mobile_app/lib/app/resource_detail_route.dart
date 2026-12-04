import 'package:hkt_livestock_agentic/app/app_route.dart';

/// Whether the router [location] is a farm-scoped resource page that must
/// be left behind when the active farm switches (GitLab #60 companion:
/// the back end starts 404ing resource ids that do not belong to the
/// active farm, so a stale id on screen becomes an error).
///
/// Two classes of pages qualify:
///  * resource-detail pages opened with an id in the path
///    (`/livestock/:id`, `/devices/:deviceId`, the twin detail pages,
///    `/twin/epidemic/contacts/:livestockId`, `/mine/gateways/:gatewayId`);
///  * pages whose draft/state belongs to the old farm even without an id
///    (`/fence/form` — create AND edit, the draft was drawn against the
///    old farm; `/fence-validation/new|compare|:sessionId`).
///
/// List-style pages (`/livestock`, `/devices`, `/fence`, ...) are
/// deliberately NOT matched — they refetch with the new activeFarmId.
/// One exception (ruling on the Task A review): the epidemic workbench
/// drilled into a traced animal (`/twin/epidemic?sourceLivestockId=...`,
/// where the contacts route redirects) IS matched, because that id rides
/// the query of the list path. The validation guide page is static help
/// content and stays as well.
bool isResourceDetailRoute(String location) {
  final uri = Uri.parse(location);
  final path = _normalizePath(uri.path);
  if (path.isEmpty) return false;

  // Whole-path literals.
  if (path == AppRoute.fenceForm.path ||
      path == AppRoute.fenceValidationNew.path ||
      path == AppRoute.fenceValidationCompare.path) {
    return true;
  }

  // Single-id detail routes.
  final singleIdRoutes = <String>[
    AppRoute.livestockDetail.path,
    AppRoute.deviceDetail.path,
    AppRoute.twinFeverDetail.path,
    AppRoute.twinDigestiveDetail.path,
    AppRoute.twinEstrusDetail.path,
    AppRoute.gatewayMark.path,
  ];
  for (final route in singleIdRoutes) {
    if (_isIdDetailUnder(path, route)) return true;
  }

  // Contacts trace. Note: the registered route redirects to
  // /twin/epidemic?... immediately, so this only guards deep links.
  if (_isIdDetailUnder(
    path,
    '${AppRoute.twinEpidemicContact.path}/:livestockId',
  )) {
    return true;
  }

  // Epidemic workbench drilled into one livestock: the contacts route
  // lands here, with the traced animal id riding the query of the list
  // path — that id will 404 on the new farm, so the workbench must be
  // left behind too.
  if (path == AppRoute.twinEpidemic.path &&
      (uri.queryParameters['sourceLivestockId'] ?? '').isNotEmpty) {
    return true;
  }

  // Validation session detail: any single segment under /fence-validation
  // that is not the list root or one of the static pages handled above.
  final validationPrefix = '${AppRoute.fenceValidation.path}/';
  if (path.startsWith(validationPrefix)) {
    final rest = path.substring(validationPrefix.length);
    return rest.isNotEmpty && !rest.contains('/') && rest != 'guide';
  }
  return false;
}

/// Strips query/fragment and trailing slashes, leaving the bare path.
String _normalizePath(String location) {
  var path = Uri.parse(location).path;
  while (path.length > 1 && path.endsWith('/')) {
    path = path.substring(0, path.length - 1);
  }
  return path;
}

/// True when [path] is exactly [routePathWithParam] with its trailing
/// `:param` segment replaced by one non-empty segment.
bool _isIdDetailUnder(String path, String routePathWithParam) {
  final slash = routePathWithParam.lastIndexOf('/');
  final prefix = routePathWithParam.substring(0, slash);
  if (!path.startsWith('$prefix/')) return false;
  final rest = path.substring(prefix.length + 1);
  return rest.isNotEmpty && !rest.contains('/');
}
