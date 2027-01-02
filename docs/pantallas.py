#!/usr/bin/env python3
"""Dibuja las imágenes de la portada con los colores, iconos y textos de la app. El mapa y los sitios son inventados.
Uso: docs/pantallas.py CHROME ROBOTO.ttf   (CHROME: ejecutable de Chrome o chrome-headless-shell)"""
import html, pathlib, re, subprocess, sys, tempfile
RAIZ = pathlib.Path(__file__).resolve().parent.parent
CHROME, FUENTE = sys.argv[1], pathlib.Path(sys.argv[2]).resolve()
IMG = RAIZ / 'docs/img'

def cadenas(d):
    s = (RAIZ / f'res/{d}/textos.xml').read_text()
    return {k: html.unescape(v).replace("\\'", "'") for k, v in re.findall(r'<string name="(\w+)">(.*?)</string>', s, re.S)}
APP = {'es': cadenas('values-es'), 'en': cadenas('values')}

def temas():
    s = (RAIZ / 'src/com/kiko/aparcado/Tema.java').read_text()
    n = 'texto texto2 fondo m1 m2 m3 cristal borde acento sobre i1 i2 i3'.split()
    css = lambda x: '#' + x[2:] + x[:2]
    return {c: dict(zip(n, map(css, re.findall(r'0x([0-9A-F]{8})L', r))))
            for c, r in re.findall(r'new Tema\("(\w+)", R\.string\.\w+, \w+, (.*?)\)', s, re.S)}
TEMAS = temas()

def ic(n, lado=20, color='#fff'):
    s = (RAIZ / f'res/drawable/ic_{n}.xml').read_text()
    v = re.search(r'viewportWidth="([\d.]+)"', s)[1]
    p = ''
    for a in re.findall(r'<path(.*?)/>', s, re.S):
        g = lambda k: (re.search(rf'android:{k}="([^"]+)"', a) or [None, None])[1]
        p += f'<path d="{g("pathData")}" fill="{color if g("fillColor") else "none"}"' + (
            f' stroke="{color}" stroke-width="{g("strokeWidth")}" stroke-linecap="round" stroke-linejoin="round"' if g('strokeColor') else '') + '/>'
    return f'<svg width="{lado}" height="{lado}" viewBox="0 0 {v} {v}">{p}</svg>'

def fondo(t):
    m = lambda c, x, y, r: f'radial-gradient(circle {r}px at {x}% {y}%,{c[:7]},{c[:7]}99 45%,{c[:7]}00)'
    return f'background:{m(t["m1"],95,6,314)},{m(t["m2"],0,45,294)},{m(t["m3"],100,92,314)},{t["fondo"][:7]}'

LOGO = lambda l: f'<div style="width:{l}px;height:{l}px;border-radius:{l*.27}px;background:#1565C0;display:grid;place-items:center;flex:none">{ic("coche",l*.6)}</div>'

MAPA = '''<svg viewBox="0 0 360 230" preserveAspectRatio="xMidYMid slice" width="100%" height="100%"><rect width="360" height="230" fill="#ece7e1"/>
<path d="M232-10h140v78H252z" fill="#c5e3b4"/><path d="M-10 172h92l22 70H-10z" fill="#b5d9ea"/>
<g fill="#ded5cb" stroke="#cfc4b8"><path d="M18 18h60v40H18zM96 14h50v46H96zM16 92h58v46H16zM98 92h46v44H98zM180 96h54v38h-54zM254 98h70v36h-70zM182 170h46v40h-46zM250 168h42v44h-42zM310 168h40v40h-40zM120 170h40v40h-40zM172 14h40v44h-40z"/></g>
<g fill="none" stroke="#fff" stroke-width="13"><path d="M-10 76H370M-10 153H370M86-10V240M160-10V240M242-10V240"/><path d="M-10 214L370 40" stroke="#fbe3a4" stroke-width="15"/></g>
<path d="M200 150v-30M200 150h-34" stroke="none"/></svg>'''

GARAJE = '''<svg viewBox="0 0 360 480" preserveAspectRatio="xMidYMid slice" width="100%" height="100%"><defs><linearGradient id="s" x2="0" y2="1"><stop stop-color="#3d434d"/><stop offset="1" stop-color="#6b727d"/></linearGradient><radialGradient id="l"><stop stop-color="#fff6d8" stop-opacity=".8"/><stop offset="1" stop-color="#fff6d8" stop-opacity="0"/></radialGradient></defs>
<rect width="360" height="480" fill="#2a2e35"/><path d="M0 0h360L250 175H110z" fill="#343a43"/><path d="M0 0l110 175v90L0 480z" fill="#4a515c"/><path d="M360 0L250 175v90l110 215z" fill="#454b56"/><path d="M110 175h140v90H110z" fill="#59606c"/><path d="M0 480l110-215h140l110 215z" fill="url(#s)"/>
<path d="M150 40h60l-8 14h-44zM162 100h36l-5 9h-26z" fill="#fff6d8"/><ellipse cx="180" cy="80" rx="150" ry="95" fill="url(#l)"/>
<path d="M118 265L20 480M180 265v215M242 265l98 215" stroke="#f4f4f4" stroke-width="5" opacity=".85"/>
<path d="M126 238q3-20 14-21h30q11 1 14 21v24h-58z" fill="#c43b8e"/><path d="M137 222h36l5 14h-46z" fill="#27303c"/><path d="M130 243h9M171 243h9" stroke="#ffe9a8" stroke-width="5"/>
<path d="M262 60h72v340h-72z" fill="#d9dce1"/><path d="M262 150h72v112h-72z" fill="#0b8799"/><text x="298" y="225" font-size="50" font-weight="800" text-anchor="middle" fill="#fff">−2</text><path d="M262 372h72v28h-72z" fill="#f2c230"/>
<text x="96" y="432" font-size="62" font-weight="800" text-anchor="middle" fill="#fff" transform="translate(96 432) scale(1 .62) translate(-96 -432)">45</text></svg>'''

def barra(c='#fff'): return f'<div class="barra" style="color:{c}"><span>18:44</span><span>5G&nbsp; 82%</span></div>'
def boton(t, i, texto, fuerte=False):
    c = t['sobre'] if fuerte else t['texto']
    return f'<div class="b" style="color:{c};background:{t["acento"] if fuerte else t["cristal"]};border:1px solid {"transparent" if fuerte else t["borde"]}">{ic(i,19,c)}<span>{texto}</span></div>'
def cab(t, i, color, titulo, det, extra=''):
    return f'<div class="cab"><div class="ico" style="background:{color}">{ic(i,24)}</div><div style="flex:1"><b>{titulo}</b><small style="color:{t["texto2"]}">{det}</small></div>{extra}</div>'
def panel(t, c): return f'<div class="panel" style="background:{t["cristal"]};border:1px solid {t["borde"]}">{c}</div>'

def principal(L, tema='aurora', foto=True):
    a, t = APP[L], TEMAS[tema]
    comp = f'<div class="red" style="background:{t["cristal"]};border:1px solid {t["borde"]}">{ic("compartir",21,t["texto"])}</div>'
    pr = lambda n: a['precision'].replace('%1$d', str(n))
    nota = a['nota_ejemplo'].rstrip('…')
    otra = {'es': 'Junto a la panadería', 'en': 'Next to the bakery'}[L]
    s = f'<div class="p" style="{fondo(t)};color:{t["texto"]}">{barra(t["texto"])}<div class="tit"><div><h1>Aparcado</h1><small style="color:{t["texto2"]}">{ {"es":"Mi coche","en":"My car"}[L] }</small></div><div class="red" style="background:{t["cristal"]};border:1px solid {t["borde"]}">{ic("ajustes",21,t["texto"])}</div></div>'
    s += panel(t, cab(t, 'auto', t['i1'], a['hoy_ejemplo'], a['aqui'] + '<br>' + pr(6), comp) + f'<p>{nota}</p>'
        + (f'<div class="foto">{GARAJE}</div>' if foto else '')
        + f'<div class="f">{boton(t,"ruta",a["como_llegar"],True)}{boton(t,"mapa",a["mapa"])}</div><div class="f">{boton(t,"nota",a["nota"])}{boton(t,"foto",a["foto"])}</div>')
    s += f'<div class="f" style="margin-top:12px">{boton(t,"guardar",a["guardar_ahora"])}</div><h2>{a["historial"]}</h2>'
    s += panel(t, cab(t, 'lugar', t['i1'], a['ayer'].replace('%1$s', '9:10'), otra)) + panel(t, cab(t, 'lugar', t['i1'], a['ayer'].replace('%1$s', '8:02'), pr(9))) + panel(t, cab(t, 'lugar', t['i1'], a['ayer'].replace('%1$s', '7:40'), pr(5)))
    return s + '</div>'

PAPEL = 'background:radial-gradient(circle at 80% 12%,#7650f5,transparent 55%),radial-gradient(circle at 5% 60%,#0b8799,transparent 55%),radial-gradient(circle at 95% 95%,#c43b8e,transparent 50%),#17133a'
def pregunta(L):
    a = APP[L]
    d = f'{a["hoy_ejemplo"]} · {a["precision"].replace("%1$d","6")}'
    dia = {'es': 'mar, 14 de abril', 'en': 'Tue, April 14'}[L]
    n = f'<div class="noti"><div class="nc">{LOGO(24)}<span>Aparcado · {({"es":"ahora","en":"now"})[L]}</span></div><b>{a["pregunta"]}</b><small>{d}</small><div class="na"><i>{a["guardar"]}</i><i>{a["descartar"]}</i><i>{a["ver_mapa"]}</i></div></div>'
    return f'<div class="p" style="{PAPEL}">{barra()}<div class="reloj">18:44</div><div class="dia">{dia}</div>{n}</div>'

def wmapa(L):
    a = APP[L]
    q = lambda i: f'<div class="wq">{ic(i,18)}</div>'
    return f'<div class="wm">{MAPA}<div class="pin">{ic("auto",22)}</div><div class="wz">{ic("menos",18)}{ic("mas",18)}{ic("yo",18)}</div><div class="yo"></div><div class="wb"><div><b>{a["hoy_ejemplo"]}</b><small>{a["yo_metros"].replace("%1$d","120")}</small></div><div class="wq">{ic("guardar",18)}</div><div class="wq" style="background:#fff">{ic("ruta",18,"#2a1f6b")}</div></div></div>'
def widgets(L):
    a, t = APP[L], TEMAS['aurora']
    datos = f'<div class="wd">{cab(t,"auto",t["i1"],a["hoy_ejemplo"],a["nota_ejemplo"].rstrip("…"))}<div class="f">{boton(t,"ruta",a["como_llegar"],True)}{boton(t,"guardar",a["guardar_ahora"])}</div></div>'
    apps = ''.join(f'<i style="background:{c}"></i>' for c in ('#ffffff30', '#ffffff40', '#ffffff30', '#ffffff40'))
    return f'<div class="p" style="{PAPEL}">{barra()}<div style="height:26px"></div>{wmapa(L)}<div style="height:18px"></div>{datos}<div class="apps">{apps}</div></div>'

def camara(L):
    a = APP[L]
    r = lambda i, on=False: f'<div class="cr">{ic(i,24)}</div>'
    return f'<div class="p" style="background:#000;padding:0">{barra()}<div class="vis">{GARAJE}<div class="osc"></div><span>{a["flash_saltara"]}</span></div><div class="cm">{r("galeria")}<div class="disp"></div>{r("flash_auto")}</div></div>'

CSS = f'''@font-face{{font-family:R;src:url({FUENTE.as_uri()});font-weight:100 900}}*{{box-sizing:border-box;margin:0}}body{{font-family:R;background:transparent;-webkit-font-smoothing:antialiased}}svg{{display:block;flex:none}}
.movil{{width:412px;height:870px;border-radius:58px;background:#07060f;padding:10px;box-shadow:0 0 0 2px #ffffff2e,0 40px 80px #0009;flex:none}}
.p{{width:392px;height:850px;border-radius:48px;overflow:hidden;padding:0 16px;position:relative;font-size:16px;color:#fff;text-align:left}}
.barra{{display:flex;justify-content:space-between;font-size:14px;font-weight:600;padding:16px 14px 10px}}.p>.barra{{position:relative;z-index:2}}
.tit{{display:flex;justify-content:space-between;align-items:center;padding:10px 4px 0}}h1{{font-size:30px;line-height:1.15}}h2{{font-size:17px;margin:20px 4px 0}}
small{{display:block;font-size:13.5px;line-height:1.35;margin-top:2px}}.red{{width:46px;height:46px;border-radius:17px;display:grid;place-items:center;flex:none}}
.panel{{border-radius:26px;padding:14px 16px;margin-top:12px}}.cab{{display:flex;gap:12px;align-items:center}}.cab b{{font-size:17px}}.ico{{width:44px;height:44px;border-radius:15px;display:grid;place-items:center;flex:none}}
.panel p{{font-size:16px;margin-top:12px}}.foto{{height:150px;border-radius:20px;overflow:hidden;margin-top:12px}}.foto svg{{margin-top:-60px;height:330px}}.f{{display:flex;gap:8px;margin-top:10px}}
.b{{flex:1;min-height:50px;border-radius:19px;display:flex;gap:8px;align-items:center;justify-content:center;font-size:14.5px;font-weight:500;white-space:nowrap}}
.reloj{{font-size:92px;font-weight:300;text-align:center;margin-top:84px;letter-spacing:-3px}}.dia{{text-align:center;font-size:18px;margin-bottom:56px}}
.noti{{background:#262338f2;border-radius:28px;padding:18px;box-shadow:0 14px 40px #0006}}.noti b{{font-size:18px;display:block;margin-top:12px}}.noti small{{color:#d6d4e6;font-size:14px;margin-top:4px}}.nc{{display:flex;gap:9px;align-items:center;font-size:13px;color:#d6d4e6}}.na{{display:flex;gap:22px;margin-top:18px}}.na i{{font-style:normal;font-weight:600;font-size:15px;color:#c9bcff}}
.wm{{height:236px;border-radius:28px;overflow:hidden;position:relative;box-shadow:0 12px 34px #0005}}.pin{{position:absolute;left:50%;top:42%;transform:translate(-50%,-50%);width:46px;height:46px;border-radius:50%;background:#7650f5;border:3px solid #fff;display:grid;place-items:center;box-shadow:0 0 0 10px #7650f540}}
.yo{{position:absolute;left:73%;top:35%;width:20px;height:20px;border-radius:50%;background:#1a73e8;border:3px solid #fff;box-shadow:0 0 0 9px #1a73e833}}.wz{{position:absolute;left:12px;top:12px;background:#17133ae6;border-radius:16px;display:flex;gap:16px;padding:10px 13px}}.wb{{position:absolute;left:10px;right:10px;bottom:10px;background:#17133af0;border-radius:20px;padding:9px 10px 9px 16px;display:flex;gap:8px;align-items:center}}.wb>div:first-child{{flex:1}}.wq{{width:40px;height:40px;border-radius:14px;background:#ffffff2e;display:grid;place-items:center}}
.wd{{background:#17133ae6;border-radius:28px;padding:16px;box-shadow:0 12px 34px #0005}}.apps{{position:absolute;bottom:40px;left:26px;right:26px;display:flex;justify-content:space-between}}.apps i{{width:58px;height:58px;border-radius:50%}}
.vis{{height:523px;margin-top:48px;position:relative;overflow:hidden}}.osc{{position:absolute;inset:0;background:#05060a80}}.vis span{{position:absolute;bottom:14px;left:50%;transform:translateX(-50%);background:#000a;border-radius:16px;padding:7px 14px;font-size:14px;white-space:nowrap}}.cm{{display:flex;justify-content:center;align-items:center;gap:44px;margin-top:56px}}.cr{{width:56px;height:56px;border-radius:50%;background:#fff3;display:grid;place-items:center}}.disp{{width:80px;height:80px;border-radius:50%;background:#fff;border:6px solid #8a8a8a}}
.cartel{{width:640px;height:1180px;border-radius:44px;overflow:hidden;color:#fff;text-align:center;padding:62px 36px 0;display:flex;flex-direction:column;align-items:center}}.cartel h3{{font-size:50px;line-height:1.08;letter-spacing:-1px;font-weight:800}}.cartel h4{{font-size:25px;font-weight:400;line-height:1.35;margin:16px 0 40px;color:#e8e7fa}}
.hero{{width:1600px;height:800px;border-radius:44px;overflow:hidden;position:relative;color:#fff;{PAPEL}}}.hero .t{{position:absolute;left:96px;top:0;bottom:0;width:760px;display:flex;flex-direction:column;justify-content:center}}.hero .t h1{{font-size:104px;letter-spacing:-3px;margin:30px 0 14px;font-weight:800}}.hero .t p{{font-size:41px;line-height:1.28;color:#f0effc}}.chips{{display:flex;gap:14px;margin-top:40px}}.chips span{{font-size:23px;border:1px solid #ffffff50;background:#ffffff1f;border-radius:18px;padding:12px 20px;white-space:nowrap}}
.tm{{display:flex;gap:34px;padding:56px;border-radius:60px;background:#17133a}}.tm>div{{text-align:center;font:600 38px R;color:#fff}}.tm .movil{{margin-bottom:28px}}'''

def movil(x, z=1, extra=''): return f'<div class="movil" style="zoom:{z};{extra}">{x}</div>'
def disparo(nombre, cuerpo, w, h, escala=1):
    with tempfile.TemporaryDirectory() as d:
        f = pathlib.Path(d) / 'a.html'
        f.write_text(f'<!doctype html><meta charset=utf-8><style>{CSS}</style>{cuerpo}')
        subprocess.run([CHROME, '--headless', '--no-sandbox', '--hide-scrollbars', '--allow-file-access-from-files', '--default-background-color=00000000',
                        f'--force-device-scale-factor={escala}', f'--window-size={w},{h}', '--virtual-time-budget=2000', f'--screenshot={d}/a.png', f.as_uri()],
                       check=True, capture_output=True)
        subprocess.run(['ffmpeg', '-v', 'error', '-y', '-i', f'{d}/a.png', '-c:v', 'libwebp', '-quality', '88', str(IMG / f'{nombre}.webp')], check=True)

T = {'es': dict(lema='Aparca y olvídate.<br>Tu móvil recuerda dónde está el coche.', chips=['Sin cuentas', 'Sin anuncios', '0,1 MB'],
        c=[('Te pregunta solo', 'Al dejar el coche, sin abrir nada.'), ('Planta, plaza y foto', 'Para no dar vueltas por el parking.'),
           ('En tu pantalla de inicio', 'Con mapa o con los datos.'), ('Ve en la oscuridad', 'Flash automático y luz fija para garajes.')]),
     'en': dict(lema='Park and forget it.<br>Your phone remembers where the car is.', chips=['No account', 'No ads', '0.1 MB'],
        c=[('It asks by itself', 'When you leave the car. Nothing to open.'), ('Level, space and photo', 'No more wandering around the car park.'),
           ('On your home screen', 'As a map or as details.'), ('Sees in the dark', 'Auto flash and a steady light for garages.')])}
if __name__ == '__main__':
    IMG.mkdir(exist_ok=True)
    for L in ('es', 'en'):
        t = T[L]
        disparo(f'portada-{L}', f'<div class="hero"><div class="t">{LOGO(104)}<h1>Aparcado</h1><p>{t["lema"]}</p><div class="chips">{"".join(f"<span>{c}</span>" for c in t["chips"])}</div></div>'
                f'<div style="position:absolute;left:890px;top:120px;transform:rotate(-5deg)">{movil(pregunta(L),.86)}</div><div style="position:absolute;left:1200px;top:50px;transform:rotate(4deg)">{movil(principal(L),.86)}</div></div>', 1600, 800)
        for i, (p, (a, b)) in enumerate(zip((pregunta, principal, widgets, camara), t['c']), 1):
            disparo(f'{i}-{L}', f'<div class="cartel" style="{PAPEL}"><h3>{a}</h3><h4>{b}</h4>{movil(p(L),1.12)}</div>', 640, 1180)
        disparo(f'temas-{L}', '<div class="tm">' + ''.join(f'<div>{movil(principal(L,k))}{APP[L]["tema_"+k]}</div>' for k in TEMAS) + '</div>', 412*5+34*4+112, 1060, .75)
