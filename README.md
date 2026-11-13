# AKR Gallery

Native Android gallery app (Kotlin + Jetpack Compose), same lavender look as AKR Studio.

- Photos tab: all photos and videos, newest first, grouped by day
- Albums tab: device folders, Camera first
- Full-screen viewer: swipe between items, pinch / double-tap zoom, share, delete, details
- Long-press to multi-select, then share or delete
- Light and dark theme follow the system

Build: GitHub Actions ("Claude check") builds a signed release APK on every `claude/**` push
and uploads it as the `akr-gallery-apk` artifact.
