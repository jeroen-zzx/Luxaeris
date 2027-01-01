#!/usr/bin/env python3
"""Makes the icon pack.

  icons.py glyphs OUT.txt      the lines of every icon, in app/src/main/assets/glyphs.txt
  icons.py add SOME.zip        the same as pack, but keeps the pictures that are there
  icons.py pack RENDERED.zip   puts the rendered pictures in the app and writes which app gets which

The pictures are drawn by the debug app (RenderIcons.kt, Glyphs.kt) with the same programs as the apps use. See README.md.
"""
import io, math, re, sys, zipfile
import xml.etree.ElementTree as ET
from pathlib import Path

import signs

ROOT = Path(__file__).resolve().parent.parent
SOURCE = ROOT / "third_party/lawnicons/bron.zip"
RES = ROOT / "app/src/main/res"
NAME = re.compile(r"[a-z0-9_]+")
COUNT = dict(M=2, L=2, H=1, V=1, C=6, S=4, Q=4, T=2, A=7, Z=0)
NUMBER = re.compile(r"[\s,]*([+-]?(?:\d+\.?\d*|\.\d+)(?:[eE][+-]?\d+)?)")
FLAG = re.compile(r"[\s,]*([01])")

# Drawn for this pack, in the same 192 units.
OWN = {
    "own_salustua": ["M22 98H64L83 50 109 140 128 98H170"],
    "own_fotoslide": ["M80 74H158A12 12 0 0 1 170 86V146A12 12 0 0 1 158 158H80A12 12 0 0 1 68 146V86A12 12 0 0 1 80 74Z",
                      "M124 62V50H22V130H44", "M70 146L98 112 118 134 130 122 166 152", "M138 98A6 6 0 1 0 150 98A6 6 0 1 0 138 98Z"],
    "own_libratua": ["M96 36V156", "M64 156H128", "M36 52H156", "M49 54L24 112H74L49 54", "M143 54L118 112H168L143 54"],
    "own_miraeris": ["M34 156V40L96 100L158 40V156", "M96 100V124", "M80 140A16 16 0 1 0 112 140A16 16 0 1 0 80 140Z"],
    "own_lectaeris": ["M96 54L22 34V142L96 162L170 142V34Z", "M96 54V162"],
    "own_luxaeris": ["M40 22C40 90 152 102 152 170", "M72 22C78 72 170 92 170 146"],
    "own_calendar": ["M42 38H150A16 16 0 0 1 166 54V150A16 16 0 0 1 150 166H42A16 16 0 0 1 26 150V54A16 16 0 0 1 42 38Z",
                     "M26 78H166", "M62 22V52", "M130 22V52", "M96 100V142", "M75 121H117"],
    # Symbols of our own for apps that Lawnicons does not have, not their logos.
    "own_50five": ["M88 46H42V88H64A29 29 0 0 1 64 146H34", "M134 46A28 28 0 0 1 162 74V118A28 28 0 0 1 106 118V74A28 28 0 0 1 134 46Z"],
    "own_epassi": ["M34 96H158A62 62 0 1 0 138 142"],
    "own_fixi": ["M96 172L52 112A56 56 0 1 1 140 112Z", "M96 50V84", "M96 105V106"],
    "own_ggd": ["M26 58H166V158H26Z", "M70 58V34H122V58", "M96 84V132", "M72 108H120"],
    "own_golf": ["M70 166V26L138 56L70 86", "M34 166H158"],
    "own_gotogate": ["M24 48H168V144H24Z", "M126 48V144", "M46 96H98", "M78 74L100 96L78 118"],
    "own_healthtrain": ["M96 164L34 102A38 38 0 0 1 96 52A38 38 0 0 1 158 102Z", "M54 104H78L90 80L104 124L113 104H138"],
    "own_ibood": ["M46 26H146L166 56V168H26V56Z", "M26 56H166", "M66 84A30 30 0 0 0 126 84"],
    "own_indigo_neo": ["M28 28H164V164H28Z", "M76 134V58H102A23 23 0 0 1 102 104H76"],
    "own_rova": ["M30 52H162", "M74 52V28H118V52", "M44 52L54 168H138L148 52", "M82 82V138", "M110 82V138"],
    "own_mijn_zorg": ["M70 26H122V70H166V122H122V166H70V122H26V70H70Z"],
    "own_multitankcard": ["M34 166V30H110V166", "M22 166H122", "M54 54H90V84H54Z", "M110 92H132V132A13 13 0 0 0 158 132V70L134 46"],
    "own_mywhoosh": ["M22 122A28 28 0 1 0 78 122A28 28 0 1 0 22 122Z", "M114 122A28 28 0 1 0 170 122A28 28 0 1 0 114 122Z", "M50 122L74 72H124L142 122", "M74 72L96 122L124 72", "M50 122H96", "M62 54H86", "M124 72L118 46H140"],
    "own_nextenergy": ["M108 22L42 106H92L84 170L150 86H100Z"],
    "own_nmbrs": ["M76 26L60 166", "M132 26L116 166", "M34 70H164", "M28 122H158"],
    "own_ohra": ["M24 100A72 72 0 0 1 168 100Z", "M96 100V148A14 14 0 0 0 124 148"],
    "own_ouderapp": ["M41 50A22 22 0 1 0 85 50A22 22 0 1 0 41 50Z", "M28 166V94H98V166", "M125 92A16 16 0 1 0 157 92A16 16 0 1 0 125 92Z", "M118 166V126H164V166"],
    "own_pathe": ["M26 78H166V164H26Z", "M26 74L20 44L156 22L162 52Z", "M62 37L76 66", "M106 30L120 59"],
    "own_pokeraid": ["M22 96A74 74 0 1 0 170 96A74 74 0 1 0 22 96Z", "M22 96H72", "M120 96H170", "M72 96A24 24 0 1 0 120 96A24 24 0 1 0 72 96Z"],
    "own_quatt": ["M22 44H170V148H22Z", "M50 96A32 32 0 1 0 114 96A32 32 0 1 0 50 96Z", "M82 64V128", "M50 96H114", "M142 72V120", "M48 148V164", "M144 148V164"],
    "own_rainsignal": ["M56 112A34 34 0 0 1 60 44A46 46 0 0 1 146 58A28 28 0 0 1 142 112Z", "M66 134L56 162", "M102 134L92 162", "M138 134L128 162"],
    "own_runescape": ["M132 28H164V60L88 136L56 104Z", "M40 104L88 152", "M62 130L30 162"],
    "own_schiphol": ["M96 22L108 40V78L168 112V128L108 112V144L126 158V170L96 162L66 170V158L84 144V112L24 128V112L84 78V40Z"],
    "own_supernds": ["M34 24H158V92H34Z", "M34 92V168H158V92", "M60 46H132V70H60Z", "M76 114H116V146H76Z", "M54 130V131", "M138 130V131"],
    "own_ubigi": ["M44 22H118L148 52V170H44Z", "M68 88H124V144H68Z", "M96 88V144", "M68 116H124"],
    "own_vomar": ["M22 34H48L68 122H146L166 62H56", "M68 152A10 10 0 1 0 88 152A10 10 0 1 0 68 152Z", "M126 152A10 10 0 1 0 146 152A10 10 0 1 0 126 152Z"],
    "own_vue": ["M24 52H168V82A14 14 0 0 0 168 110V140H24V110A14 14 0 0 0 24 82Z", "M82 74L118 96L82 118Z"],
    "own_vueling": ["M26 42L78 156L130 42", "M142 146A12 12 0 1 0 166 146A12 12 0 1 0 142 146Z"],
    "own_woox": ["M26 90L96 26L166 90V166H26Z", "M62 108A48 48 0 0 1 130 108", "M78 128A26 26 0 0 1 114 128", "M96 147V148"],
    "own_ziggo": ["M22 38H170V134H22Z", "M62 164H130", "M80 62L118 86L80 110Z"],
}
OWN_APPS = [
    ("io.github.jeroenzzx.salustua", "own_salustua"), ("io.github.jeroenzzx.fotoslide", "own_fotoslide"),
    ("io.github.jeroenzzx.luxaeris", "own_luxaeris"), ("io.github.jeroenzzx.libratua", "own_libratua"),
    ("io.github.jeroenzzx.miraeris", "own_miraeris"), ("io.github.jeroenzzx.lectaeris", "own_lectaeris"),
]

MORE_APPS = dict(line.split() for line in """
com.plugz.app50five/com.plugz.app50five.MainActivity 50five
us.yourcamp.app/us.yourcamp.app.MainActivity epassi
com.decos.fixi2.citizen/com.decos.fixi2.citizen.MainActivity fixi
nl.ggdreisvaccinaties.ggdreistmee/activities.MainActivity ggd
com.ngf.mijngolf/com.ngf.mijngolf.MainActivity golf
com.etraveli.android/com.etraveli.android.NavigationActivity gotogate
nl.healthtrain.ht.prod/crc640636d4a1074e32bb.MainActivity healthtrain
com.ibood.app/com.ibood.app.MainActivity ibood
com.opngo.live/com.opngo.activity.LauncherActivity indigo_neo
io.fstr.rova/io.fstr.rova.MainActivity rova
nl.ditzo.android.mijnditzo/nl.mijnverzekering.flutter_integration.FlutterBridgeActivity mijn_zorg
com.outsystemsenterprise.mtc.MultiTankcard/com.outsystemsenterprise.mtc.MultiTankcard.MainActivity multitankcard
com.mywhoosh.whooshgame/com.epicgames.unreal.SplashActivity mywhoosh
com.nextenergy.mobile/com.nextenergy.mobile.MainActivity nextenergy
com.nmbrsmobile.nmbrsess/crc64bdb9c38958c20c7c.MainActivity nmbrs
nl.ohra.android/nl.ohra.android.ui.root.RootActivity ohra
nl.ouderportaal.ouderapp/nl.ouderportaal.ouderapp.MainActivity ouderapp
net.sharewire.Pathe2/com.cinemaspathegaumont.cgp.ui.activity.SplashActivity pathe
me.pokeraid/me.pokelounge.main.MainActivity pokeraid
io.quatt.mobile.android/io.quatt.MainActivity quatt
eu.rainsignal.app/eu.rainsignal.rainsignal.MainActivity rainsignal
com.jagex.runescape.android/com.jagex.android.MainActivity runescape
org.schiphol/org.schiphol.MainActivity schiphol
com.supernds.pro/com.opendoorstudios.ds4droid.RequestPermissions supernds
com.transatel.selfcare.ubigi/com.transatel.selfcare.ubigi.MainActivity ubigi
com.nakko.vomar/com.nakko.vomar.init.SplashActivity vomar
nl.widgets.jt/com.vue.MainActivity vue
com.mo2o.vueling/com.vueling.presentation.activities.HelloImageActivity vueling
com.wooxhome.smart/com.smart.ThingSplashActivity woox
com.lgi.ziggotv/com.libertyglobal.horizonx.MainActivity ziggo
""".strip().splitlines())


def path(data):
    """The same path with one space between everything, since minified arcs trip up Android."""
    out, at, command = [], 0, None
    while at < len(data):
        while at < len(data) and data[at] in " ,\n\t\r":
            at += 1
        if at >= len(data):
            break
        if data[at].isalpha():
            command = data[at]
            at += 1
            if command in "Zz":
                out.append("Z")
                continue
        elif command in "Zz":
            raise ValueError("number after Z")
        out.append(command)
        for n in range(COUNT[command.upper()]):
            found = (FLAG if command in "Aa" and n in (3, 4) else NUMBER).match(data, at)
            if not found:
                raise ValueError(f"bad path at {at}: {data[at:at + 20]!r}")
            out.append(found[1])
            at = found.end()
        # More pairs after a move are lines.
        command = {"M": "L", "m": "l"}.get(command, command)
    return " ".join(out)


def cubics(p0, rx, ry, tilt, large, sweep, p1):
    """An arc as curves of at most a quarter turn each."""
    if p0 == p1:
        return []
    if not rx or not ry:
        return [(p0, p1)]
    rx, ry, f = abs(rx), abs(ry), math.radians(tilt)
    c, s = math.cos(f), math.sin(f)
    dx, dy = (p0[0] - p1[0]) / 2, (p0[1] - p1[1]) / 2
    x, y = c * dx + s * dy, c * dy - s * dx
    big = (x / rx) ** 2 + (y / ry) ** 2
    if big > 1:
        rx, ry = rx * math.sqrt(big), ry * math.sqrt(big)
    k = max(0, (rx * ry) ** 2 - (rx * y) ** 2 - (ry * x) ** 2) / ((rx * y) ** 2 + (ry * x) ** 2)
    k = math.sqrt(k) * (-1 if large == sweep else 1)
    u, v = k * rx * y / ry, -k * ry * x / rx
    mx, my = c * u - s * v + (p0[0] + p1[0]) / 2, s * u + c * v + (p0[1] + p1[1]) / 2
    a = math.atan2((y - v) / ry, (x - u) / rx)
    d = math.atan2((-y - v) / ry, (-x - u) / rx) - a
    d += 2 * math.pi if sweep and d < 0 else -2 * math.pi if not sweep and d > 0 else 0
    n = max(1, math.ceil(abs(d) / (math.pi / 2) - 0.01))
    h = 4 / 3 * math.tan(d / n / 4)
    at = lambda e, g: (mx + c * rx * e - s * ry * g, my + s * rx * e + c * ry * g)
    out = []
    for i in range(n):
        b, e = a + d * i / n, a + d * (i + 1) / n
        out.append((at(math.cos(b), math.sin(b)), at(math.cos(b) - h * math.sin(b), math.sin(b) + h * math.cos(b)),
                    at(math.cos(e) + h * math.sin(e), math.sin(e) - h * math.cos(e)), at(math.cos(e), math.sin(e))))
    out[0], out[-1] = (p0,) + out[0][1:], out[-1][:3] + (p1,)
    return out


def outlines(data):
    """The parts of a path, each as (closed, segments). A segment is two points for a line and four for a curve."""
    words, at = data.split(), 0
    parts, now, start, segments, before = [], (0.0, 0.0), (0.0, 0.0), [], None

    def end(closed):
        nonlocal segments
        if closed and math.dist(now, start) > 0.01:
            segments.append((now, start))
        if segments:
            parts.append((closed, segments))
        segments = []

    while at < len(words):
        kind = words[at]
        v = [float(x) for x in words[at + 1:at + 1 + COUNT[kind.upper()]]]
        at += 1 + len(v)
        up = kind.upper()
        ox, oy = now if kind.islower() else (0.0, 0.0)
        pairs = [(v[i] + ox, v[i + 1] + oy) for i in range(0, len(v) - 1, 2)] if up in "MLCSQT" else []
        old = now
        if up == "M":
            end(False)
            now = start = pairs[0]
        elif up == "Z":
            end(True)
            now = start
        elif up in "LHV":
            now = pairs[0] if up == "L" else (v[0] + ox, now[1]) if up == "H" else (now[0], v[0] + oy)
            segments.append((old, now))
        elif up == "A":
            now = (v[5] + ox, v[6] + oy)
            segments += cubics(old, v[0], v[1], v[2], int(v[3]), int(v[4]), now)
        else:
            mirror = (2 * old[0] - before[1][0], 2 * old[1] - before[1][1]) if before and before[0] == ("C" if up == "S" else "Q") else old
            if up in "CS":
                one, two, now = pairs if up == "C" else [mirror] + pairs
                before_next = ("C", two)
            else:
                q, now = pairs if up == "Q" else [mirror] + pairs
                one = tuple(old[i] + 2 / 3 * (q[i] - old[i]) for i in (0, 1))
                two = tuple(now[i] + 2 / 3 * (q[i] - now[i]) for i in (0, 1))
                before_next = ("Q", q)
            segments.append((old, one, two, now))
            before = before_next
            continue
        before = None
    end(False)
    return parts


def way(a, b):
    n = math.dist(a, b)
    return ((b[0] - a[0]) / n, (b[1] - a[1]) / n) if n > 1e-6 else None


def leaves(seg):
    return next((w for w in (way(seg[0], q) for q in seg[1:]) if w), None)


def arrives(seg):
    return next((w for w in (way(q, seg[-1]) for q in seg[-2::-1]) if w), None)


def corner(before, run, after):
    """Where the lines before and after a small rounding meet, or None if this is not a rounded corner."""
    if len(before) != 2 or len(after) != 2:
        return None
    a, b, c, d = arrives(before), leaves(run[0]), arrives(run[-1]), leaves(after)
    if not (a and b and c and d) or a[0] * b[0] + a[1] * b[1] < 0.96 or c[0] * d[0] + c[1] * d[1] < 0.96:
        return None
    cross = a[0] * d[1] - a[1] * d[0]
    # Between 35 and 125 degrees. Flatter is a bend, sharper is a rounded end.
    if not 35 <= math.degrees(math.atan2(abs(cross), a[0] * d[0] + a[1] * d[1])) <= 125:
        return None
    p, q = before[1], after[0]
    x, y = q[0] - p[0], q[1] - p[1]
    s, r = (x * d[1] - y * d[0]) / cross, (x * a[1] - y * a[0]) / cross
    # s runs on from the first line, r back from the second.
    if s <= 0 or r >= 0 or max(s, -r) > 30 or s > 3 * math.dist(*before) or -r > 3 * math.dist(*after):
        return None
    return p[0] + a[0] * s, p[1] + a[1] * s


def sharpen(data):
    """The same drawing with its rounded corners brought to a point. Circles and other curves stay."""
    out, done = [], 0
    for closed, segments in outlines(data):
        segments = [s for s in segments if math.dist(s[0], s[-1]) > 1e-4 or len(s) == 4] or segments
        if closed and any(len(s) == 2 for s in segments):
            first = next(i for i, s in enumerate(segments) if len(s) == 2)
            segments = segments[first:] + segments[:first]
        n, i, kept = len(segments), 0, []
        meet_start = None
        while i < n:
            if len(segments[i]) == 2:
                kept.append(segments[i])
                i += 1
                continue
            j = i
            while j < n and len(segments[j]) == 4:
                j += 1
            run = segments[i:j]
            after = segments[j] if j < n else segments[0] if closed else None
            point = corner(segments[i - 1], run, after) if i > 0 and after else None
            if point:
                done += 1
                kept[-1] = (kept[-1][0], point)
                if j < n:
                    segments[j] = (point, segments[j][1])
                else:
                    kept[0] = (point, kept[0][1])
            else:
                kept += run
            i = j
        text = "M {:.5g} {:.5g}".format(*kept[0][0])
        for s in kept:
            text += (" L " if len(s) == 2 else " C ") + " ".join(f"{x:.5g} {y:.5g}" for x, y in s[1:])
        out.append(text + (" Z" if closed else ""))
    return " ".join(out), done


def matrix(text):
    a = (1, 0, 0, 1, 0, 0)
    for kind, inside in re.findall(r"(\w+)\(([^)]*)\)", text or ""):
        v = [float(x) for x in re.split(r"[\s,]+", inside.strip())]
        if kind == "matrix":
            b = tuple(v)
        elif kind == "translate":
            b = (1, 0, 0, 1, v[0], v[1] if len(v) > 1 else 0)
        elif kind == "scale":
            b = (v[0], 0, 0, v[-1], 0, 0)
        elif kind == "rotate":
            c, s = math.cos(math.radians(v[0])), math.sin(math.radians(v[0]))
            x, y = v[1:] or (0, 0)
            b = (c, s, -s, c, x - c * x + s * y, y - s * x - c * y)
        else:
            raise ValueError(kind)
        a = times(a, b)
    return a


def times(a, b):
    return (a[0] * b[0] + a[2] * b[1], a[1] * b[0] + a[3] * b[1], a[0] * b[2] + a[2] * b[3], a[1] * b[2] + a[3] * b[3],
            a[0] * b[4] + a[2] * b[5] + a[4], a[1] * b[4] + a[3] * b[5] + a[5])


def shape(tag, get):
    n = lambda key, usual=0.0: float(get(key, usual))
    if tag == "path":
        return path(get("d", ""))
    if tag in ("circle", "ellipse"):
        x, y = n("cx"), n("cy")
        rx, ry = (n("r"), n("r")) if tag == "circle" else (n("rx"), n("ry"))
        return f"M {x - rx} {y} A {rx} {ry} 0 1 0 {x + rx} {y} A {rx} {ry} 0 1 0 {x - rx} {y} Z"
    if tag == "rect":
        x, y, w, h = n("x"), n("y"), n("width"), n("height")
        rx = min(n("rx", get("ry", 0)), w / 2)
        ry = min(n("ry", get("rx", 0)), h / 2)
        if not rx or not ry:
            return f"M {x} {y} H {x + w} V {y + h} H {x} Z"
        return (f"M {x + rx} {y} H {x + w - rx} A {rx} {ry} 0 0 1 {x + w} {y + ry} V {y + h - ry} A {rx} {ry} 0 0 1 {x + w - rx} {y + h} "
                f"H {x + rx} A {rx} {ry} 0 0 1 {x} {y + h - ry} V {y + ry} A {rx} {ry} 0 0 1 {x + rx} {y} Z")
    return None


def elements(svg):
    root = ET.fromstring(svg)
    box = [float(x) for x in root.get("viewBox", "0 0 192 192").split()]
    out = []

    def walk(node, inherited, m):
        tag = node.tag.rsplit("}", 1)[-1]
        if tag == "defs":
            return
        style = dict(part.split(":", 1) for part in node.get("style", "").split(";") if ":" in part)
        seen = dict(inherited)
        for key in ("stroke", "fill", "stroke-width", "stroke-linecap"):
            value = style.get(key, node.get(key))
            if value is not None:
                seen[key] = value.strip()
        m = times(m, matrix(node.get("transform")))
        data = shape(tag, node.get)
        if data:
            numbers = " ".join(f"{x:.5g}" for x in m)
            if seen.get("fill", "#000") != "none":
                out.append(f"F;0;b;{numbers};{data}")
            if seen.get("stroke", "none") != "none":
                cap = "r" if seen.get("stroke-linecap") == "round" else "b"
                out.append(f"S;{float(seen.get('stroke-width', 1)):.5g};{cap};{numbers};{data}")
        for child in node:
            walk(child, seen, m)

    scale = 192 / max(box[2], box[3])
    walk(root, {}, (scale, 0, 0, scale, -box[0] * scale, -box[1] * scale))
    return out


def glyphs(target):
    lines, wrong, corners = [], [], 0

    def strict(part):
        nonlocal corners
        head, data = part.rsplit(";", 1)
        data, done = sharpen(data)
        corners += done
        return f"{head};{data}"

    with zipfile.ZipFile(SOURCE) as source:
        for name in sorted(source.namelist()):
            if not name.endswith(".svg"):
                continue
            stem = Path(name).stem
            try:
                if not NAME.fullmatch(stem):
                    raise ValueError("name")
                parts = elements(source.read(name))
                if not parts:
                    raise ValueError("nothing drawn")
                lines.append(stem + "\t" + "|".join(map(strict, parts)))
            except (ValueError, KeyError) as e:
                wrong.append(f"{stem}: {e}")
    for name, paths in OWN.items():
        lines.append(name + "\t" + "|".join(strict(f"S;12;r;1 0 0 1 0 0;{path(p)}") for p in paths))
    for name, paths in signs.drawn()[1].items():
        lines.append(name + "\t" + "|".join(strict(f"S;{wide};r;1 0 0 1 0 0;{path(p)}") for wide, p in paths))
    Path(target).write_text("\n".join(lines) + "\n")
    print(len(lines), "glyphs,", corners, "corners made sharp,", len(wrong), "left out")
    print("\n".join(wrong[:20]))


def add(rendered):
    """Puts a few new pictures beside those that are there, so the rest does not change."""
    pack(rendered, afresh=False)


def pack(rendered, afresh=True):
    folder = RES / "drawable-nodpi"
    if afresh:
        for old in folder.glob("fold_*.webp"):
            old.unlink()
    drawn = {old.stem.removeprefix("fold_") for old in folder.glob("fold_*.webp")}
    with zipfile.ZipFile(rendered) as pictures:
        for name in pictures.namelist():
            stem = Path(name).stem
            if name != stem + ".webp" or not NAME.fullmatch(stem):
                raise ValueError(name)
            (folder / f"fold_{stem}.webp").write_bytes(pictures.read(name))
            drawn.add(stem)
    with zipfile.ZipFile(SOURCE) as source:
        items = ET.fromstring(source.read("app/assets/appfilter.xml"))
    given, days = {}, []
    for app, drawable in OWN_APPS:
        for end in ("", ".debug"):
            given[f"ComponentInfo{{{app}{end}/{app}.MainActivity}}"] = drawable
    given |= {f"ComponentInfo{{{app}}}": "own_" + drawable for app, drawable in MORE_APPS.items()}
    for item in items:
        component = item.get("component")
        if item.tag == "calendar":
            days.append((component, item.get("prefix")))
        elif item.tag == "item" and component and item.get("drawable"):
            drawable = item.get("drawable")
            # The day of the month would be wrong on all other days.
            if re.fullmatch(r"themed_icon_calendar_\d+", drawable):
                drawable = "own_calendar"
            if drawable in drawn:
                given.setdefault(component, drawable)
    # Without a known start screen the usual name is the best guess, and the app itself goes by the package.
    there = {component.partition("{")[2].partition("/")[0] for component in given}
    for app, drawable in signs.drawn()[0].items():
        if drawable not in drawn:
            raise ValueError(f"{app}: no picture {drawable}")
        if app not in there:
            given[f"ComponentInfo{{{app}/{app}.MainActivity}}"] = drawable
    text = ['<?xml version="1.0" encoding="utf-8"?>', "<resources>", '<iconback img1="fold_back" />', '<scale factor="0.62" />']
    text += [f'<calendar component="{c}" prefix="fold_{p}" />' for c, p in days]
    text += [f'<item component="{c}" drawable="fold_{d}" />' for c, d in sorted(given.items())]
    both("appfilter", "\n".join(text + ["</resources>", ""]))
    names = sorted(drawn - {"back"})
    both("drawable", "\n".join(['<?xml version="1.0" encoding="utf-8"?>', "<resources>", "<version>1</version>", '<category title="Luxaeris" />']
                               + [f'<item drawable="fold_{n}" />' for n in names] + ["</resources>", ""]))
    print(len(drawn), "pictures,", len(given), "apps")


def both(name, text):
    """Some launchers look in the resources, others in the assets."""
    ET.fromstring(text)
    (RES / f"xml/{name}.xml").write_text(text)
    (ROOT / f"app/src/main/assets/{name}.xml").write_text(text)


if __name__ == "__main__":
    dict(glyphs=glyphs, pack=pack, add=add)[sys.argv[1]](sys.argv[2])
