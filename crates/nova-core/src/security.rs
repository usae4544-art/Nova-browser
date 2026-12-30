use crate::models::NOVA_HOME_URL;
use crate::url_resolver::extract_host;
use sha2::{Digest, Sha256};

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum PageSecurityState {
    NovaHome,
    SecureHttps,
    InsecureHttp,
    CertError,
}

impl PageSecurityState {
    pub fn as_code(self) -> i32 {
        match self {
            PageSecurityState::NovaHome => 0,
            PageSecurityState::SecureHttps => 1,
            PageSecurityState::InsecureHttp => 2,
            PageSecurityState::CertError => 3,
        }
    }
}

pub fn classify_url_security(url: &str, has_ssl_error: bool) -> PageSecurityState {
    if has_ssl_error {
        return PageSecurityState::CertError;
    }
    let trimmed = url.trim();
    if trimmed.is_empty() || trimmed.eq_ignore_ascii_case(NOVA_HOME_URL) {
        PageSecurityState::NovaHome
    } else if trimmed.len() >= 8 && trimmed[..8].eq_ignore_ascii_case("https://") {
        PageSecurityState::SecureHttps
    } else {
        PageSecurityState::InsecureHttp
    }
}

pub fn detect_suspicious_url_warning(url: &str) -> Option<&'static str> {
    if url.is_empty() || url.eq_ignore_ascii_case(NOVA_HOME_URL) {
        return None;
    }
    let after_scheme = match url.find("://") {
        Some(idx) => &url[idx + 3..],
        None => url,
    };
    let authority = after_scheme.split('/').next().unwrap_or("");
    if authority.contains('@') {
        return Some("Suspicious URL: contains embedded '@' authority redirect.");
    }
    let host = extract_host(url);
    if host.contains("xn--") {
        return Some("Punycode domain detected. Verify the website spelling carefully.");
    }
    if host.parse::<std::net::Ipv4Addr>().is_ok() {
        let lower = url.to_ascii_lowercase();
        if lower.contains("login")
            || lower.contains("bank")
            || lower.contains("verify")
            || lower.contains("signin")
        {
            return Some("Caution: Sensitive login page hosted on a raw IP address.");
        }
    }
    None
}

pub fn generate_salt() -> String {
    let mut bytes = [0u8; 16];
    let _ = getrandom::getrandom(&mut bytes);
    to_hex(&bytes)
}

pub fn hash_pin(pin: &str, salt: &str) -> String {
    hash_secret(pin, salt, "nova_vault_v1")
}

pub fn verify_pin(pin: &str, expected_hash: &str, salt: &str) -> bool {
    if expected_hash.is_empty() || salt.is_empty() {
        return false;
    }
    let actual = hash_pin(pin, salt);
    constant_time_eq(actual.as_bytes(), expected_hash.as_bytes())
}

pub fn is_valid_ip_address(address: &str) -> bool {
    address.trim().parse::<std::net::IpAddr>().is_ok()
}

fn hash_secret(secret: &str, salt: &str, domain: &str) -> String {
    let initial = format!("{salt}:{secret}:{domain}");
    let mut current = Sha256::digest(initial.as_bytes()).to_vec();
    for _ in 0..9_999 {
        let next = Sha256::digest(&current);
        current.copy_from_slice(&next);
    }
    to_hex(&current)
}

fn constant_time_eq(a: &[u8], b: &[u8]) -> bool {
    if a.len() != b.len() {
        return false;
    }
    let mut diff: u8 = 0;
    for (x, y) in a.iter().zip(b.iter()) {
        diff |= x ^ y;
    }
    diff == 0
}

fn to_hex(bytes: &[u8]) -> String {
    const HEX: &[u8; 16] = b"0123456789abcdef";
    let mut out = String::with_capacity(bytes.len() * 2);
    for &b in bytes {
        out.push(HEX[(b >> 4) as usize] as char);
        out.push(HEX[(b & 0x0F) as usize] as char);
    }
    out
}
