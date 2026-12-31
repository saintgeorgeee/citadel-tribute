"""Copy only stage data from a local Citadel 3D jar. Never run its code."""
import argparse
from pathlib import Path
from zipfile import ZipFile

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument("jar", type=Path)
parser.add_argument("--audio", action="store_true", help="also import your soundtrack")
args = parser.parse_args()
target = Path(__file__).resolve().parents[1] / "live/src/main/resources/stage"
names = ["map.bin", "show.zip"]
if args.audio:
    names.append("soundtrack.wav")
with ZipFile(args.jar) as source:
    for name in names:
        if (target / name).exists():
            parser.error(f"{name} already exists. Move it out of the stage directory first.")
        if source.getinfo("stage/" + name).file_size > 128 * 1024 * 1024:
            parser.error(f"Unexpected size for {name}")
    files = {name: source.read("stage/" + name) for name in names}
target.mkdir(exist_ok=True, parents=True)
for name, data in files.items():
    (target / name).write_bytes(data)
    print("Imported", name)
