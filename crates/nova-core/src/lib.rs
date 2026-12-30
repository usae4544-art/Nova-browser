pub mod adblock;
pub mod dns;
pub mod magic;
pub mod models;
pub mod qr;
pub mod security;
pub mod store;
pub mod url_resolver;

pub use adblock::AdBlockEngine;
pub use models::*;
pub use store::NovaSnapshot;

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn resolves_urls_and_searches() {
        assert_eq!(
            url_resolver::resolve_input("github.com", SearchEngine::Google, false),
            "https://github.com"
        );
        assert_eq!(
            url_resolver::resolve_input("http://example.com", SearchEngine::Google, true),
            "https://example.com"
        );
        assert_eq!(
            url_resolver::resolve_input("rust android slint", SearchEngine::DuckDuckGo, false),
            "https://duckduckgo.com/?q=rust+android+slint"
        );
        assert_eq!(
            url_resolver::resolve_input("", SearchEngine::Google, false),
            NOVA_HOME_URL
        );
    }

    #[test]
    fn strips_tracking_query_params() {
        let cleaned = url_resolver::strip_tracking_params(
            "https://example.com/article?id=42&utm_source=x&fbclid=abc&page=2#top",
        );
        assert_eq!(cleaned, "https://example.com/article?id=42&page=2#top");
    }

    #[test]
    fn adblock_blocks_ads_but_protects_video() {
        let engine = AdBlockEngine::new();
        assert!(engine
            .check_should_block("https://pagead2.googlesyndication.com/pagead/js/adsbygoogle.js", "https://news.example")
            .is_some());
        assert!(engine
            .check_should_block("https://rr1---sn.googlevideo.com/videoplayback?id=1", "https://m.youtube.com")
            .is_none());
        assert!(engine
            .check_should_block("https://www.google-analytics.com/analytics.js", "https://news.example")
            .is_some());
        let stats = engine.stats_snapshot();
        assert_eq!(stats.total_blocked, 2);
        assert_eq!(stats.ads_blocked, 1);
        assert_eq!(stats.trackers_blocked, 1);
    }

    #[test]
    fn adblock_respects_allowlist_and_custom_rules() {
        let engine = AdBlockEngine::new();
        engine.update_custom_rules(&[
            AdBlockRule {
                id: 1,
                pattern: "trusted.example".into(),
                is_allowlist: true,
                enabled: true,
            },
            AdBlockRule {
                id: 2,
                pattern: "annoying.site".into(),
                is_allowlist: false,
                enabled: true,
            },
        ]);
        assert!(engine
            .check_should_block("https://doubleclick.net/ad", "https://trusted.example/page")
            .is_none());
        assert!(engine
            .check_should_block("https://sub.annoying.site/banner.js", "https://other.example")
            .is_some());
    }

    #[test]
    fn adblock_loads_real_bundled_gz_assets() {
        let engine = AdBlockEngine::new();
        let dir = std::path::Path::new(env!("CARGO_MANIFEST_DIR"))
            .join("../../app/src/main/assets/adblock");
        let count = engine.load_bundled_from_dir(&dir);
        assert!(count > 200_000, "expected >200K rules, got {count}");
    }

    #[test]
    fn dns_parser_and_nxdomain() {
        // Minimal DNS query for "ads.example.com"
        let mut q = vec![
            0xAB, 0xCD, // ID
            0x01, 0x00, // Flags
            0x00, 0x01, // QDCOUNT=1
            0x00, 0x00, 0x00, 0x00, 0x00, 0x00,
        ];
        q.extend_from_slice(b"\x03ads\x07example\x03com\x00");
        q.extend_from_slice(&[0x00, 0x01, 0x00, 0x01]); // QTYPE=A, QCLASS=IN
        assert_eq!(
            dns::parse_dns_query_domain(&q).as_deref(),
            Some("ads.example.com")
        );
        let resp = dns::build_nxdomain_response(&q).unwrap();
        assert_eq!(&resp[0..2], &[0xAB, 0xCD]);
        assert_eq!(resp[3] & 0x0F, 3); // NXDOMAIN

        // Wrap inside raw IPv4+UDP packet targeting port 53
        let total = 20 + 8 + q.len();
        let mut ip_pkt = vec![0u8; total];
        ip_pkt[0] = 0x45;
        ip_pkt[2..4].copy_from_slice(&(total as u16).to_be_bytes());
        ip_pkt[9] = 17;
        ip_pkt[12..16].copy_from_slice(&[10, 0, 0, 2]);
        ip_pkt[16..20].copy_from_slice(&[1, 1, 1, 1]);
        ip_pkt[20..22].copy_from_slice(&54321u16.to_be_bytes());
        ip_pkt[22..24].copy_from_slice(&53u16.to_be_bytes());
        ip_pkt[24..26].copy_from_slice(&((8 + q.len()) as u16).to_be_bytes());
        ip_pkt[28..].copy_from_slice(&q);

        let parsed = dns::parse_ipv4_udp_dns(&ip_pkt).unwrap();
        assert_eq!(parsed.dst_port, 53);
        let reply = dns::build_ipv4_udp_reply(&parsed, &resp);
        assert_eq!(&reply[12..16], &[1, 1, 1, 1]);
        assert_eq!(&reply[16..20], &[10, 0, 0, 2]);
        assert_eq!(reply[28..30], [0xAB, 0xCD]);
    }

    #[test]
    fn security_pin_hash_and_phishing_check() {
        let salt = security::generate_salt();
        let hash = security::hash_pin("2580", &salt);
        assert!(security::verify_pin("2580", &hash, &salt));
        assert!(!security::verify_pin("9999", &hash, &salt));
        assert!(security::detect_suspicious_url_warning("https://bank.com@evil.site").is_some());
        assert!(security::detect_suspicious_url_warning("https://github.com").is_none());
    }

    #[test]
    fn magic_byte_detection() {
        assert_eq!(
            magic::detect_media_kind(&[0, 0, 0, 0x20, b'f', b't', b'y', b'p', b'i', b's', b'o', b'm'], "SaveVid_123"),
            magic::MediaKind::Video
        );
        assert_eq!(
            magic::detect_media_kind(b"%PDF-1.7", "doc"),
            magic::MediaKind::Pdf
        );
        assert_eq!(
            magic::detect_media_kind(b"hello", "notes.txt"),
            magic::MediaKind::Text
        );
    }

    #[test]
    fn snapshot_dedups_history_and_excludes_private_tabs() {
        let mut snap = NovaSnapshot::with_defaults();
        snap.record_history("https://rust-lang.org", "Rust", "rust-lang.org");
        snap.record_history("https://github.com", "GitHub", "github.com");
        snap.record_history("https://rust-lang.org", "Rust Lang", "rust-lang.org");
        assert_eq!(snap.history.len(), 2);
        assert_eq!(snap.history[0].url, "https://rust-lang.org");
        assert_eq!(snap.history[0].visit_count, 2);

        let priv_tab = BrowserTab::new_home(snap.alloc_id(), true, 999);
        snap.tabs.push(priv_tab);
        let tmp = std::env::temp_dir().join("nova_core_test_snap.json");
        snap.save_to_file(&tmp).unwrap();
        let loaded = NovaSnapshot::load_from_file(&tmp);
        let _ = std::fs::remove_file(&tmp);
        assert!(loaded.tabs.iter().all(|t| !t.is_private));
    }
}
