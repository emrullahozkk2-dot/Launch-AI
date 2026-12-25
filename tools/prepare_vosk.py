"""Extract and verify each immutable upstream model file before APK assembly."""
from pathlib import Path
from hashlib import sha256
from zipfile import ZipFile
import sys
archive=Path(sys.argv[1])
assert sha256(archive.read_bytes()).hexdigest()=="8c8d07cec1bce31add14967c16891c84152cdf76d391e33c08278119b9ea96e5"
assets=Path("app/src/main/assets/vosk")
manifest=assets/"model-manifest.txt"
assert sha256(manifest.read_bytes().replace(b'\r\n', b'\n')).hexdigest()=="d046faea55f00ef245e4e124eb8fcfe9d1203b55f796e0fc9d4216ced1059550"
with ZipFile(archive) as z:
    for line in manifest.read_text().splitlines():
        digest, size, name=line.split(" ",2)
        data=z.read("vosk-model-small-tr-0.3/"+name)
        assert len(data)==int(size) and sha256(data).hexdigest()==digest, name
        dest=assets/"model-tr"/name
        dest.parent.mkdir(parents=True,exist_ok=True)
        dest.write_bytes(data)
print("Verified and prepared all 13 original Turkish model files.")

