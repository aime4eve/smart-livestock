import 'package:flutter_test/flutter_test.dart';

import 'package:hkt_livestock_agentic/app/resource_detail_route.dart';

/// GitLab #60 companion: the back end will 404 resource ids that do not
/// belong to the active farm, so the front end must leave resource-detail
/// pages behind on a farm switch. This pins the route classifier.
void main() {
  group('isResourceDetailRoute — resource pages hit', () {
    test('livestock detail', () {
      expect(isResourceDetailRoute('/livestock/42'), isTrue);
    });

    test('device detail', () {
      expect(isResourceDetailRoute('/devices/dev-9'), isTrue);
    });

    test('twin fever detail', () {
      expect(isResourceDetailRoute('/twin/fever/7'), isTrue);
    });

    test('twin digestive detail', () {
      expect(isResourceDetailRoute('/twin/digestive/7'), isTrue);
    });

    test('twin estrus detail', () {
      expect(isResourceDetailRoute('/twin/estrus/7'), isTrue);
    });

    test('epidemic contacts trace', () {
      expect(isResourceDetailRoute('/twin/epidemic/contacts/7'), isTrue);
    });

    test('epidemic workbench drilled into one livestock (query id)', () {
      expect(
        isResourceDetailRoute(
          '/twin/epidemic?view=network&sourceLivestockId=7',
        ),
        isTrue,
      );
    });

    test('fence site detail', () {
      expect(isResourceDetailRoute('/fence/sites/42'), isTrue);
    });

    test('removed fence form routes are not detail routes', () {
      expect(isResourceDetailRoute('/fence/form'), isFalse);
      expect(isResourceDetailRoute('/fence/form?fenceId=42'), isFalse);
    });

    test('fence validation new', () {
      expect(isResourceDetailRoute('/fence-validation/new'), isTrue);
    });

    test('fence validation compare', () {
      expect(isResourceDetailRoute('/fence-validation/compare'), isTrue);
    });

    test('fence validation session detail', () {
      expect(isResourceDetailRoute('/fence-validation/123'), isTrue);
    });

    test('gateway mark', () {
      expect(isResourceDetailRoute('/mine/gateways/gw-3'), isTrue);
    });

    test('trailing slash is normalized away', () {
      expect(isResourceDetailRoute('/livestock/42/'), isTrue);
    });
  });

  group('isResourceDetailRoute — list and unrelated pages miss', () {
    test('livestock list', () {
      expect(isResourceDetailRoute('/livestock'), isFalse);
    });

    test('device list', () {
      expect(isResourceDetailRoute('/devices'), isFalse);
    });

    test('alerts list', () {
      expect(isResourceDetailRoute('/alerts'), isFalse);
    });

    test('epidemic list without a drilled-in livestock stays a list', () {
      expect(isResourceDetailRoute('/twin/epidemic'), isFalse);
      expect(isResourceDetailRoute('/twin/epidemic?view=network'), isFalse);
    });

    test('epidemic list with an empty sourceLivestockId stays a list', () {
      expect(
        isResourceDetailRoute('/twin/epidemic?sourceLivestockId='),
        isFalse,
      );
    });

    test('twin fever list', () {
      expect(isResourceDetailRoute('/twin/fever'), isFalse);
    });

    test('fence list and conflict list', () {
      expect(isResourceDetailRoute('/fence'), isFalse);
      expect(isResourceDetailRoute('/fence/conflict'), isFalse);
    });

    test('fence validation list root and static guide', () {
      expect(isResourceDetailRoute('/fence-validation'), isFalse);
      expect(isResourceDetailRoute('/fence-validation/guide'), isFalse);
    });

    test('gateway positions list', () {
      expect(isResourceDetailRoute('/mine/gateways'), isFalse);
    });

    test('ranch home and bare location', () {
      expect(isResourceDetailRoute('/ranch'), isFalse);
      expect(isResourceDetailRoute('/'), isFalse);
      expect(isResourceDetailRoute(''), isFalse);
    });
  });
}
