#!/usr/bin/env python3
"""A small sample catalogue that answers like the real one. The tests use it, so they never leave this computer."""
import json, os, re, sys
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import parse_qs, urlparse
HERE = os.path.dirname(os.path.abspath(__file__)); DATA = json.load(open(HERE + "/sample.json", encoding="utf-8")); PORT = int(sys.argv[1]) if len(sys.argv) > 1 else 8099
def artist(a): return {"wrapperType": "artist", "artistType": "Artist", "artistName": a["name"], "artistLinkUrl": "https://music.apple.com/il/artist/%d?uo=4" % a["id"], "artistId": a["id"], "primaryGenreName": a["genre"], "primaryGenreId": 21}
def album(a, x): return {"wrapperType": "collection", "collectionType": "Album", "artistId": a["id"], "collectionId": x["id"], "artistName": a["name"], "collectionName": x["title"], "collectionCensoredName": x["title"], "artworkUrl60": f"http://127.0.0.1:{PORT}/image/thumb/Music/{x['id']}.jpg/60x60bb.jpg", "artworkUrl100": f"http://127.0.0.1:{PORT}/image/thumb/Music/{x['id']}.jpg/100x100bb.jpg", "collectionExplicitness": "notExplicit", "trackCount": x["tracks"], "country": "ISR", "currency": "ILS", "releaseDate": "%d-06-01T07:00:00Z" % x["year"], "primaryGenreName": a["genre"]}
N = ["הראשון", "השני", "השלישי", "הרביעי", "החמישי", "השישי", "השביעי", "השמיני", "התשיעי", "העשירי", "האחד עשר", "השנים עשר", "השלושה עשר"]
def songs(a, x): return [{"wrapperType": "track", "kind": "song", "artistId": a["id"], "collectionId": x["id"], "trackId": x["id"] * 100 + n, "artistName": a["name"], "collectionName": x["title"], "trackName": "השיר " + N[n] if n < len(N) else "שיר %d" % (n + 1), "trackCount": x["tracks"], "trackNumber": n + 1, "discCount": 1, "discNumber": 1, "trackTimeMillis": 150000 + (n * 37 + x["id"]) % 11 * 13000} for n in range(x["tracks"])]
def there(a, x, other=False): return {"name": x["title"], "uri": "spotify:album:%d" % x["id"], "album_type": "album", "total_tracks": x["tracks"], "release_date": "%d-01-01" % x["year"], "artists": [{"name": a["alt"] or a["name"]}]}
class H(BaseHTTPRequestHandler):
    def do_POST(self):
        b = self.rfile.read(int(self.headers.get("Content-Length", "0"))).decode(); q = {k: v[0] for k, v in parse_qs(b).items()}; print(self.path, q.get("grant_type"), sorted(q), flush=True)
        if self.path != "/spotify/token" or (q.get("grant_type") == "authorization_code" and q.get("code") != "right") or not q.get("client_id"): return self.send(b'{"error":"invalid_grant"}', "application/json", 400)
        self.send(json.dumps({"access_token": "token-1", "token_type": "Bearer", "expires_in": 3600, "refresh_token": "keep-1", "scope": "app-remote-control streaming"}).encode(), "application/json")
    def log_message(self, *a): print(self.path, flush=True)
    def send(self, body, kind, code=200): self.send_response(code); self.send_header("Content-Type", kind); self.send_header("Content-Length", str(len(body))); self.end_headers(); self.wfile.write(body)
    def do_GET(self):
        u = urlparse(self.path); q = {k: v[0] for k, v in parse_qs(u.query).items()}; m = re.match(r"/image/thumb/Music/(\d+)\.jpg/600x600bb\.jpg$", u.path)
        if m: p = f"{HERE}/covers/{m.group(1)}.jpg"; return self.send(open(p, "rb").read(), "image/jpeg") if os.path.exists(p) else self.send(b"", "text/plain", 404)
        if u.path == "/spotify/authorize": return self.send(b"<html><body style='font-size:60px'>sign in here</body></html>", "text/html")
        if u.path == "/spotify/v1/search":
            if self.headers.get("Authorization") != "Bearer token-1": return self.send(b"{}", "application/json", 401)
            t = q.get("q", "").replace("album:", "").replace("artist:", ""); l = [there(a, x) for a in DATA for x in a["albums"] if x["title"] in t] if q.get("type") == "album" else []; return self.send(json.dumps({q.get("type") + "s": {"items": l}}).encode(), "application/json")
        if u.path == "/search" and q.get("entity") == "musicArtist" and q.get("attribute") == "artistTerm": t = q.get("term", "").lower(); r = [artist(a) for a in DATA if t in a["name"].lower() or (a["alt"] and t in a["alt"].lower())]
        elif u.path == "/lookup" and q.get("entity") == "song": i = int(q.get("id", "0")); r = [y for a in DATA for x in a["albums"] if x["id"] == i for y in [album(a, x)] + songs(a, x)]
        elif u.path == "/lookup": ids = [int(i) for i in q.get("id", "0").split(",")]; r = []; [r.extend([artist(a)] + [album(a, x) for x in a["albums"]]) for a in DATA if a["id"] in ids]
        else: return self.send(b"", "text/plain", 404)
        self.send(("\n\n\n" + json.dumps({"resultCount": len(r), "results": r}, ensure_ascii=False)).encode(), "text/javascript; charset=utf-8")
if __name__ == "__main__": ThreadingHTTPServer(("127.0.0.1", PORT), H).serve_forever()
