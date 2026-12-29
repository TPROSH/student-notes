#!/usr/bin/env python3
"""Local YouTube resumable uploader CLI with OAuth 2.0 + custom thumbnail support.

Usage:
  ./video_studio/.venv/bin/python video_studio/scripts/yt_upload.py \
    --video video_studio/out/student_notes_demo_youtube.mp4 \
    --thumbnail docs/screenshots/demo_thumbnail.png \
    --title "My Title" \
    --description-file path/to/desc.txt \
    --tags "tag1, tag2" \
    --category-id 28 \
    --privacy public
"""

import argparse
import os
import subprocess
import sys
import tempfile
from pathlib import Path
from typing import Tuple

from google.auth.transport.requests import Request
from google.oauth2.credentials import Credentials
from google_auth_oauthlib.flow import InstalledAppFlow
from googleapiclient.discovery import build
from googleapiclient.errors import HttpError
from googleapiclient.http import MediaFileUpload

SCOPES = [
    "https://www.googleapis.com/auth/youtube.upload",
    "https://www.googleapis.com/auth/youtube.readonly",
    "https://www.googleapis.com/auth/yt-analytics.readonly",
]

ROOT_DIR = Path(__file__).resolve().parent.parent
SECRETS_DIR = ROOT_DIR / ".secrets"
DEFAULT_CLIENT_SECRET = SECRETS_DIR / "youtube_client_secret.json"
DEFAULT_TOKEN = SECRETS_DIR / "youtube_token.json"

MAX_THUMBNAIL_BYTES = 2 * 1024 * 1024  # YouTube API 2 MB limit


def get_credentials(client_secret_path: Path, token_path: Path) -> Credentials:
    creds = None
    if token_path.exists():
        creds = Credentials.from_authorized_user_file(str(token_path), SCOPES)

    if not creds or not creds.valid:
        if creds and creds.expired and creds.refresh_token:
            creds.refresh(Request())
        else:
            if not client_secret_path.exists():
                raise FileNotFoundError(
                    f"Missing OAuth client secret: {client_secret_path}"
                )
            flow = InstalledAppFlow.from_client_secrets_file(
                str(client_secret_path), SCOPES
            )
            # Local loopback server; falls back gracefully if headless
            creds = flow.run_local_server(
                port=0,
                open_browser=False,
                prompt="consent",
                authorization_prompt_message=(
                    "\n=== AUTHORIZE YOUTUBE ACCESS ===\n"
                    "Open this URL in your browser and approve access:\n{url}\n"
                    "================================\n"
                ),
            )
        token_path.parent.mkdir(parents=True, exist_ok=True)
        token_path.write_text(creds.to_json(), encoding="utf-8")
        try:
            os.chmod(token_path, 0o600)
        except OSError:
            pass
    return creds


def prepare_thumbnail(thumbnail_path: Path) -> Tuple[Path, bool]:
    """Ensure thumbnail fits YouTube's 2 MB limit. Returns (path, is_temp)."""
    if thumbnail_path.stat().st_size <= MAX_THUMBNAIL_BYTES:
        return thumbnail_path, False

    tmp_fd, tmp_name = tempfile.mkstemp(suffix=".jpg", prefix="yt_thumb_")
    os.close(tmp_fd)
    tmp_path = Path(tmp_name)

    cmd = [
        "ffmpeg",
        "-y",
        "-i",
        str(thumbnail_path),
        "-vf",
        "scale=1280:720:flags=lanczos",
        "-q:v",
        "3",
        str(tmp_path),
    ]
    subprocess.run(cmd, check=True, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    if tmp_path.stat().st_size > MAX_THUMBNAIL_BYTES:
        cmd[-2] = "6"
        subprocess.run(cmd, check=True, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    print(
        f"Compressed thumbnail {thumbnail_path.name} "
        f"({thumbnail_path.stat().st_size // 1024} KB -> {tmp_path.stat().st_size // 1024} KB)"
    )
    return tmp_path, True


def upload_video(args: argparse.Namespace) -> str:
    video_path = Path(args.video).resolve()
    if not video_path.exists():
        raise FileNotFoundError(f"Video file not found: {video_path}")

    description = args.description or ""
    if args.description_file:
        description = Path(args.description_file).read_text(encoding="utf-8")

    tags = [t.strip() for t in (args.tags or "").split(",") if t.strip()]

    creds = get_credentials(Path(args.client_secret), Path(args.token))
    youtube = build("youtube", "v3", credentials=creds)

    body = {
        "snippet": {
            "title": args.title,
            "description": description,
            "tags": tags,
            "categoryId": str(args.category_id),
        },
        "status": {
            "privacyStatus": args.privacy,
            "selfDeclaredMadeForKids": bool(args.made_for_kids),
        },
    }

    media = MediaFileUpload(
        str(video_path),
        mimetype="video/mp4",
        chunksize=8 * 1024 * 1024,
        resumable=True,
    )

    print(f"Uploading {video_path.name} ({video_path.stat().st_size / (1024 * 1024):.1f} MB)...")
    request = youtube.videos().insert(
        part="snippet,status",
        body=body,
        media_body=media,
    )

    response = None
    while response is None:
        status, response = request.next_chunk()
        if status:
            print(f"  Upload progress: {int(status.progress() * 100)}%", flush=True)

    video_id = response["id"]
    url = f"https://www.youtube.com/watch?v={video_id}"
    print(f"Uploaded video ID: {video_id}")

    if args.thumbnail:
        thumb_path = Path(args.thumbnail).resolve()
        if not thumb_path.exists():
            print(f"WARNING: Thumbnail not found: {thumb_path}", file=sys.stderr)
        else:
            upload_path, is_temp = prepare_thumbnail(thumb_path)
            mime = "image/jpeg" if upload_path.suffix.lower() in (".jpg", ".jpeg") else "image/png"
            try:
                youtube.thumbnails().set(
                    videoId=video_id,
                    media_body=MediaFileUpload(str(upload_path), mimetype=mime),
                ).execute()
                print(f"Custom thumbnail attached: {thumb_path.name}")
            except HttpError as err:
                print(f"WARNING: Failed to set custom thumbnail: {err}", file=sys.stderr)
            finally:
                if is_temp and upload_path.exists():
                    upload_path.unlink()

    print(f"\nLIVE_URL={url}")
    return url


def main() -> None:
    parser = argparse.ArgumentParser(description="Upload a video + thumbnail to YouTube.")
    parser.add_argument("--video", required=True, help="Path to MP4 video file")
    parser.add_argument("--thumbnail", help="Path to custom thumbnail PNG/JPG")
    parser.add_argument("--title", required=True, help="Video title (<= 100 chars)")
    parser.add_argument("--description", help="Inline video description")
    parser.add_argument("--description-file", help="Path to UTF-8 text file with description")
    parser.add_argument("--tags", default="", help="Comma-separated tags")
    parser.add_argument("--category-id", default="28", help="YouTube categoryId (default: 28)")
    parser.add_argument(
        "--privacy",
        default="public",
        choices=["public", "unlisted", "private"],
        help="Visibility status",
    )
    parser.add_argument("--made-for-kids", action="store_true", help="Mark as made for kids")
    parser.add_argument("--client-secret", default=str(DEFAULT_CLIENT_SECRET))
    parser.add_argument("--token", default=str(DEFAULT_TOKEN))
    args = parser.parse_args()
    upload_video(args)


if __name__ == "__main__":
    main()
