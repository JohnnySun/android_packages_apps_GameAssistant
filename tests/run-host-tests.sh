#!/bin/bash
set -euo pipefail

repo_dir=$(cd "$(dirname "$0")/.." && pwd)
homebrew_prefix=${HOMEBREW_PREFIX:-/opt/homebrew}
jdk_root=${JAVA_HOME:-}

if [[ -z "$jdk_root" && -x "$homebrew_prefix/bin/brew" ]]; then
  jdk_root="$($homebrew_prefix/bin/brew --prefix openjdk@17)/libexec/openjdk.jdk/Contents/Home"
fi

if [[ -n "$jdk_root" && -x "$jdk_root/bin/javac" && -x "$jdk_root/bin/java" ]]; then
  javac_cmd="$jdk_root/bin/javac"
  java_cmd="$jdk_root/bin/java"
elif command -v javac >/dev/null 2>&1 && command -v java >/dev/null 2>&1; then
  javac_cmd=$(command -v javac)
  java_cmd=$(command -v java)
else
  echo "A JDK is required (set JAVA_HOME or provide javac and java on PATH)." >&2
  exit 1
fi

test_dir=$(mktemp -d "${TMPDIR:-/tmp}/gameassistant-tests.XXXXXX")
classes_dir="$test_dir/classes"
mkdir -p "$classes_dir"
trap 'rm -rf "$test_dir"' EXIT

sources=(
  "$repo_dir/src/com/odin2/gameassistant/runtime/ReceiverLifecycle.java"
  "$repo_dir/src/com/odin2/gameassistant/profile/GameProfile.java"
  "$repo_dir/src/com/odin2/gameassistant/profile/InMemoryProfileStore.java"
  "$repo_dir/src/com/odin2/gameassistant/profile/ProfileStore.java"
  "$repo_dir/src/com/odin2/gameassistant/profile/PerGameProfileResolver.java"
  "$repo_dir/src/com/odin2/gameassistant/foreground/ForegroundGameCoordinator.java"
  "$repo_dir/src/com/odin2/gameassistant/overlay/ControllerKey.java"
  "$repo_dir/src/com/odin2/gameassistant/overlay/MenuOutcome.java"
  "$repo_dir/src/com/odin2/gameassistant/overlay/OverlayItem.java"
  "$repo_dir/src/com/odin2/gameassistant/overlay/OverlayMenuModel.java"
  "$repo_dir/src/com/odin2/gameassistant/overlay/PerformanceModes.java"
  "$repo_dir/src/com/odin2/gameassistant/touchmapping/ReconnectBackoff.java"
  "$repo_dir/src/com/odin2/gameassistant/touchmapping/TouchMappingConnectionController.java"
  "$repo_dir/tests/src/com/odin2/gameassistant/tests/HostTestMain.java"
)

"$javac_cmd" -Xlint:all -Werror -d "$classes_dir" "${sources[@]}"
"$java_cmd" -cp "$classes_dir" com.odin2.gameassistant.tests.HostTestMain
