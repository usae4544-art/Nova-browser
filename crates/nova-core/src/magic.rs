#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum MediaKind {
    Video,
    Audio,
    Image,
    Pdf,
    Apk,
    Html,
    Text,
    Archive,
    Binary,
}

impl MediaKind {
    pub fn label(self) -> &'static str {
        match self {
            MediaKind::Video => "Video",
            MediaKind::Audio => "Audio",
            MediaKind::Image => "Image",
            MediaKind::Pdf => "PDF",
            MediaKind::Apk => "APK",
            MediaKind::Html => "HTML",
            MediaKind::Text => "Text",
            MediaKind::Archive => "Archive",
            MediaKind::Binary => "File",
        }
    }
}

/// Detects real file type from leading magic bytes first, falling back to extension.
/// Ensures extension-less reels/videos (e.g. SaveVid.Net_...) open in the right viewer.
pub fn detect_media_kind(header: &[u8], filename: &str) -> MediaKind {
    if header.len() >= 12 && &header[4..8] == b"ftyp" {
        return MediaKind::Video;
    }
    if header.len() >= 4 && header[..4] == [0x1A, 0x45, 0xDF, 0xA3] {
        return MediaKind::Video; // MKV / WebM EBML
    }
    if header.len() >= 5 && &header[..5] == b"%PDF-" {
        return MediaKind::Pdf;
    }
    if header.len() >= 3 && header[..3] == [0xFF, 0xD8, 0xFF] {
        return MediaKind::Image; // JPEG
    }
    if header.len() >= 8 && header[..8] == [0x89, b'P', b'N', b'G', 0x0D, 0x0A, 0x1A, 0x0A] {
        return MediaKind::Image; // PNG
    }
    if header.len() >= 6 && (&header[..6] == b"GIF87a" || &header[..6] == b"GIF89a") {
        return MediaKind::Image;
    }
    if header.len() >= 12 && &header[..4] == b"RIFF" && &header[8..12] == b"WEBP" {
        return MediaKind::Image;
    }
    if header.len() >= 12 && &header[..4] == b"RIFF" && &header[8..12] == b"WAVE" {
        return MediaKind::Audio;
    }
    if header.len() >= 3 && &header[..3] == b"ID3" {
        return MediaKind::Audio; // MP3
    }
    if header.len() >= 4 && &header[..4] == b"fLaC" {
        return MediaKind::Audio;
    }
    if header.len() >= 4 && &header[..4] == b"OggS" {
        return MediaKind::Audio;
    }

    let lower = filename.to_ascii_lowercase();
    if lower.ends_with(".apk") {
        MediaKind::Apk
    } else if [".mp4", ".m4v", ".webm", ".mkv", ".mov", ".3gp", ".avi", ".ts", ".m3u8"]
        .iter()
        .any(|e| lower.ends_with(e))
    {
        MediaKind::Video
    } else if [".mp3", ".m4a", ".wav", ".ogg", ".flac", ".aac", ".opus"]
        .iter()
        .any(|e| lower.ends_with(e))
    {
        MediaKind::Audio
    } else if [".jpg", ".jpeg", ".png", ".webp", ".gif", ".heic", ".avif", ".svg"]
        .iter()
        .any(|e| lower.ends_with(e))
    {
        MediaKind::Image
    } else if lower.ends_with(".pdf") {
        MediaKind::Pdf
    } else if lower.ends_with(".html") || lower.ends_with(".htm") {
        MediaKind::Html
    } else if [".txt", ".json", ".xml", ".md", ".log", ".csv", ".rs", ".kt", ".js", ".css"]
        .iter()
        .any(|e| lower.ends_with(e))
    {
        MediaKind::Text
    } else if [".zip", ".tar", ".gz", ".7z", ".rar"]
        .iter()
        .any(|e| lower.ends_with(e))
    {
        MediaKind::Archive
    } else {
        MediaKind::Binary
    }
}
