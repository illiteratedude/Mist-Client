"""Generate the four resolution-independent nine-slice textures at 4x GUI scale."""
import math
from pathlib import Path
import struct
import zlib

folder = Path(__file__).resolve().parents[1] / 'src/main/resources/assets/mist/textures/gui/sprites/glass'

def chunk(name, data):
    return struct.pack('>I', len(data)) + name + data + struct.pack('>I', zlib.crc32(name + data))

def generate(size, radius, rim):
    n = size * 4
    raw = bytearray()
    for y in range(n):
        raw.append(0)
        v = (y + .5) / 4
        for x in range(n):
            u = (x + .5) / 4
            dx = abs(u - size/2) - size/2 + radius
            dy = abs(v - size/2) - size/2 + radius
            depth = radius - math.hypot(max(0, dx), max(0, dy)) - min(0, max(dx, dy))
            alpha = min(1, max(0, depth * 4 + .5))
            if rim:
                light = (.25 + .58 * (1 - v/size)**2)
                alpha *= light * math.exp(-((depth - .46)/.51)**2) + .11 * math.exp(-max(0,depth)/2.1)
            raw.extend((255, 255, 255, round(255 * min(1, alpha))))
    path = folder / (('rim' if rim else 'body') + ('_large' if size == 64 else '') + '.png')
    header = struct.pack('>IIBBBBB', n, n, 8, 6, 0, 0, 0)
    path.write_bytes(bytes.fromhex('89504e470d0a1a0a') + chunk(b'IHDR', header)
                     + chunk(b'IDAT', zlib.compress(raw, 9)) + chunk(b'IEND', b''))

for rim in (True, False):
    generate(32, 6, rim)
    generate(64, 13, rim)
