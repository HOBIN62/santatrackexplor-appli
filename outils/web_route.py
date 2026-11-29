"""web/route.json (format compact de la version web) depuis tracker/.../raw/santa_route.json."""
import json
d = json.load(open("tracker/src/main/res/raw/santa_route.json"))
dest = []
for x in d["destinations"]:
    det = x.get("details") or {}
    w = det.get("weather") or {}
    ph = (det.get("photos") or [{}])[0]
    dest.append([x["id"], x["arrival"], x["departure"], x["city"], x["region"],
                 round(x["location"]["lat"], 4), round(x["location"]["lng"], 4),
                 x.get("presentsDelivered", 0), x.get("population", 0), w.get("tempC"),
                 ph.get("url"), ph.get("attributionHtml")])
stream = []
for s in d["stream"]:
    for k in ("status", "didyouknow", "imageUrl", "youtubeId"):
        if k in s:
            stream.append([s["timestamp"], k, s[k]])
stream.sort(key=lambda s: s[0])
json.dump({"takeoff": d["destinations"][0]["departure"], "destinations": dest, "stream": stream},
          open("web/route.json", "w"), ensure_ascii=False, separators=(",", ":"))
print(len(dest), len(stream))
