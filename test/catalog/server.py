#!/usr/bin/env python3
"""A small sample catalogue that answers like the real one. The tests use it, so they never leave this computer."""
import json, os, re, sys
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import parse_qs, urlparse
HERE = os.path.dirname(os.path.abspath(__file__)); DATA = json.load(open(HERE + "/sample.json", encoding="utf-8")); PORT = int(sys.argv[1]) if len(sys.argv) > 1 else 8099
def artist(a): return {"wrapperType": "artist", "artistType": "Artist", "artistName": a["name"], "artistLinkUrl": "https://music.apple.com/il/artist/%d?uo=4" % a["id"], "artistId": a["id"], "primaryGenreName": a["genre"], "primaryGenreId": 21}
def album(a, x): return {"wrapperType": "collection", "collectionType": "Album", "artistId": a["id"], "collectionId": x["id"], "artistName": a["name"], "collectionName": x["title"], "collectionCensoredName": x["title"], "artworkUrl60": f"http://127.0.0.1:{PORT}/image/thumb/Music/{x['id']}.jpg/60x60bb.jpg", "artworkUrl100": f"http://127.0.0.1:{PORT}/image/thumb/Music/{x['id']}.jpg/100x100bb.jpg", "collectionExplicitness": "notExplicit", "trackCount": x["tracks"], "country": "ISR", "currency": "ILS", "releaseDate": "%d-06-01T07:00:00Z" % x["year"], "primaryGenreName": a["genre"]}
class H(BaseHTTPRequestHandler):
    def log_message(self, *a): print(self.path, flush=True)
    def send(self, body, kind, code=200): self.send_response(code); self.send_header("Content-Type", kind); self.send_header("Content-Length", str(len(body))); self.end_headers(); self.wfile.write(body)
    def do_GET(self):
        u = urlparse(self.path); q = {k: v[0] for k, v in parse_qs(u.query).items()}; m = re.match(r"/image/thumb/Music/(\d+)\.jpg/600x600bb\.jpg$", u.path)
        if m: p = f"{HERE}/covers/{m.group(1)}.jpg"; return self.send(open(p, "rb").read(), "image/jpeg") if os.path.exists(p) else self.send(b"", "text/plain", 404)
        if u.path == "/search" and q.get("entity") == "musicArtist" and q.get("attribute") == "artistTerm": t = q.get("term", "").lower(); r = [artist(a) for a in DATA if t in a["name"].lower() or (a["alt"] and t in a["alt"].lower())]
        elif u.path == "/lookup": ids = [int(i) for i in q.get("id", "0").split(",")]; r = []; [r.extend([artist(a)] + [album(a, x) for x in a["albums"]]) for a in DATA if a["id"] in ids]
        else: return self.send(b"", "text/plain", 404)
        self.send(("\n\n\n" + json.dumps({"resultCount": len(r), "results": r}, ensure_ascii=False)).encode(), "text/javascript; charset=utf-8")
if __name__ == "__main__": ThreadingHTTPServer(("127.0.0.1", PORT), H).serve_forever()
