use crate::models::{SearchEngine, NOVA_HOME_URL};

const TRACKING_QUERY_PARAMS: &[&str] = &[
    "utm_source",
    "utm_medium",
    "utm_campaign",
    "utm_term",
    "utm_content",
    "utm_id",
    "fbclid",
    "gclid",
    "dclid",
    "gbraid",
    "wbraid",
    "msclkid",
    "mc_cid",
    "mc_eid",
    "igshid",
    "si",
    "spm",
];

pub fn resolve_input(
    raw_input: &str,
    search_engine: SearchEngine,
    https_only: bool,
) -> String {
    let trimmed = raw_input.trim();
    if trimmed.is_empty()
        || trimmed.eq_ignore_ascii_case(NOVA_HOME_URL)
        || trimmed.eq_ignore_ascii_case("about:blank")
    {
        return NOVA_HOME_URL.to_string();
    }

    if starts_with_ignore_case(trimmed, "https://") {
        return trimmed.to_string();
    }
    if starts_with_ignore_case(trimmed, "http://") {
        return if https_only {
            format!("https://{}", &trimmed[7..])
        } else {
            trimmed.to_string()
        };
    }
    if starts_with_ignore_case(trimmed, "about:") {
        return trimmed.to_string();
    }

    if !trimmed.contains(' ') && looks_like_host_or_url(trimmed) {
        let lower = trimmed.to_ascii_lowercase();
        let is_local = lower.starts_with("localhost")
            || lower.starts_with("127.")
            || lower.starts_with("192.168.")
            || lower.starts_with("10.");
        let scheme = if is_local && !https_only {
            "http://"
        } else {
            "https://"
        };
        return format!("{scheme}{trimmed}");
    }

    let encoded = percent_encode_query(trimmed);
    search_engine.search_url_template().replace("%s", &encoded)
}

pub fn extract_host(url: &str) -> String {
    let trimmed = url.trim();
    if trimmed.is_empty() || trimmed.eq_ignore_ascii_case(NOVA_HOME_URL) {
        return String::new();
    }
    let after_scheme = match trimmed.find("://") {
        Some(idx) => &trimmed[idx + 3..],
        None => trimmed,
    };
    let authority = after_scheme
        .split(&['/', '?', '#'][..])
        .next()
        .unwrap_or("");
    let host_port = authority.rsplit('@').next().unwrap_or(authority);
    let host = if host_port.starts_with('[') {
        host_port
            .split(']')
            .next()
            .unwrap_or(host_port)
            .trim_start_matches('[')
    } else {
        host_port.split(':').next().unwrap_or(host_port)
    };
    host.to_ascii_lowercase()
}

pub fn display_host_or_title(url: &str, title: &str) -> String {
    if url.is_empty() || url.eq_ignore_ascii_case(NOVA_HOME_URL) {
        return "Nova Home".to_string();
    }
    let host = extract_host(url);
    let clean_host = host.strip_prefix("www.").unwrap_or(&host);
    if !clean_host.is_empty() {
        clean_host.to_string()
    } else if !title.trim().is_empty() {
        title.trim().to_string()
    } else {
        url.to_string()
    }
}

pub fn strip_tracking_params(url: &str) -> String {
    let Some(q_idx) = url.find('?') else {
        return url.to_string();
    };
    let base = &url[..q_idx];
    let rest = &url[q_idx + 1..];
    let (query, fragment) = match rest.find('#') {
        Some(f_idx) => (&rest[..f_idx], Some(&rest[f_idx..])),
        None => (rest, None),
    };

    let kept: Vec<&str> = query
        .split('&')
        .filter(|pair| {
            if pair.is_empty() {
                return false;
            }
            let key = pair.split('=').next().unwrap_or("").to_ascii_lowercase();
            !TRACKING_QUERY_PARAMS.iter().any(|p| *p == key)
        })
        .collect();

    let mut out = if kept.is_empty() {
        base.to_string()
    } else {
        format!("{base}?{}", kept.join("&"))
    };
    if let Some(frag) = fragment {
        out.push_str(frag);
    }
    out
}

pub fn build_translate_url(source_url: &str, target_lang: &str) -> String {
    let encoded = percent_encode_query(source_url);
    format!("https://translate.google.com/translate?sl=auto&tl={target_lang}&u={encoded}")
}

pub fn percent_encode_query(input: &str) -> String {
    let mut out = String::with_capacity(input.len() + 8);
    for &b in input.as_bytes() {
        match b {
            b'A'..=b'Z' | b'a'..=b'z' | b'0'..=b'9' | b'-' | b'_' | b'.' | b'~' => {
                out.push(b as char);
            }
            b' ' => out.push('+'),
            _ => {
                const HEX: &[u8; 16] = b"0123456789ABCDEF";
                out.push('%');
                out.push(HEX[(b >> 4) as usize] as char);
                out.push(HEX[(b & 0x0F) as usize] as char);
            }
        }
    }
    out
}

fn starts_with_ignore_case(haystack: &str, needle: &str) -> bool {
    haystack
        .get(..needle.len())
        .map(|s| s.eq_ignore_ascii_case(needle))
        .unwrap_or(false)
}

fn looks_like_host_or_url(input: &str) -> bool {
    let authority = input.split('/').next().unwrap_or(input);
    let host = authority.split(':').next().unwrap_or(authority);
    if host.eq_ignore_ascii_case("localhost") {
        return true;
    }
    if host.parse::<std::net::Ipv4Addr>().is_ok() {
        return true;
    }
    let parts: Vec<&str> = host.split('.').collect();
    if parts.len() < 2 {
        return false;
    }
    let tld = parts[parts.len() - 1];
    tld.len() >= 2
        && tld.chars().all(|c| c.is_ascii_alphabetic())
        && parts.iter().all(|p| {
            !p.is_empty()
                && !p.starts_with('-')
                && !p.ends_with('-')
                && p.chars().all(|c| c.is_ascii_alphanumeric() || c == '-')
        })
}
