#![cfg_attr(target_os = "windows", windows_subsystem = "windows")]
use std::io::{self, Read, Write};
use std::net::{IpAddr, Ipv4Addr, SocketAddr, TcpStream};
use std::path::Path;
use std::time::Duration;

const MAX_REQUEST: usize = 16_384;
const MAX_RESPONSE: usize = 524_288;
const UNAVAILABLE: &[u8] = br#"{"ok":false,"code":"desktop_offline","message":"Open Nothing Player and enable Browser connection in Settings."}"#;
const INVALID: &[u8] =
    br#"{"ok":false,"code":"invalid_request","message":"Invalid native message."}"#;

fn endpoint(root: &Path) -> io::Result<(u16, String)> {
    // Never log tokens or accept a host/address from browser messages.
    let file = std::fs::File::open(root.join("browser-bridge").join("endpoint"))?;
    let mut body = String::new();
    file.take(256).read_to_string(&mut body)?;
    let mut lines = body.lines();
    let port: u16 = lines
        .next()
        .and_then(|v| v.parse().ok())
        .filter(|p| *p != 0)
        .ok_or_else(|| io::Error::new(io::ErrorKind::InvalidData, "port"))?;
    let token = lines
        .next()
        .filter(|v| v.len() == 64 && v.bytes().all(|b| b.is_ascii_hexdigit()))
        .ok_or_else(|| io::Error::new(io::ErrorKind::InvalidData, "token"))?;
    if lines.next().is_some() {
        return Err(io::ErrorKind::InvalidData.into());
    }
    Ok((port, token.to_owned()))
}
fn relay(root: &Path, request: &[u8]) -> io::Result<Vec<u8>> {
    let (port, token) = endpoint(root)?;
    let address = SocketAddr::new(IpAddr::V4(Ipv4Addr::LOCALHOST), port);
    let mut stream = TcpStream::connect_timeout(&address, Duration::from_millis(750))?;
    stream.set_read_timeout(Some(Duration::from_secs(3)))?;
    stream.set_write_timeout(Some(Duration::from_secs(2)))?;
    stream.write_all(token.as_bytes())?;
    stream.write_all(&(request.len() as u32).to_be_bytes())?;
    stream.write_all(request)?;
    let mut len = [0u8; 4];
    stream.read_exact(&mut len)?;
    let size = u32::from_be_bytes(len) as usize;
    if size == 0 || size > MAX_RESPONSE {
        return Err(io::ErrorKind::InvalidData.into());
    }
    let mut response = vec![0u8; size];
    stream.read_exact(&mut response)?;
    Ok(response)
}
fn run<R: Read, W: Write>(mut input: R, mut output: W, root: &Path) -> io::Result<()> {
    loop {
        let mut len = [0u8; 4];
        match input.read_exact(&mut len) {
            Ok(()) => {}
            Err(e) if e.kind() == io::ErrorKind::UnexpectedEof => return Ok(()),
            Err(e) => return Err(e),
        }
        let size = u32::from_le_bytes(len) as usize;
        if size == 0 || size > MAX_REQUEST {
            write_frame(&mut output, INVALID)?;
            return Ok(());
        }
        let mut request = vec![0u8; size];
        input.read_exact(&mut request)?;
        let response = relay(root, &request).unwrap_or_else(|_| UNAVAILABLE.to_vec());
        write_frame(&mut output, &response)?;
    }
}
fn write_frame<W: Write>(output: &mut W, bytes: &[u8]) -> io::Result<()> {
    output.write_all(&(bytes.len() as u32).to_le_bytes())?;
    output.write_all(bytes)?;
    output.flush()
}
fn main() {
    // Windows installs the browser's stdin/stdout pipes before spawning this hidden host.
    let root = std::env::var_os("LOCALAPPDATA")
        .map(std::path::PathBuf::from)
        .unwrap_or_default()
        .join("NothingPlayer");
    let _ = run(io::stdin().lock(), io::stdout().lock(), &root);
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn rejects_oversized_input() {
        let mut output = Vec::new();
        run(
            &((MAX_REQUEST + 1) as u32).to_le_bytes()[..],
            &mut output,
            Path::new("missing"),
        )
        .unwrap();
        assert_eq!(&output[4..], INVALID);
    }
    #[test]
    fn offline_is_structured() {
        let mut input = vec![];
        write_frame(&mut input, br#"{"version":1,"action":"snapshot"}"#).unwrap();
        let mut output = vec![];
        run(&input[..], &mut output, Path::new("missing-endpoint")).unwrap();
        assert_eq!(&output[4..], UNAVAILABLE);
    }
}
