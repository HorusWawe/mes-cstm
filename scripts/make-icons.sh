#!/usr/bin/env bash
# Делает иконки всех плотностей из assets/icon.png
set -e
SRC=assets/icon.png; RES=app/src/main/res
[ -f "$SRC" ] || { echo "Нет $SRC"; exit 1; }
declare -A S=([mdpi]=48 [hdpi]=72 [xhdpi]=96 [xxhdpi]=144 [xxxhdpi]=192)
for d in "${!S[@]}"; do
  s=${S[$d]}; f=$((s*108/48)); i=$((f*66/108)); mkdir -p $RES/mipmap-$d
  convert "$SRC" -resize ${s}x${s} $RES/mipmap-$d/ic_launcher.png
  convert "$SRC" -resize ${i}x${i} -background none -gravity center -extent ${f}x${f} $RES/mipmap-$d/ic_launcher_foreground.png
done
