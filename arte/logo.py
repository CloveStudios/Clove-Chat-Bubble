# Logo do Clove Chat Bubble: banner para o GitHub e ícone quadrado para a lista de mods.
# Uso: uv run --no-project --with pillow python arte/logo.py
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont, ImageFilter

AQUI = Path(__file__).parent
FONTE = 'C:/Windows/Fonts/seguibl.ttf'
ROSA, ROSA_ESC, CREME, ROXO = (255, 179, 217), (238, 111, 166), (255, 243, 249), (42, 11, 34)


def pixel(texto, tam, escala, topo, base, contorno):
    # Escreve pequeno e amplia sem suavizar: vira letra de pixel com degradê e contorno.
    f = ImageFont.truetype(FONTE, tam)
    w, h = f.getbbox(texto)[2] + 4, tam + 6
    m = Image.new('L', (w, h), 0)
    ImageDraw.Draw(m).text((2, 0), texto, font=f, fill=255)
    m = m.point(lambda v: 255 if v > 110 else 0)
    grad = Image.new('RGB', (w, h))
    d = ImageDraw.Draw(grad)
    for y in range(h):
        k = y / (h - 1)
        d.line([(0, y), (w, y)], fill=tuple(int(topo[i] + (base[i] - topo[i]) * k) for i in range(3)))
    out = Image.new('RGBA', (w, h), (0, 0, 0, 0))
    out.paste(Image.new('RGBA', (w, h), contorno + (255,)), (0, 0), m.filter(ImageFilter.MaxFilter(3)))
    out.paste(grad, (0, 0), m)
    return out.resize((w * escala, h * escala), Image.NEAREST)


def balao(w, h, px, cor, borda):
    # Balão de pixel com cantos cortados e rabinho, igual ao que o mod desenha no jogo.
    img = Image.new('RGBA', (w // px, h // px + 4), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    W, H = img.width, img.height - 4
    for c, ins in ((borda, 0), (cor, 1)):
        d.rectangle([ins + 1, ins, W - 2 - ins, H - 1 - ins], fill=c)
        d.rectangle([ins, ins + 1, W - 1 - ins, H - 2 - ins], fill=c)
    for k in range(4):
        d.rectangle([W // 4 - (4 - k), H - 1 + k, W // 4 + (4 - k), H - 1 + k], fill=borda)
        if k < 3: d.rectangle([W // 4 - (3 - k), H - 2 + k, W // 4 + (3 - k), H - 2 + k], fill=cor)
    return img.resize((img.width * px, img.height * px), Image.NEAREST)


def fundo(w, h):
    img = Image.new('RGB', (w, h), (23, 10, 36))
    d = ImageDraw.Draw(img)
    for y in range(h):
        k = y / h
        d.line([(0, y), (w, y)], fill=(int(23 + 38 * k), int(10 + 9 * k), int(36 + 30 * k)))
    # pétalas
    import random
    r = random.Random(7)
    for _ in range(w * h // 9000):
        x, y, s = r.randrange(w), r.randrange(h), r.choice((4, 6, 8))
        d.rectangle([x, y, x + s, y + s], fill=r.choice(((247, 163, 199), (238, 111, 166), (255, 214, 232))))
    return img


def banner():
    W, H = 1280, 460
    img = fundo(W, H).convert('RGBA')
    b = balao(1000, 330, 10, (45, 16, 42, 235), ROSA_ESC)
    img.alpha_composite(b, ((W - b.width) // 2, 30))
    t1 = pixel('CLOVE CHAT', 22, 5, CREME, ROSA, ROXO)
    t2 = pixel('BUBBLE', 22, 5, ROSA, ROSA_ESC, ROXO)
    img.alpha_composite(t1, ((W - t1.width) // 2, 55))
    img.alpha_composite(t2, ((W - t2.width) // 2, 55 + t1.height - 5))
    f = ImageFont.truetype('C:/Windows/Fonts/segoeuib.ttf', 24)
    s = "balões de fala animados para Minecraft · Clove's Studios"
    d = ImageDraw.Draw(img)
    tw = d.textlength(s, font=f)
    d.text(((W - tw) / 2 + 2, H - 48 + 2), s, font=f, fill=ROXO)
    d.text(((W - tw) / 2, H - 48), s, font=f, fill=CREME)
    img.convert('RGB').save(AQUI / 'logo.png')


def icone():
    S = 512
    img = fundo(S, S).convert('RGBA')
    b = balao(440, 330, 10, (45, 16, 42, 240), ROSA_ESC)
    img.alpha_composite(b, ((S - b.width) // 2, 60))
    t = pixel('CCB', 22, 9, CREME, ROSA, ROXO)
    img.alpha_composite(t, ((S - t.width) // 2, 105))
    img.convert('RGB').resize((256, 256), Image.LANCZOS).save(AQUI / 'icone.png')


banner()
icone()
print('ok')
