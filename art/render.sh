#!/bin/bash
set -eu
cd "$(dirname "$0")"
temp=$(mktemp -d)
trap 'rm -rf "$temp"' EXIT
c++ terrain.cpp -std=c++17 -O3 -o "$temp/shade"
for spec in "wide 2400 1500" "tall 1440 2560" "square 1900 1900"; do
  set -- $spec
  "$temp/shade" "$2" "$3" | convert ppm:- -quality 90 "../web/$1.webp"
done

c++ eclipse.cpp -std=c++17 -O3 -o "$temp/eclipse"
"$temp/eclipse" | convert ppm:- -quality 95 "../native/assets/eclipse.webp"
