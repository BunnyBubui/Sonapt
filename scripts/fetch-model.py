"""Fetch the pinned Google YAMNet model; validate and extract its embedded labels."""
from pathlib import Path
import urllib.request, hashlib, zipfile, io
URL = "https://storage.googleapis.com/mediapipe-models/audio_classifier/yamnet/float32/latest/yamnet.tflite"
SHA = "4d8b4a53282dc83ef04e3e7dbc4fbc98082e34e44ed798e16c3a0cdd4c584faf"
assets = Path(__file__).resolve().parents[1] / "app/src/main/assets"
assets.mkdir(parents=True, exist_ok=True)
model = assets / "yamnet.tflite"
data = model.read_bytes() if model.exists() else urllib.request.urlopen(URL, timeout=90).read(10*1024*1024)
if hashlib.sha256(data).hexdigest() != SHA:
    raise SystemExit("YAMNet checksum mismatch; refusing unverified model")
with zipfile.ZipFile(io.BytesIO(data)) as z:
    name = next(n for n in z.namelist() if n.endswith("yamnet_label_list.txt"))
    labels = z.read(name).decode("utf-8-sig").splitlines()
assert len(labels) == 521 and labels[0].strip() == "Speech" and labels[420].strip() == "Explosion", "Unexpected YAMNet labels"
model.write_bytes(data)
(assets / "yamnet_label_list.txt").write_text("\n".join(labels)+"\n", encoding="utf-8")
print("Verified YAMNet model:", len(data), "bytes; labels:", len(labels))
