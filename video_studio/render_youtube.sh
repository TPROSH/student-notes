#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"

echo "=== 1. Rendering 1920x1080 H.264 video via Remotion ==="
npx remotion render src/index.ts StudentNotesDemo out/student_notes_demo_raw.mp4 \
  --codec=h264 \
  --pixel-format=yuv420p \
  --audio-bitrate=192k \
  --crf=18 \
  --concurrency=4

echo "=== 2. Applying YouTube +faststart optimization ==="
ffmpeg -y -i out/student_notes_demo_raw.mp4 \
  -c copy -movflags +faststart \
  out/student_notes_demo_youtube.mp4

rm -f out/student_notes_demo_raw.mp4
echo "=== DONE: video_studio/out/student_notes_demo_youtube.mp4 ==="
ls -lh out/student_notes_demo_youtube.mp4
