import json
import subprocess
import sys
import wave
from pathlib import Path
import numpy as np
from faster_whisper import WhisperModel

audio_path = Path("video_studio/public/media/narration_clean.m4a")
if not audio_path.exists():
    audio_path = Path("video_studio/input/REC_20261229_175709.aac")

wav16_path = Path("video_studio/public/media/narration_16k.wav")
subprocess.run(
    ["ffmpeg", "-y", "-i", str(audio_path), "-ar", "16000", "-ac", "1", "-c:a", "pcm_s16le", str(wav16_path)],
    check=True,
    stdout=subprocess.DEVNULL,
    stderr=subprocess.DEVNULL,
)

with wave.open(str(wav16_path), "rb") as wf:
    raw = wf.readframes(wf.getnframes())
    audio_np = np.frombuffer(raw, dtype=np.int16).astype(np.float32) / 32768.0

out_dir = Path("video_studio/transcript")
out_dir.mkdir(parents=True, exist_ok=True)

model_size = sys.argv[1] if len(sys.argv) > 1 else "small"
print(f"Loading faster-whisper model='{model_size}' (cpu, int8)...", flush=True)
model = WhisperModel(model_size, device="cpu", compute_type="int8")

print(f"Transcribing {wav16_path} ({len(audio_np)/16000:.2f}s)...", flush=True)
segments_iter, info = model.transcribe(
    audio_np,
    language="en",
    word_timestamps=True,
    vad_filter=True,
    vad_parameters=dict(min_silence_duration_ms=400),
    beam_size=5,
)

def fmt_srt(t: float) -> str:
    ms = int(round(t * 1000))
    h, ms = divmod(ms, 3600_000)
    m, ms = divmod(ms, 60_000)
    s, ms = divmod(ms, 1000)
    return f"{h:02d}:{m:02d}:{s:02d},{ms:03d}"

segments = []
srt_lines = []
txt_lines = []

for i, seg in enumerate(segments_iter, start=1):
    words = []
    if seg.words:
        for w in seg.words:
            words.append({
                "word": w.word,
                "start": round(w.start, 3),
                "end": round(w.end, 3),
                "probability": round(w.probability, 3),
            })
    text = seg.text.strip()
    segments.append({
        "id": i,
        "start": round(seg.start, 3),
        "end": round(seg.end, 3),
        "text": text,
        "words": words,
    })
    srt_lines.append(f"{i}\n{fmt_srt(seg.start)} --> {fmt_srt(seg.end)}\n{text}\n")
    txt_lines.append(f"[{seg.start:06.2f} -> {seg.end:06.2f}] {text}")
    if i % 10 == 0:
        print(f"  ... {i} segments ({seg.end:.1f}s / {info.duration:.1f}s)", flush=True)

data = {
    "language": info.language,
    "language_probability": round(info.language_probability, 3),
    "duration": round(info.duration, 3),
    "model": model_size,
    "segments": segments,
}

(out_dir / "transcript.json").write_text(json.dumps(data, indent=2), encoding="utf-8")
(out_dir / "transcript.srt").write_text("\n".join(srt_lines), encoding="utf-8")
(out_dir / "transcript.txt").write_text("\n".join(txt_lines), encoding="utf-8")
print(f"DONE: {len(segments)} segments, duration={info.duration:.2f}s", flush=True)
