#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../.."
temp=$(mktemp -d)
trap 'rm -rf "$temp"' EXIT
src=native/src/jp/haruomi/space
javac --release 8 -encoding UTF-8 -d "$temp" "$src/BarPlacement.java" "$src/HomeSlots.java" "$src/HomeGrid.java" "$src/HomePaging.java" "$src/LockDesign.java" "$src/BrowserAddress.java" "$src/Forecast.java" "$src/NoticeCounts.java" "$src/SettingsIndex.java" "$src/UnlockMotion.java" "$src/GlassMotion.java" "$src/ControlGeometry.java" "$src/WakeCycle.java" "$src/HomeGeometry.java" "$src/WidgetStack.java" "$src/IslandPlacement.java" tests/model/*.java
java -cp "$temp" jp.haruomi.space.HomeModelCheck
java -cp "$temp" jp.haruomi.space.WidgetCheck
java -cp "$temp" jp.haruomi.space.BrowserCheck
java -cp "$temp" jp.haruomi.space.BarPlacementCheck
java -cp "$temp" jp.haruomi.space.HomePagingCheck
java -cp "$temp" jp.haruomi.space.LockDesignCheck
java -cp "$temp" jp.haruomi.space.SettingsCheck
java -cp "$temp" jp.haruomi.space.UnlockMotionCheck
java -cp "$temp" jp.haruomi.space.SurfaceCheck
java -cp "$temp" jp.haruomi.space.ControlCheck
java -cp "$temp" jp.haruomi.space.WakeCycleCheck
