# Online library

Open **Hub → Online listening → Library → Import library**. Imports copy playlists
and track metadata, not protected audio. Choose a connected music source in the
source chips. Tap a track to search manually, or **Match next 25** to find exact
title and artist matches (duration is checked when available). **Play matched**
resolves up to the first 100 linked entries through the original playable
provider. Unmatched songs are never silently substituted.

The library is local in app-private, no-backup storage. Import previews require
confirmation, identical playlist snapshots do not duplicate, and removing an
imported playlist does not delete tracks or remote data. The saved matches store
source IDs and digests of track identifiers, never expiring or credential-bearing stream URLs.
Original Spotify and YouTube links remain available.

## Providers
- **Spotify:** from [Account Privacy](https://www.spotify.com/account/privacy/),
  request Account Data and choose Playlist*.json, YourLibrary.json or the ZIP.
  The optional **Connect Spotify** flow uses official OAuth Authorization Code
  + PKCE, read-only scopes and your registered Client ID; no client secret or
  password is requested. Register the exact redirect shown on screen
  (release: dev.noloquideus.nothingplayer.spotify://import;
  debug: dev.noloquideus.nothingplayer.debug.spotify://import).
  A current Spotify Personal tier limits authorized users; use your own app
  or a properly authorized client. This reads liked tracks and owned playlists,
  not followed third-party playlists. Access tokens are discarded after import.
- **Apple Music / iTunes:** choose File → Library → Export Library or Export
  Playlist (XML), or a CSV with song/artist columns. The Apple Music API requires
  a MusicKit developer token and user authorization; direct sign-in is not
  configured in this build.
- **YouTube Music:** choose [Google Takeout](https://takeout.google.com/) playlist
  CSV/ZIP. A video-ID-only export can be enriched with titles via an optional
  personal YouTube Data API key. With that key, a public or unlisted playlist URL
  can also be imported directly. Native private Google authorization is not
  configured in this build. The key is used only for the current import.
- **VK:** choose a metadata CSV or M3U export with track title and artist.
  No direct VK account login or unauthorized audio scraping is provided.

Metadata accounts do not create streaming entitlements. Playback uses Audius or
another connected supported source (OpenSubsonic, Jellyfin, Plex, Jamendo,
WebDAV, Internet Archive, SoundCloud). Availability varies per catalog.

## Automatic enrichment and offline audio

Enable automatic lookup in the import preview. The first 25 identifiable tracks
are checked immediately; **Find audio & metadata** checks the next 25. Each
completed group is saved, and cancellation retains completed results. The
selected source is preferred, followed by Audius and connected providers.
Local audio is checked by title, artist and duration; remote matching is
conservative. Playback and public-download matches are tracked separately.
Cover thumbnails and plain/LRC lyrics are stored locally per imported track
and displayed in the track-details dialog. Missing results are left blank.

**Save offline** is offered only for Audius and Jamendo items with explicit
public download permission. The worker checks permissions again at download
time, uses the official download endpoint (not the stream URL), validates
the media, preserves the actual audio format and imports via the existing
library pipeline with artwork and lyrics. No account password, DRM bypass,
signed content URL, or third-party module is stored in the playlist.
The original playlist can still be searched manually.

SoundCloud track links and official `on.soundcloud.com` share links can be
opened on SoundCloud's website from the link import flow. Use **Load track details**
to preview the public title, uploader and artwork (when supplied) through the
[official oEmbed endpoint](https://developers.soundcloud.com/docs/oembed). No
account credentials or audio requests are needed for this preview. If the creator offers
the official **Download file** action and SoundCloud permits the download, save
the file there and import it from local storage (or attach it as an additional
audio version to an existing track). The app does not download SoundCloud API
streams, scrape hidden links, use third-party download sites or bypass creator
and account restrictions.

## Import without developer credentials

On Android, open **Playlists → Import playlists**, or **Library → Imported
playlists** and choose Spotify, YouTube or Apple Music. On Windows, open
**Library → Playlists → Import playlists**, or **Online → Import playlists**.

For a public link, choose the service, paste its share URL and review the
metadata before saving. This is a best-effort public-page import: it makes one
anonymous HTTPS request to the known service's playlist page, reads only the
visible playlist metadata (title, artist, original track ID and duration when
available), and does not request hidden rows or continuations. A large playlist
may therefore be partial. Private, blocked, redirected or incompatible pages
require a personal export, pasted list or the official API. It never uses browser
cookies, authorization tokens, private endpoints, scripts, artwork or audio URLs.
Public-page imports do not automatically match or download audio. Enable matching
separately if needed.


For Spotify, request the personal account export or paste a playlist using
**Paste track list**. For Apple Music, export an XML/TXT playlist in Music or
iTunes, or request Apple Media Services information at https://privacy.apple.com/.
The parser accepts Apple Music Library Tracks JSON and supported nested ZIP
containers. When playlist records reference track identifiers in the same archive,
it restores playlist order and duplicate positions. Separate playlist JSON with
only IDs needs the tracks file bundled in the same archive. The parser ignores
listening history and unrelated data; archive formats can vary, and large
archives should be extracted to the specific library files first.

Paste a personal playlist as one Artist - Title per line, or a tab-separated
Title, Artist and optional Album, or headered CSV. Review the parsed tracks before
saving; optional automatic matching, artwork and lyrics are unchanged.
No browser session cookies, password interception or private API calls are used.

## VK, Yandex Music and SoundCloud transfers without API credentials

Choose the provider inside **Import library** and supply a personal metadata
export (JSON, CSV, TXT, M3U or supported ZIP). VK also accepts a locally saved
audio-list HTML document with recognizable title/artist markup. For all three
providers, **Paste track list** accepts user-supplied artist/title lists and CSV.
Structured JSON understands playlist containers, track wrappers, artists,
durations, albums and public track links; duplicate positions are retained.
Public original links are sanitized to approved track URL shapes, with query
parameters removed. Streaming URLs, secret share links, cookies and login data
are never imported. Unrelated archive files and listening-history files are ignored.

VK's data archive can be requested from https://vk.com/data_protection.
Yandex's data archive can be requested from https://id.yandex.ru/personal/data.
SoundCloud personal data requests: https://help.soundcloud.com/hc/en-us/articles/360004066174-General-Data-Protection-Regulation-GDPR.
These official exports can vary and may not include a complete list of songs.
Extract the specific music-list file from large or password-protected archives.
Public SoundCloud widgets can play shared content, but do not grant private
library access; SoundCloud custom streaming API still requires Artist Pro.
These importers transfer metadata only, not subscription audio.
