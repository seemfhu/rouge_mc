#!/usr/bin/env bash
# Optional import step. Input is the art/ directory of the original design pack.
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
art="$here/resources/assets/embercrypt/textures/gui/lantern"
mkdir -p "$art"
export MAGICK_THREAD_LIMIT=1
for file in "$1"/*.jpg; do
  name=$(basename "$file" .jpg)
  case $name in
    eye|koi[123]|spellbook|spring|sticks|time|urn)
       magick "$file" -strip -colorspace sRGB -fuzz 9% -transparent black -dither Riemersma -colors 255 -define png:exclude-chunk=date,time "PNG8:$art/$name.png" ;;
    *) magick "$file" -strip -colorspace sRGB -dither Riemersma -colors 256 -define png:exclude-chunk=date,time "PNG8:$art/$name.png" ;;
  esac
done
