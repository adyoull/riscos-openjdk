import struct
from PIL import Image, ImageDraw
MODE = 0x301680b5   # 32bpp, 90x90 dpi, 1bpp mask (as !OpenJDK's)
def sprite(name, im):
    im = im.convert('RGBA'); w, h = im.size
    img = b''.join(struct.pack('<I', (p[2] << 16) | (p[1] << 8) | p[0]) for p in im.getdata())
    mwords = (w + 31) // 32
    msk = bytearray()
    for y in range(h):
        row = bytearray(mwords * 4)
        for x in range(w):
            if im.getpixel((x, y))[3] >= 128: row[x >> 3] |= 1 << (x & 7)
        msk += row
    nm = name.encode().ljust(12, b'\0')
    hdr = struct.pack('<i', 44 + len(img) + len(msk)) + nm + struct.pack('<7i', w - 1, h - 1, 0, 31, 44, 44 + len(img), MODE)
    return hdr + img + bytes(msk)
def area(sprites):
    body = b''.join(sprites)
    return struct.pack('<3i', len(sprites), 16, 16 + len(body)) + body   # sprite file: no size word
def jar(s):
    im = Image.new('RGBA', (s, s), (0, 0, 0, 0)); d = ImageDraw.Draw(im); k = s / 34
    d.rounded_rectangle([5*k, 9*k, 29*k, 32*k], radius=5*k, fill=(150, 205, 235, 255), outline=(20, 60, 110, 255), width=max(1, int(2*k)))
    d.rectangle([8*k, 3*k, 26*k, 9*k], fill=(205, 140, 50, 255), outline=(90, 55, 15, 255), width=max(1, int(1.5*k)))
    d.line([10*k, 6*k, 24*k, 6*k], fill=(90, 55, 15, 255), width=max(1, int(k)))
    # a white "!" on the jar: it makes applications
    d.rectangle([15*k, 13*k, 19*k, 24*k], fill=(255, 255, 255, 255)); d.rectangle([15*k, 26*k, 19*k, 29*k], fill=(255, 255, 255, 255))
    return im
def app(s):
    im = Image.new('RGBA', (s, s), (0, 0, 0, 0)); d = ImageDraw.Draw(im); k = s / 34
    d.rounded_rectangle([2*k, 2*k, 31*k, 31*k], radius=4*k, fill=(225, 225, 225, 255), outline=(40, 40, 40, 255), width=max(1, int(1.5*k)))
    d.rectangle([2*k, 2*k, 31*k, 8*k], fill=(40, 90, 170, 255))
    d.text((7*k, 11*k), "{ }", fill=(40, 90, 170, 255)) if s < 30 else None
    if s >= 30:
        # braces drawn as lines: an original, generic "program" mark
        for x0, sg in ((9, 1), (25, -1)):
            pts = [(x0+3*sg, 12), (x0+1*sg, 13), (x0+1*sg, 18), (x0-1*sg, 20), (x0+1*sg, 22), (x0+1*sg, 27), (x0+3*sg, 28)]
            d.line([(px*k, py*k) for px, py in pts], fill=(40, 90, 170, 255), width=2)
    return im
open('RiscJARSprites', 'wb').write(area([sprite('!riscjar', jar(34)), sprite('sm!riscjar', jar(18))]))
open('AppSprites', 'wb').write(area([sprite('!app', app(34)), sprite('sm!app', app(18)), sprite('ic_app', app(34))]))
big = Image.new('RGBA', (34*8+40, 34*4), (200, 200, 200, 255))
big.paste(jar(34).resize((136, 136), 0), (0, 0), jar(34).resize((136, 136), 0)); big.paste(app(34).resize((136, 136), 0), (150, 0), app(34).resize((136, 136), 0))
big.save('preview.png')
print('ok')
