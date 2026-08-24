# android_packages_apps_GameAssistant

Android 16-native Stage 1 runtime skeleton for `packages/apps/GameAssistant`.
It is a clean implementation informed by observed component and behavior
contracts. Proprietary APK code and resources are not inputs to this tree.

## Stage 1 boundary

- Preserve package `com.odin2.gameassistant` and the proven SystemUI tile
  component `.service.FloatingWindowTileService`.
- Start the runtime only from an explicit user tile action. The app is neither
  a persistent process nor a boot receiver. It is platform-signed for the
  signature-level task API, but is not installed as a privileged app and does
  not request the stock shared UID.
- Observe task-stack changes without polling, resolve a lightweight per-game
  profile, and maintain only a raw Binder-health connection to the explicit
  `com.odin2.touchmapping/.service.ApiService` component.
- Register the internal refresh receiver as not exported and unregister it
  exactly once when the service stops.
- Back off boundedly after TouchMapping bind failure or Binder death. A healthy
  connection resets the delay, and stopping cancels every pending retry.

This module is **not product-wired** by default. The device makefile contains an
explicit `ODIN2_GAMEASSISTANT_NATIVE_STAGE1=true` development gate that removes
the private `GameAssistant` prebuilt before selecting `GameAssistantNative`.
That gate is build integration only; it does not authorize an image build or
device deployment.

The source module intentionally installs as `GameAssistantNative.apk`. Reusing
the stock APK stem makes the parsed vendor prebuilt and source module collide
before product package filtering. Android compatibility is carried by the
manifest package and component names, not by the APK filename.

## Compatibility evidence and unknowns

The package name and SystemUI tile component are the only external identities
currently proven by saved inventory. No external caller was found for the old
`AppConfigService`, `com.retrostation.action.FOREGROUND_PACKAGE_CHANGED`, or
`widget.provider.onclick.to.gameassistant` contracts. They are deliberately not
implemented until a caller is proven. The TouchMapping adapter binds the known
service component but does not duplicate or invoke its proprietary AIDL API.

The old shared UID, persistent application flag, special-game property writes,
recording, import, cloud/network, guides, gamepad test, performance/fan controls,
and full overlay UI are out of scope. Stage 2 owns the landscape/controller-first
quick overlay and configuration UI under the repository's handheld-first rules.

## Focused host proof

Run:

```bash
./tests/run-host-tests.sh
```

The tests cover receiver symmetry, foreground-package event deduplication,
profile fallback, bounded reconnect delay, single pending retry, Binder recovery,
and cancellation on stop.
