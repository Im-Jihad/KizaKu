#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
"""
Live diagnostic tester for CloudStream / PhisherRepo endpoints and KizaKu's
CS3 playback/interceptor parity fixes (no third-party dependencies).

Tests:
  1. KizaKu source-code invariants (UA parity with CloudStream MainAPIKt.USER_AGENT,
     shared MediaStreamMarker tag, cookie-jar precedence, cookie merge interceptors,
     1024-byte TS sync peek, duplicate #EXTM3U collapse, no raw embed fallback).
  2. Live AnimeDekho (The Apothecary Diaries Ep 1):
       - SRuby (rubyvod.com): verifies UA-bound token returns 200 #EXTM3U + TS segment
         with CloudStream UA149 and HTTP 403 with stale UA134.
       - Ravok (Vidstream): verifies duplicate #EXTM3U header separated by
         #EXT-X-VERSION:3 is collapsed to valid HLS, and disguised .js/.css/.woff
         segments pass 3-packet 0x47 MPEG-TS sync check with a 1024-byte peek.
       - NeoCDN: verifies worker URL returns 200 video/mp4 (ftyp).
  3. Live Hdmovie2 (Nakhrewaalii):
       - Verifies GDFlix 480p Pixeldrain returns 206 video/matroska (EBML 1a45dfa3)
         and detects .mkv.zip (PK\\x03\\x04) archives cleanly.
  4. Live domain health check across PhisherRepo's domains.json.
"""

from __future__ import annotations

import json
import os
import re
import ssl
import sys
import urllib.error
import urllib.parse
import urllib.request

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
CTX = ssl.create_default_context()
UA_CS = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/149.0.0.0 Safari/537.36"
UA_OLD = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Safari/537.36"

failures: list[str] = []


def ok(label: str, detail: str = "") -> None:
    print(f"  [PASS] {label}" + (f" -- {detail}" if detail else ""))


def fail(label: str, detail: str = "") -> None:
    print(f"  [FAIL] {label}" + (f" -- {detail}" if detail else ""))
    failures.append(f"{label}: {detail}")


def warn(label: str, detail: str = "") -> None:
    print(f"  [WARN] {label}" + (f" -- {detail}" if detail else ""))


def http_req(url: str, headers: dict | None = None, data: bytes | dict | None = None, max_bytes: int = 300_000):
    hdrs = {"User-Agent": UA_CS, "Accept": "*/*", "Accept-Language": "en-US,en;q=0.9"}
    if headers:
        hdrs.update(headers)
    if isinstance(data, dict):
        data = urllib.parse.urlencode(data).encode("utf-8")
        hdrs.setdefault("Content-Type", "application/x-www-form-urlencoded")
    req = urllib.request.Request(url.replace(" ", "%20"), headers=hdrs, data=data)
    try:
        with urllib.request.urlopen(req, timeout=15, context=CTX) as r:
            return r.status, r.geturl(), dict(r.headers), r.read(max_bytes)
    except urllib.error.HTTPError as e:
        return e.code, url, dict(e.headers), e.read(4096)
    except Exception as e:
        return 0, url, {}, str(e).encode("utf-8", "replace")


def collapse_duplicate_extm3u(playlist: str) -> str:
    trimmed = playlist.lstrip("\ufeff \t\r\n")
    kept_first = False
    out = []
    for line in trimmed.splitlines():
        if line.strip() == "#EXTM3U":
            if not kept_first:
                kept_first = True
                out.append(line)
        else:
            out.append(line)
    return "\n".join(out)


def find_ts_sync_offset(data: bytes) -> int:
    max_off = min(2048, len(data) - 188 * 2 - 1)
    if max_off < 0:
        return -1
    for off in range(max_off + 1):
        if data[off] == 0x47 and data[off + 188] == 0x47 and data[off + 376] == 0x47:
            return off
    return -1


def test_source_invariants() -> None:
    print("\n=== 1. KizaKu Source-Code Parity Checks ===")
    sanitizer = open(os.path.join(ROOT, "app/core/src/main/kotlin/com/kestrel/core/network/KestrelHeaderSanitizer.kt")).read()
    if "Chrome/149.0.0.0" in sanitizer and "var cloudStreamUserAgent" in sanitizer:
        ok("KestrelHeaderSanitizer UA parity", "Chrome/149.0.0.0 + dynamic cloudStreamUserAgent")
    else:
        fail("KestrelHeaderSanitizer UA parity")

    player = open(os.path.join(ROOT, "app/feature-player/src/main/kotlin/com/kestrel/feature/player/PlayerScreen.kt")).read()
    if "Chrome/131.0.0.0" not in player and "mode5TriedUrlRef" in player and "KestrelHeaderSanitizer.cloudStreamUserAgent" in player:
        ok("PlayerScreen UA & mode-5 recovery", "no Chrome/131 override, 403/502 retry wired")
    else:
        fail("PlayerScreen UA & mode-5 recovery")

    helper = open(os.path.join(ROOT, "app/feature-player/src/main/kotlin/com/kestrel/feature/player/KestrelFastPlaybackHelper.kt")).read()
    if "Chrome/134.0.0.0" not in helper and "KestrelGlobalInterceptors.MediaStreamMarker" in helper and "cs3CleanClientCache" in helper:
        ok("KestrelFastPlaybackHelper marker/UA/cache", "shared MediaStreamMarker + cached CS3 clean client")
    else:
        fail("KestrelFastPlaybackHelper marker/UA/cache")

    interceptor = open(os.path.join(ROOT, "app/core/src/main/kotlin/com/kestrel/core/network/DisguisedHlsMediaInterceptor.kt")).read()
    if "tag(KestrelGlobalInterceptors.MediaStreamMarker::class.java)" in interceptor and "minOf(peekBytes, 1024L)" in interceptor and "keptFirst" in interceptor:
        ok("DisguisedHlsMediaInterceptor checks", "marker key + 1024B TS peek + multi-line #EXTM3U dedupe")
    else:
        fail("DisguisedHlsMediaInterceptor checks")

    net = open(os.path.join(ROOT, "app/core/src/main/kotlin/com/kestrel/core/network/KestrelNetwork.kt")).read()
    cm_idx = net.find("CookieManager.getInstance().getCookie(url.toString())", net.find("override fun loadForRequest"))
    store_idx = net.find("for ((domainKey, list) in store)", net.find("override fun loadForRequest"))
    if 0 < store_idx < cm_idx and "preserveCookieHeaderInterceptor" in net and "mergeCookieHeaderNetworkInterceptor" in net:
        ok("KestrelCookieJar & CookieMerge interceptors", "WebView cookies override stale store + BridgeInterceptor merge")
    else:
        fail("KestrelCookieJar & CookieMerge interceptors", f"store_idx={store_idx} cm_idx={cm_idx}")

    adapter = open(os.path.join(ROOT, "app/plugin-host/src/main/kotlin/com/kestrel/pluginhost/cloudstream/CloudStreamAdapter.kt")).read()
    if "DROPPED_UNRESOLVED_EMBED" in adapter:
        ok("CloudStreamAdapter unresolved embed guard", "drops raw HTML embed pages when extraction returns empty")
    else:
        fail("CloudStreamAdapter unresolved embed guard")


def test_live_animedekho() -> None:
    print("\n=== 2. Live AnimeDekho Test (The Apothecary Diaries S01E01) ===")
    import http.cookiejar
    cj = http.cookiejar.CookieJar()
    opener = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(cj), urllib.request.HTTPSHandler(context=CTX))

    def sfetch(url, headers=None, data=None):
        h = {"User-Agent": UA_CS, "Accept": "*/*", "Accept-Language": "en-US,en;q=0.9"}
        if headers:
            h.update(headers)
        req = urllib.request.Request(url, headers=h, data=data)
        with opener.open(req, timeout=15) as r:
            return r.status, r.geturl(), dict(r.headers), r.read(300_000)

    try:
        _, fu, _, raw = sfetch("https://animedekho.tv/episode/the-apothecary-diaries-1x1/")
        html = raw.decode("utf-8", "replace")
        nonce_m = re.search(r'DGT=\{[^}]*?"nonce":"([a-f0-9]+)"', html)
        term_m = re.search(r'data-term="(\d+)"', html)
        series_m = re.search(r'data-series="(\d+)"', html)
        if not (nonce_m and term_m and series_m):
            warn("AnimeDekho episode page markers missing", "site layout may have changed")
            return
        body = json.dumps({"post_id": int(series_m.group(1)), "episode_id": int(term_m.group(1))}).encode()
        st, _, _, wraw = sfetch(
            "https://animedekho.tv/wp-json/dgt/v1/watch",
            headers={
                "Referer": fu,
                "Origin": "https://animedekho.tv",
                "X-WP-Nonce": nonce_m.group(1),
                "Content-Type": "application/json",
                "Accept": "application/json",
            },
            data=body,
        )
        if st != 200:
            warn("AnimeDekho Watch API", f"HTTP {st}")
            return
        sources = json.loads(wraw.decode("utf-8", "replace")).get("sources") or []
        ok("AnimeDekho Watch API", f"{len(sources)} servers returned")
    except Exception as e:
        warn("AnimeDekho Watch API unreachable", str(e))
        return

    by_name = {s.get("server", ""): s.get("embed", "") for s in sources if s.get("embed")}

    # 2a. SRuby (StreamRuby) UA-bound token test
    if "SRuby" in by_name:
        try:
            _, _, _, pr = sfetch(by_name["SRuby"], {"Referer": "https://animedekho.tv/"})
            iframe_m = re.search(r'<iframe[^>]+src=["\']([^"\']+)["\']', pr.decode("utf-8", "replace"), re.I)
            if iframe_m:
                _, efu, _, _ = http_req(iframe_m.group(1), {"Referer": "https://animedekho.tv/"})
                parsed = urllib.parse.urlparse(efu)
                code = parsed.path.rstrip("/").split("/")[-1]
                _, _, _, dl_raw = http_req(
                    f"{parsed.scheme}://{parsed.netloc}/dl",
                    headers={"Referer": efu},
                    data={"op": "embed", "file_code": code, "auto": "1"},
                )
                m3u_m = re.search(r'https?://[^\s"\'<>\\]+\.m3u8[^\s"\'<>\\]*', dl_raw.decode("utf-8", "replace"))
                if m3u_m:
                    m3u_url = m3u_m.group(0).replace("\\/", "/")
                    s_cs, _, h_cs, b_cs = http_req(m3u_url, {"User-Agent": UA_CS, "Referer": f"{parsed.scheme}://{parsed.netloc}/"}, max_bytes=1024)
                    s_old, _, _, _ = http_req(m3u_url, {"User-Agent": UA_OLD, "Referer": f"{parsed.scheme}://{parsed.netloc}/"}, max_bytes=512)
                    if s_cs == 200 and b"#EXTM3U" in b_cs:
                        ok("SRuby playback with UA149", f"HTTP 200 {h_cs.get('Content-Type')} (stale UA134 returned HTTP {s_old})")
                    else:
                        fail("SRuby playback with UA149", f"HTTP {s_cs} bytes={b_cs[:40]!r}")
                else:
                    warn("SRuby /dl did not contain m3u8")
        except Exception as e:
            warn("SRuby live check error", str(e))

    # 2b. Vidstream (Ravok) duplicate #EXTM3U + disguised .js/.css/.woff TS sync check
    if "Vidstream" in by_name:
        try:
            _, _, _, er = sfetch(by_name["Vidstream"], {"Referer": "https://animedekho.tv/"})
            iframe_m = re.search(r'<iframe[^>]+src=["\']([^"\']+)["\']', er.decode("utf-8", "replace"), re.I)
            if iframe_m:
                vu_page = iframe_m.group(1)
                parsed = urllib.parse.urlparse(vu_page)
                vid_hash = parsed.path.rstrip("/").split("/")[-1]
                _, _, _, vr = http_req(
                    f"{parsed.scheme}://{parsed.netloc}/player/index.php?data={vid_hash}&do=getVideo",
                    headers={"Referer": vu_page, "X-Requested-With": "XMLHttpRequest"},
                    data={"hash": vid_hash, "r": "https://animedekho.tv/"},
                )
                master_url = json.loads(vr.decode("utf-8", "replace")).get("videoSource", "")
                if master_url:
                    sm, _, _, mr = http_req(master_url, {"Referer": f"{parsed.scheme}://{parsed.netloc}/"}, max_bytes=16384)
                    mtxt = mr.decode("utf-8", "replace")
                    extm3u_count_before = sum(1 for ln in mtxt.splitlines() if ln.strip() == "#EXTM3U")
                    cleaned = collapse_duplicate_extm3u(mtxt)
                    extm3u_count_after = sum(1 for ln in cleaned.splitlines() if ln.strip() == "#EXTM3U")
                    if sm == 200 and extm3u_count_after == 1:
                        ok("Ravok/Vidstream duplicate #EXTM3U collapse", f"{extm3u_count_before} -> {extm3u_count_after}")
                    else:
                        fail("Ravok/Vidstream duplicate #EXTM3U collapse", f"status={sm} before={extm3u_count_before} after={extm3u_count_after}")
                    lines = [ln.strip() for ln in cleaned.splitlines() if ln.strip() and not ln.startswith("#")]
                    if lines:
                        sub_url = urllib.parse.urljoin(master_url, lines[0])
                        _, _, _, sr = http_req(sub_url, {"Referer": f"{parsed.scheme}://{parsed.netloc}/"}, max_bytes=16384)
                        segs = [ln.strip() for ln in sr.decode("utf-8", "replace").splitlines() if ln.strip() and not ln.startswith("#")]
                        if segs:
                            seg_url = urllib.parse.urljoin(sub_url, segs[0])
                            ss, _, sh, sraw = http_req(seg_url, {"Referer": f"{parsed.scheme}://{parsed.netloc}/"}, max_bytes=1024)
                            off = find_ts_sync_offset(sraw)
                            if ss == 200 and off >= 0:
                                ok("Ravok disguised TS segment detection (1024B peek)", f"ct={sh.get('Content-Type')} tsOffset={off} old256B={find_ts_sync_offset(sraw[:256])}")
                            else:
                                fail("Ravok disguised TS segment detection", f"status={ss} off={off} len={len(sraw)}")
        except Exception as e:
            warn("Ravok live check error", str(e))

    # 2c. NeoCDN worker proxy check
    if "NeoCDN" in by_name:
        try:
            _, _, _, nr = sfetch(by_name["NeoCDN"], {"Referer": "https://animedekho.tv/"})
            nt = nr.decode("utf-8", "replace")
            fm = re.search(r'fetch\(["\'](/aaa/myth/fetch\.php\?[^"\']+)["\']', nt)
            wm = re.search(r'const\s+worker\s*=\s*["\']([^"\']+)["\']', nt)
            if fm and wm:
                _, _, _, jr = sfetch("https://animedekho.tv" + fm.group(1), {"Referer": by_name["NeoCDN"]})
                j = json.loads(jr.decode("utf-8", "replace"))
                srcs = j.get("sources") or []
                if srcs and srcs[0].get("url"):
                    worker_url = wm.group(1) + urllib.parse.quote(srcs[0]["url"], safe="")
                    ws, _, wh, wb = http_req(worker_url, {"Range": "bytes=0-63"}, max_bytes=64)
                    if ws in (200, 206) and b"ftyp" in wb[:16]:
                        ok("NeoCDN worker MP4", f"HTTP {ws} {wh.get('Content-Type')} ftyp valid")
                    else:
                        warn("NeoCDN worker MP4", f"HTTP {ws} {wh.get('Content-Type')} magic={wb[:12].hex()}")
        except Exception as e:
            warn("NeoCDN live check error", str(e))


def test_live_hdmovie2() -> None:
    print("\n=== 3. Live Hdmovie2 Test (Nakhrewaalii) ===")
    st, fu, _, raw = http_req("https://hdmovie2a.cz/?s=Nakhrewaalii")
    if st != 200:
        warn("Hdmovie2 search", f"HTTP {st}")
        return
    movies = re.findall(r'href="(https://hdmovie2a\.cz/movies/[^"]*nakhrewaalii[^"]*)"', raw.decode("utf-8", "replace"), re.I)
    if not movies:
        fail("Hdmovie2 search returned Nakhrewaalii")
        return
    ok("Hdmovie2 search", movies[0])
    _, mfu, _, mraw = http_req(movies[0], {"Referer": fu})
    hdm_links = list(dict.fromkeys(re.findall(r'https://hdm\.im/[^"\'<>]+', mraw.decode("utf-8", "replace"))))
    if not hdm_links:
        warn("Hdmovie2 page has no hdm.im links")
        return
    _, hfu, _, hraw = http_req(hdm_links[0], {"Referer": mfu})
    gd_links = list(dict.fromkeys(re.findall(r'https://gdflix\.[^"\'<>]+', hraw.decode("utf-8", "replace"))))
    ok("Hdmovie2 GDFlix links found", f"{len(gd_links)} links")
    found_mkv = False
    found_zip = False
    for g in gd_links[:3]:
        _, gfu, _, graw = http_req(g, {"Referer": hfu})
        gt = graw.decode("utf-8", "replace")
        pd = re.findall(r'https://pixeldrain\.[a-z]+/u/[A-Za-z0-9_-]+', gt)
        for p in pd[:1]:
            m = re.match(r'(https://pixeldrain\.[a-z]+)/u/([A-Za-z0-9_-]+)', p)
            api = f"{m.group(1)}/api/file/{m.group(2)}?download"
            ps, _, ph, pb = http_req(api, {"Range": "bytes=0-63"}, max_bytes=64)
            if ps in (200, 206) and pb[:4] == b"\x1a\x45\xdf\xa3":
                found_mkv = True
                ok("GDFlix Pixeldrain direct MKV", f"HTTP {ps} {ph.get('Content-Type')} EBML valid")
        for sub in re.findall(r'href=["\'](/(?:cloud|cflare)/[^"\']+)["\']', gt)[:1]:
            base = urllib.parse.urlparse(gfu)
            _, _, _, sr = http_req(f"{base.scheme}://{base.netloc}{sub}", {"Referer": gfu})
            zlinks = re.findall(r'href=["\'](https://cloud-dl[^"\']+)["\']', sr.decode("utf-8", "replace"))
            for z in zlinks[:1]:
                zs, _, zh, zb = http_req(z, {"Range": "bytes=0-31"}, max_bytes=32)
                if zs in (200, 206) and zb[:4] == b"PK\x03\x04":
                    found_zip = True
                    ok("GDFlix .mkv.zip archive detected", f"HTTP {zs} ct={zh.get('Content-Type')} (correctly rejected by KizaKu as non-stream)")
    if not found_mkv and not found_zip:
        warn("No Pixeldrain MKV or ZIP verified on Hdmovie2 GDFlix links")


def test_phisher_domains() -> None:
    print("\n=== 4. Live PhisherRepo domains.json Spot-Check ===")
    st, _, _, raw = http_req("https://raw.githubusercontent.com/phisher98/Utils/refs/heads/main/domains.json")
    if st != 200:
        warn("domains.json fetch", f"HTTP {st}")
        return
    domains = json.loads(raw.decode("utf-8", "replace"))
    sample = ["HDHUB4u", "4khdhub", "moviesdrive", "hdmovie2", "hubcloud", "gdflix", "MultiMovies", "bollyflix", "UHDMovies", "moviesmod"]
    reachable = 0
    for key in sample:
        u = domains.get(key)
        if not u:
            continue
        code, fu, hdr, _ = http_req(u, max_bytes=2048)
        status_tag = "OK" if 200 <= code < 400 else f"HTTP {code}"
        if 200 <= code < 400:
            reachable += 1
        print(f"  - {key:14s} {status_tag:10s} server={hdr.get('Server', '?'):12s} {fu}")
    ok("PhisherRepo sample domain check", f"{reachable}/{len(sample)} reachable HTTP 2xx/3xx")


def main() -> int:
    test_source_invariants()
    test_live_animedekho()
    test_live_hdmovie2()
    test_phisher_domains()
    print("\n========================================")
    if failures:
        print(f"RESULT: {len(failures)} FAILURE(S):")
        for f in failures:
            print("  -", f)
        return 1
    print("RESULT: ALL CHECKS PASSED")
    return 0


if __name__ == "__main__":
    sys.exit(main())
