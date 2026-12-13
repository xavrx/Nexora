from PIL import Image, ImageDraw
import wave

icon = Image.new("RGBA", (48, 48), (13, 18, 36, 255))
d = ImageDraw.Draw(icon)
d.rounded_rectangle((3, 3, 45, 45), radius=9, fill=(35, 75, 150, 255), outline=(100, 190, 255, 255), width=2)
d.text((12, 16), "N", fill=(255, 255, 255, 255))
icon.save("icon.png")

banner = Image.new("RGB", (256, 128), (9, 15, 34))
d = ImageDraw.Draw(banner)
d.rectangle((1, 1, 254, 126), outline=(65, 160, 255), width=3)
d.text((22, 42), "NEXORA", fill=(235, 245, 255))
d.text((22, 66), "EXPERIENCE PLATFORM", fill=(110, 190, 255))
banner.save("banner.png")

with wave.open("banner.wav", "wb") as wav:
    wav.setnchannels(1)
    wav.setsampwidth(2)
    wav.setframerate(22050)
    wav.writeframes(b"\x00\x00" * int(22050 * 1.5))
