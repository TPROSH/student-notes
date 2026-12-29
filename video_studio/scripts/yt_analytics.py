#!/usr/bin/env python3
"""Fetch recent videos and channel analytics for @roshf_tech via YouTube Data + Analytics APIs.

Usage:
  ./video_studio/.venv/bin/python video_studio/scripts/yt_analytics.py [--days 28] [--max 10]
"""

import argparse
from datetime import date, timedelta
from pathlib import Path

from google.auth.transport.requests import Request
from google.oauth2.credentials import Credentials
from google_auth_oauthlib.flow import InstalledAppFlow
from googleapiclient.discovery import build

SCOPES = [
    "https://www.googleapis.com/auth/youtube.upload",
    "https://www.googleapis.com/auth/youtube.readonly",
    "https://www.googleapis.com/auth/yt-analytics.readonly",
]

ROOT_DIR = Path(__file__).resolve().parent.parent
SECRETS_DIR = ROOT_DIR / ".secrets"
DEFAULT_CLIENT_SECRET = SECRETS_DIR / "youtube_client_secret.json"
DEFAULT_TOKEN = SECRETS_DIR / "youtube_token.json"


def get_credentials(client_secret_path: Path, token_path: Path) -> Credentials:
    creds = None
    if token_path.exists():
        creds = Credentials.from_authorized_user_file(str(token_path), SCOPES)
    if not creds or not creds.valid:
        if creds and creds.expired and creds.refresh_token:
            creds.refresh(Request())
        else:
            flow = InstalledAppFlow.from_client_secrets_file(
                str(client_secret_path), SCOPES
            )
            creds = flow.run_local_server(port=0, open_browser=False)
        token_path.parent.mkdir(parents=True, exist_ok=True)
        token_path.write_text(creds.to_json(), encoding="utf-8")
    return creds


def fetch_analytics(days: int, max_videos: int, client_secret: Path, token: Path) -> None:
    creds = get_credentials(client_secret, token)
    youtube = build("youtube", "v3", credentials=creds)
    yt_analytics = build("youtubeAnalytics", "v2", credentials=creds)

    ch_resp = youtube.channels().list(
        part="snippet,statistics,contentDetails",
        mine=True,
    ).execute()
    items = ch_resp.get("items", [])
    if not items:
        print("No authenticated YouTube channel found.")
        return

    channel = items[0]
    title = channel["snippet"]["title"]
    custom_url = channel["snippet"].get("customUrl", "")
    stats = channel.get("statistics", {})
    uploads_playlist = channel["contentDetails"]["relatedPlaylists"]["uploads"]

    print(f"=== Channel: {title} ({custom_url}) ===")
    print(
        f"Subscribers: {stats.get('subscriberCount', 'hidden')} | "
        f"Total Views: {stats.get('viewCount', '0')} | "
        f"Videos: {stats.get('videoCount', '0')}\n"
    )

    end_date = date.today().isoformat()
    start_date = (date.today() - timedelta(days=days)).isoformat()

    try:
        report = yt_analytics.reports().query(
            ids="channel==MINE",
            startDate=start_date,
            endDate=end_date,
            metrics="views,estimatedMinutesWatched,averageViewDuration,likes,subscribersGained,subscribersLost",
        ).execute()
        rows = report.get("rows", [])
        if rows:
            views, mins, avg_dur, likes, sub_g, sub_l = rows[0]
            delta = int(sub_g) - int(sub_l)
            print(f"Last {days} days ({start_date} -> {end_date}):")
            print(
                f"  Views: {views} | Watch Time: {mins:.1f} min | "
                f"Avg View Duration: {avg_dur:.0f}s | Likes: {likes} | "
                f"Sub Delta: {delta:+d} (+{sub_g} / -{sub_l})\n"
            )
    except Exception as err:
        print(f"(Channel analytics unavailable: {err})\n")

    pl_resp = youtube.playlistItems().list(
        part="contentDetails",
        playlistId=uploads_playlist,
        maxResults=max_videos,
    ).execute()
    video_ids = [i["contentDetails"]["videoId"] for i in pl_resp.get("items", [])]
    if not video_ids:
        print("No uploaded videos found.")
        return

    v_resp = youtube.videos().list(
        part="snippet,statistics",
        id=",".join(video_ids),
    ).execute()

    print(f"Recent Videos (latest {len(v_resp.get('items', []))}):")
    for v in v_resp.get("items", []):
        vid = v["id"]
        v_title = v["snippet"]["title"]
        pub = v["snippet"]["publishedAt"][:10]
        vs = v.get("statistics", {})
        print(
            f"- [{pub}] {v_title}\n"
            f"  https://www.youtube.com/watch?v={vid}\n"
            f"  Views: {vs.get('viewCount', '0')} | Likes: {vs.get('likeCount', '0')} | "
            f"Comments: {vs.get('commentCount', '0')}"
        )


def main() -> None:
    parser = argparse.ArgumentParser(description="YouTube Data + Analytics CLI for @roshf_tech")
    parser.add_argument("--days", type=int, default=28, help="Lookback window in days")
    parser.add_argument("--max", type=int, default=10, help="Max recent videos to display")
    parser.add_argument("--client-secret", default=str(DEFAULT_CLIENT_SECRET))
    parser.add_argument("--token", default=str(DEFAULT_TOKEN))
    args = parser.parse_args()
    fetch_analytics(args.days, args.max, Path(args.client_secret), Path(args.token))


if __name__ == "__main__":
    main()
