/// Zero-allocation DNS wire-format & IPv4/UDP packet parser/synthesizer for Nova NetShield VPN.

pub struct ParsedUdpDns<'a> {
    pub ip_header_len: usize,
    pub src_ip: [u8; 4],
    pub dst_ip: [u8; 4],
    pub src_port: u16,
    pub dst_port: u16,
    pub dns_payload: &'a [u8],
}

/// Parses a raw IPv4/UDP packet targeting port 53 from Android's VpnService TUN fd.
pub fn parse_ipv4_udp_dns(packet: &[u8]) -> Option<ParsedUdpDns<'_>> {
    if packet.len() < 28 {
        return None;
    }
    let version = packet[0] >> 4;
    if version != 4 {
        return None;
    }
    let ihl = ((packet[0] & 0x0F) as usize) * 4;
    if ihl < 20 || packet.len() < ihl + 8 {
        return None;
    }
    let proto = packet[9];
    if proto != 17 {
        return None; // UDP only
    }
    let src_ip = [packet[12], packet[13], packet[14], packet[15]];
    let dst_ip = [packet[16], packet[17], packet[18], packet[19]];
    let src_port = u16::from_be_bytes([packet[ihl], packet[ihl + 1]]);
    let dst_port = u16::from_be_bytes([packet[ihl + 2], packet[ihl + 3]]);
    if dst_port != 53 {
        return None;
    }
    let udp_len = u16::from_be_bytes([packet[ihl + 4], packet[ihl + 5]]) as usize;
    if udp_len < 8 || ihl + udp_len > packet.len() {
        return None;
    }
    let dns_payload = &packet[ihl + 8..ihl + udp_len];
    if dns_payload.len() < 12 {
        return None;
    }
    Some(ParsedUdpDns {
        ip_header_len: ihl,
        src_ip,
        dst_ip,
        src_port,
        dst_port,
        dns_payload,
    })
}

/// Wraps a DNS response payload back into a valid IPv4/UDP reply packet addressed to the caller.
pub fn build_ipv4_udp_reply(req: &ParsedUdpDns<'_>, dns_response: &[u8]) -> Vec<u8> {
    let ip_len = 20usize;
    let udp_len = 8 + dns_response.len();
    let total_len = ip_len + udp_len;
    let mut out = vec![0u8; total_len];

    // IPv4 header
    out[0] = 0x45; // v4, IHL=5 (20 bytes)
    out[1] = 0x00;
    out[2..4].copy_from_slice(&(total_len as u16).to_be_bytes());
    out[4..6].copy_from_slice(&0x1234u16.to_be_bytes());
    out[6..8].copy_from_slice(&[0x40, 0x00]); // Don't Fragment
    out[8] = 64; // TTL
    out[9] = 17; // UDP
    out[12..16].copy_from_slice(&req.dst_ip);
    out[16..20].copy_from_slice(&req.src_ip);
    let ip_cksum = internet_checksum(&out[0..20]);
    out[10..12].copy_from_slice(&ip_cksum.to_be_bytes());

    // UDP header
    out[20..22].copy_from_slice(&req.dst_port.to_be_bytes());
    out[22..24].copy_from_slice(&req.src_port.to_be_bytes());
    out[24..26].copy_from_slice(&(udp_len as u16).to_be_bytes());
    out[26..28].copy_from_slice(&[0x00, 0x00]); // UDP checksum optional on IPv4
    out[28..].copy_from_slice(dns_response);
    out
}

fn internet_checksum(data: &[u8]) -> u16 {
    let mut sum: u32 = 0;
    let mut i = 0;
    while i + 1 < data.len() {
        sum += u16::from_be_bytes([data[i], data[i + 1]]) as u32;
        i += 2;
    }
    if i < data.len() {
        sum += (data[i] as u32) << 8;
    }
    while (sum >> 16) != 0 {
        sum = (sum & 0xFFFF) + (sum >> 16);
    }
    !(sum as u16)
}

pub fn parse_dns_query_domain(packet: &[u8]) -> Option<String> {
    if packet.len() < 12 {
        return None;
    }
    let qdcount = u16::from_be_bytes([packet[4], packet[5]]);
    if qdcount == 0 {
        return None;
    }
    let mut offset = 12usize;
    let mut labels = Vec::with_capacity(4);
    while offset < packet.len() {
        let len = packet[offset] as usize;
        if len == 0 {
            break;
        }
        if len & 0xC0 != 0 {
            return None; // compression pointer unsupported in question name
        }
        offset += 1;
        if offset + len > packet.len() {
            return None;
        }
        let label = std::str::from_utf8(&packet[offset..offset + len]).ok()?;
        labels.push(label.to_ascii_lowercase());
        offset += len;
    }
    if labels.is_empty() {
        None
    } else {
        Some(labels.join("."))
    }
}

/// Builds a minimal RFC 1035 NXDOMAIN response matching the query's transaction ID and question.
pub fn build_nxdomain_response(query: &[u8]) -> Option<Vec<u8>> {
    if query.len() < 12 {
        return None;
    }
    let mut offset = 12usize;
    while offset < query.len() && query[offset] != 0 {
        let len = query[offset] as usize;
        offset = offset.checked_add(1 + len)?;
    }
    // Include null terminator + QTYPE (2) + QCLASS (2)
    let question_end = offset.checked_add(5)?;
    if question_end > query.len() {
        return None;
    }
    let mut resp = Vec::with_capacity(question_end);
    resp.extend_from_slice(&query[..2]); // Transaction ID
    resp.push(0x81); // QR=1, RD=1
    resp.push(0x83); // RA=1, RCODE=3 (NXDOMAIN)
    resp.extend_from_slice(&[0x00, 0x01]); // QDCOUNT=1
    resp.extend_from_slice(&[0x00, 0x00]); // ANCOUNT=0
    resp.extend_from_slice(&[0x00, 0x00]); // NSCOUNT=0
    resp.extend_from_slice(&[0x00, 0x00]); // ARCOUNT=0
    resp.extend_from_slice(&query[12..question_end]);
    Some(resp)
}
