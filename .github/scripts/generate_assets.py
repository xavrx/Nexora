import struct
import wave
import zlib

def png(path, width, height, pixels):
    raw = b"".join(b"\x00" + bytes(pixels[y * width * 3:(y + 1) * width * 3]) for y in range(height))
    def chunk(kind, data):
        return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data) & 0xffffffff)
    data = b"\x89PNG\r\n\x1a\n"
    data += chunk(b"IHDR", struct.pack(">2I5B", width, height, 8, 2, 0, 0, 0))
    data += chunk(b"IDAT", zlib.compress(raw, 9))
    data += chunk(b"IEND", b"")
    with open(path, "wb") as f:
        f.write(data)

def canvas(width, height, color):
    return list(color) * (width * height)

def rect(p, width, height, x0, y0, x1, y1, color):
    for y in range(max(0, y0), min(height, y1)):
        for x in range(max(0, x0), min(width, x1)):
            i = (y * width + x) * 3
            p[i:i+3] = color

font = {
    "N": ["10001","11001","10101","10011","10001","10001","10001"],
    "E": ["11111","10000","10000","11110","10000","10000","11111"],
    "X": ["10001","10001","01010","00100","01010","10001","10001"],
    "O": ["01110","10001","10001","10001","10001","10001","01110"],
    "R": ["11110","10001","10001","11110","10100","10010","10001"],
    "A": ["01110","10001","10001","11111","10001","10001","10001"],
}
def text(p, width, height, value, x, y, scale, color):
    for char in value:
        glyph = font.get(char)
        if glyph:
            for gy, row in enumerate(glyph):
                for gx, bit in enumerate(row):
                    if bit == "1":
                        rect(p, width, height, x + gx*scale, y + gy*scale,
                             x + (gx+1)*scale, y + (gy+1)*scale, color)
        x += 6 * scale

icon = canvas(48, 48, (12, 18, 38))
rect(icon, 48, 48, 3, 3, 45, 45, (42, 91, 168))
rect(icon, 48, 48, 5, 5, 43, 43, (17, 34, 70))
text(icon, 48, 48, "N", 17, 16, 3, (245, 250, 255))
png("icon.png", 48, 48, icon)

banner = canvas(256, 128, (9, 15, 34))
rect(banner, 256, 128, 2, 2, 254, 126, (50, 132, 220))
rect(banner, 256, 128, 5, 5, 251, 123, (9, 15, 34))
text(banner, 256, 128, "NEXORA", 38, 35, 5, (235, 245, 255))
png("banner.png", 256, 128, banner)

with wave.open("banner.wav", "wb") as wav:
    wav.setnchannels(1)
    wav.setsampwidth(2)
    wav.setframerate(22050)
    wav.writeframes(b"\x00\x00" * int(22050 * 1.5))
