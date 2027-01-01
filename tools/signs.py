"""Symbols of our own for popular apps that Lawnicons does not have. Not their logos.

APPS has on each line an app and its symbol: a name from SIGNS, letters as =AD, letters in something as bag:J,
or a drawing that is already in the pack as @generic_camera.
"""

# Letters of straight lines only, in a box of one by one.
LETTERS = {
    "A": "0,1 0,.3 .3,0 .7,0 1,.3 1,1|0,.64 1,.64", "B": "0,0 .74,0 1,.18 1,.34 .8,.49 0,.49|.8,.49 1,.64 1,.82 .74,1 0,1 0,0",
    "C": "1,0 .3,0 0,.24 0,.76 .3,1 1,1", "D": "0,0 .64,0 1,.28 1,.72 .64,1 0,1 0,0 .1,0", "E": "1,0 0,0 0,1 1,1|0,.5 .82,.5",
    "F": "1,0 0,0 0,1|0,.5 .82,.5", "G": "1,0 .3,0 0,.24 0,.76 .3,1 1,1 1,.54 .56,.54", "H": "0,0 0,1|1,0 1,1|0,.5 1,.5",
    "I": ".5,0 .5,1", "J": "1,0 1,.76 .7,1 .3,1 0,.76", "K": "0,0 0,1|1,0 .06,.52 1,1", "L": "0,0 0,1 1,1",
    "M": "0,1 0,0 .5,.5 1,0 1,1", "N": "0,1 0,0 1,1 1,0", "O": ".3,0 .7,0 1,.24 1,.76 .7,1 .3,1 0,.76 0,.24 .3,0 .4,0",
    "P": "0,1 0,0 .72,0 1,.2 1,.38 .72,.58 0,.58", "R": "0,1 0,0 .72,0 1,.2 1,.38 .72,.58 0,.58|.5,.58 1,1",
    "S": "1,0 .28,0 0,.19 0,.34 .25,.49 .75,.51 1,.66 1,.81 .72,1 0,1", "T": "0,0 1,0|.5,0 .5,1",
    "U": "0,0 0,.74 .3,1 .7,1 1,.74 1,0", "V": "0,0 .5,1 1,0", "W": "0,0 .22,1 .5,.3 .78,1 1,0", "X": "0,0 1,1|1,0 0,1",
    "Y": "0,0 .5,.5 1,0|.5,.5 .5,1", "Z": "0,0 1,0 0,1 1,1", "1": ".15,.2 .5,0 .5,1", "2": "0,0 .72,0 1,.18 1,.38 0,1 1,1",
    "3": "0,0 .72,0 1,.18 1,.35 .75,.49 .3,.49|.75,.49 1,.64 1,.82 .72,1 0,1", "5": "1,0 0,0 0,.44 .7,.44 1,.6 1,.82 .72,1 0,1",
    "8": ".25,0 .75,0 1,.16 1,.33 .78,.49 .22,.49 0,.33 0,.16 .25,0 .35,0|.78,.49 1,.65 1,.84 .75,1 .25,1 0,.84 0,.65 .22,.49",
}
LETTERS["0"] = LETTERS["O"]
LETTERS["Q"] = LETTERS["O"] + "|.55,.7 1,1.04"


def word(text, x0, y0, x1, y1, between=0.42):
    """Letters next to each other that fill a box."""
    wide = (x1 - x0) / (len(text) + between * (len(text) - 1))
    out = []
    for n, letter in enumerate(text):
        left = x0 + n * wide * (1 + between)
        for line in LETTERS[letter].split("|"):
            points = [tuple(map(float, p.split(","))) for p in line.split()]
            out.append("M" + "L".join(f"{left + x * wide:.4g} {y0 + y * (y1 - y0):.4g}" for x, y in points))
    return out


def ring(x, y, r):
    return f"M{x - r} {y}A{r} {r} 0 1 0 {x + r} {y}A{r} {r} 0 1 0 {x - r} {y}Z"


SHIELD = "M96 22L164 46V98C164 134 130 158 96 172C62 158 28 134 28 98V46Z"
TV = ["M22 30H170V140H22Z", "M62 166H130"]
PUMP = ["M34 166V30H110V166", "M22 166H122", "M110 92H132V132A13 13 0 0 0 158 132V70L134 46"]
BUBBLE = "M24 32H168V132H92L58 166V132H24Z"
SIM = "M44 22H116L150 56V170H44Z"
CAR = ["M40 134H22V100L46 92L64 56H128L146 92L170 100V134H152", "M76 134H116", ring(58, 134, 18), ring(134, 134, 18)]
HEART = "M{x} {b}L{l} {m}A{r} {r} 0 0 1 {x} {t}A{r} {r} 0 0 1 {e} {m}Z"
STAR = "M144 22L152 44L174 52L152 60L144 82L136 60L114 52L136 44Z"
HEXAGON = "M96 22L160 59V133L96 170L32 133V59Z"


def heart(x, y, r):
    """A heart around x, y."""
    return f"M{x} {y + 1.5 * r:.4g}L{x - 1.55 * r:.4g} {y}A{r} {r} 0 0 1 {x} {y - r:.4g}A{r} {r} 0 0 1 {x + 1.55 * r:.4g} {y}Z"


# What letters can be in, and the box for them there.
AROUND = {
    "bag": (["M40 54H152L166 170H26Z", "M68 84V46A28 28 0 0 1 124 46V84"], 77, 104, 115, 148),
    "house": (["M20 88L96 26L172 88", "M40 72V166H152V72"], 76, 92, 116, 140),
    "news": (["M22 34H170V158H22Z", "M46 128H146"], 54, 60, 138, 102),
    "shield": ([SHIELD], 58, 62, 134, 122),
    "tv": (TV, 58, 58, 134, 112),
    "pump": (PUMP, 56, 56, 88, 104),
    "sim": ([SIM], 66, 82, 128, 142),
}

SIGNS = {
    "ai_photo": ["M100 34H26V166H158V94", "M42 148L78 104L100 130L114 116L142 148", STAR],
    "ai_video": ["M100 34H26V166H158V94", "M72 82L116 110L72 138Z", STAR],
    "ai_talk": [BUBBLE, "M70 108L96 56L122 108", "M80 92H112"],
    "ai_chat": [BUBBLE, "M96 48L105 73L130 82L105 91L96 116L87 91L62 82L87 73Z"],
    "sparkle": ["M96 22L115 77L170 96L115 115L96 170L77 115L22 96L77 77Z"],
    "pencil": ["M28 164L38 120L130 28L164 62L72 154Z", "M106 52L140 86"],
    "pencil_line": ["M24 166H168", "M46 136L54 100L128 26L156 54L82 128Z"],
    "palette": ["M96 24A72 72 0 1 0 100 168A17 17 0 0 0 110 136A17 17 0 0 1 124 110H150A18 18 0 0 0 168 92A72 68 0 0 0 96 24Z", "M58 96V97", "M82 64V65", "M122 64V65"],
    "cube": [HEXAGON, "M32 59L96 96L160 59", "M96 96V170"],
    "hourglass": ["M40 26H152", "M40 166H152", "M56 26V54L96 96L56 138V166", "M136 26V54L96 96L136 138V166"],
    "sofa": ["M22 92H50V124H142V92H170V156H22Z", "M44 92V44H148V92", "M96 44V124"],
    "broom": ["M164 24L112 84", "M84 62L134 110L96 168L26 120Z", "M62 144L84 112"],
    "cat": ["M34 28L70 54H122L158 28V112L122 166H70L34 112Z", "M70 92V98", "M122 92V98", "M84 130H108"],
    "blocks": ["M70 28H122V80H174V132H18V80H70Z", "M70 80V132", "M122 80V132", "M70 80H122"],
    "sled": ["M22 142H150A20 20 0 0 0 150 102", "M34 94H142", "M58 94V142", "M116 94V142", "M58 94L84 54H122"],
    "bomb": [ring(82, 112, 54), "M120 74L142 52", "M142 52L170 62", "M142 52L146 22"],
    "anchor": [ring(96, 42, 18), "M96 60V166", "M62 84H130", "M26 110C30 146 60 166 96 166C132 166 162 146 166 110"],
    "keep": ["M26 166V46H56V72H80V46H112V72H136V46H166V166Z", "M76 166V122H116V166"],
    "crown": ["M26 54L62 96L96 34L130 96L166 54V152H26Z", "M26 126H166"],
    "barn": ["M24 166V84L50 46L96 24L142 46L168 84V166Z", "M64 166V106H128V166", "M64 106L128 166", "M128 106L64 166"],
    "tube": ["M58 26H134", "M68 26V136A28 28 0 0 0 124 136V26", "M68 74H124", "M68 112H124"],
    "pedal": ["M62 24H130L142 132H50Z", "M62 58H130", "M58 94H134", "M28 166H164"],
    "speed_camera": ["M34 30H158V104H34Z", ring(96, 67, 18), "M96 104V166", "M62 166H130"],
    "car_search": [ring(82, 82, 58), "M124 124L168 168", "M50 102V84L62 80L70 62H94L102 80L114 86V102Z"],
    "road": ["M64 26L26 166", "M128 26L166 166", "M96 26V56", "M96 82V112", "M96 138V166"],
    "car_front": ["M28 164V104L48 94L62 42H130L144 94L164 104V164H134V144H58V164Z", "M48 94H144", "M54 120H72", "M120 120H138"],
    "car_taxi": CAR + ["M80 56V32H112V56"],
    "car_wash": ["M40 152H22V126L46 118L62 86H130L146 118L170 126V152H152", "M76 152H116", ring(58, 152, 16), ring(134, 152, 16), "M58 30V58", "M96 22V58", "M134 30V58"],
    "car_key": [ring(56, 96, 34), "M90 96H170V126", "M138 96V122"],
    "charger": PUMP + ["M78 50L58 92H88L68 136"],
    "fuel": PUMP + ["M72 54L92 92A21 21 0 1 1 52 92Z"],
    "plug": ["M56 78H136V104A40 40 0 0 1 56 104Z", "M76 26V78", "M116 26V78", "M96 144V170"],
    "battery": ["M22 54H150V138H22Z", "M170 80V112", "M94 66L70 102H102L78 130"],
    "battery_smile": ["M22 50H150V142H22Z", "M170 78V114", "M62 78V82", "M110 78V82", "M58 106A30 24 0 0 0 114 106"],
    "bolt_ring": [ring(96, 96, 73), "M106 46L68 102H98L86 146L124 90H94Z"],
    "card_bolt": ["M20 42H172V150H20Z", "M106 58L76 100H116L86 134"],
    "house_bolt": ["M20 88L96 26L172 88", "M40 72V166H152V72", "M104 76L78 114H114L88 150"],
    "clipboard": ["M36 40H156V170H36Z", "M68 24H124V56H68Z", "M62 92H130", "M62 126H110"],
    "parking": [ring(96, 96, 73), "M78 138V58H102A23 23 0 0 1 102 104H78"],
    "parking_hive": [HEXAGON, "M78 132V60H100A21 21 0 0 1 100 102H78"],
    "bricks": ["M20 46H172V146H20Z", "M20 96H172", "M96 46V96", "M58 96V146", "M134 96V146"],
    "selfie": ["M20 56H56L70 34H122L136 56H172V158H20Z", heart(96, 106, 20)],
    "scissors": ["M64 120L138 24", "M128 120L54 24", ring(48, 142, 24), ring(144, 142, 24)],
    "lotus": ["M96 158C58 130 58 76 96 32C134 76 134 130 96 158Z", "M62 86L22 80C22 130 50 158 96 158", "M130 86L170 80C170 130 142 158 96 158"],
    "hand_mirror": [ring(96, 76, 52), "M96 128V170", "M76 82L102 52"],
    "perfume": ["M38 82H154V168H38Z", "M74 82V56H118V82", "M82 56V28H124", "M66 124H126"],
    "briefcase": ["M22 60H170V160H22Z", "M66 60V32H126V60", "M22 106H170"],
    "id_card": ["M20 42H172V150H20Z", ring(66, 82, 17), "M40 126A26 26 0 0 1 92 126", "M114 78H150", "M114 110H150"],
    "receipt": ["M42 24H150V170L123 150L96 170L69 150L42 170Z", "M68 62H124", "M68 98H124"],
    "euro_paper": ["M36 22H156V170H36Z", "M124 70A32 32 0 1 0 124 122", "M58 86H106", "M58 106H106"],
    "garage": ["M22 168V68L96 24L170 68V168", "M52 168V94H140V168", "M52 119H140", "M52 144H140"],
    "kiosk": ["M36 22H156V136H36Z", "M96 136V168", "M58 168H134"],
    "parcel": ["M24 66H168V166H24Z", "M24 66L46 28H146L168 66", "M96 28V104"],
    "hanger": ["M96 82V64A18 18 0 1 0 78 46", "M96 82L172 142H20Z"],
    "hearts": [heart(70, 96, 30), "M118 42A26 26 0 0 1 164 78L122 126"],
    "heart_talk": [BUBBLE, heart(96, 80, 20)],
    "heart_arrow": [heart(96, 92, 42), "M22 150L170 42", "M136 40H170V74"],
    "heart_ring": [ring(96, 96, 73), heart(96, 92, 26)],
    "wind": ["M22 74H118A24 24 0 1 0 94 50", "M22 106H146A22 22 0 1 1 124 128", "M22 138H84"],
    "rings": [ring(96, 96, 73), ring(96, 96, 36)],
    "cherries": [ring(56, 136, 30), ring(136, 130, 30), "M56 106L108 28L136 100", "M108 28H158"],
    "guitar": [ring(64, 128, 40), "M92 100L154 38", "M138 22L170 54", ring(64, 128, 12)],
    "two_bubbles": ["M20 28H124V98H70L44 124V98H20Z", "M146 66H172V138H148V164L122 138H84V120"],
    "leaf": ["M34 158C34 70 80 30 162 30C162 114 122 158 34 158Z", "M34 158L112 80"],
    "ticket": ["M20 50H172V80A16 16 0 0 0 172 112V142H20V112A16 16 0 0 0 20 80Z", "M96 68L103 88L124 96L103 104L96 124L89 104L68 96L89 88Z"],
    "card_heart": ["M20 44H172V150H20Z", "M20 44L68 84", "M172 44L124 84", heart(96, 100, 18)],
    "bus": ["M30 30H162V146H30Z", "M30 92H162", "M54 146V168", "M138 146V168", "M58 118V119", "M134 118V119"],
    "sunrise": ["M20 146H172", "M48 146A48 48 0 0 1 144 146", "M96 32V68", "M34 62L58 86", "M158 62L134 86"],
    "euro": [ring(96, 96, 73), "M124 70A34 34 0 1 0 124 122", "M52 86H104", "M52 106H104"],
    "padlock": ["M36 86H156V168H36Z", "M60 86V58A36 36 0 0 1 132 58V86", "M96 114V140"],
    "padlock_open": ["M36 86H156V168H36Z", "M60 86V54A34 34 0 0 1 126 42", "M96 114V140"],
    "octagon": ["M66 22H126L170 66V126L126 170H66L22 126V66Z", ring(96, 96, 26)],
    "paper_plane": ["M20 90L172 24L130 168L86 114Z", "M86 114L172 24"],
    "flower": [ring(96, 52, 28), ring(52, 96, 28), ring(140, 96, 28), ring(96, 140, 28)],
    "pickle": ["M36 118L114 40A27 27 0 0 1 152 78L74 156A27 27 0 0 1 36 118Z", "M76 112V113", "M96 92V93", "M118 74V75"],
    "fries": ["M42 84H150L134 170H58Z", "M58 84V42", "M84 84V24", "M110 84V34", "M134 84V48"],
    "plus": ["M70 24H122V70H168V122H122V168H70V122H24V70H70Z"],
    "bee": [HEXAGON, "M32 82H160", "M32 112H160"],
    "cup": ["M42 62H150L136 170H56Z", "M30 62H162", "M58 62V30H134V62", "M48 104H144"],
    "pan": ["M36 78H156V162H36Z", "M20 104H36", "M156 104H172", "M24 78H168", "M80 54V32H112V54"],
    "pizza": ["M96 170L24 52A118 118 0 0 1 168 52Z", "M34 68A100 100 0 0 1 158 68", ring(96, 100, 10)],
    "bowl": ["M20 88H172A76 76 0 0 1 20 88Z", "M88 74L134 20", "M116 74L166 32"],
    "wine": ["M54 22H138V66A42 42 0 0 1 54 66Z", "M96 108V168", "M60 168H132", "M54 58H138"],
    "bottle": ["M78 22H114V66L134 92V170H58V92L78 66Z", "M58 112H134", "M58 144H134"],
    "beer": ["M34 44H124V168H34Z", "M124 72H160V138H124", "M64 78V134", "M94 78V134"],
    "chef": ["M50 168V114A34 34 0 0 1 58 48A42 42 0 0 1 134 48A34 34 0 0 1 142 114V168Z", "M50 140H142"],
    "recipe": ["M32 24H160V168H32Z", "M58 24V168", "M84 62H134", "M84 96H134"],
    "avocado": ["M96 20C120 20 128 58 142 88A52 52 0 1 1 50 88C64 58 72 20 96 20Z", ring(96, 116, 20)],
    "carrot": ["M26 168L78 62L130 114Z", "M104 88L124 24", "M104 88L168 68", "M104 88L152 40"],
    "basket": ["M22 80H170L150 166H42Z", "M54 80L82 26", "M138 80L110 26", "M78 106V140", "M114 106V140"],
    "play_coin": [ring(96, 96, 73), "M76 62L130 96L76 130Z"],
    "flame": ["M96 20C108 58 152 78 152 120A56 52 0 0 1 40 120C40 94 58 80 66 62C78 72 84 82 86 92C96 74 100 50 96 20Z"],
    "fan": [ring(96, 76, 54), ring(96, 76, 24), "M96 130V168", "M60 168H132"],
    "fairy_castle": ["M26 168V94L46 58L66 94V168", "M126 168V94L146 58L166 94V168", "M76 112V64L96 22L116 64V112", "M66 112H126", "M26 168H166"],
    "trailer": ["M20 50H142V128H20Z", "M142 114H174", ring(80, 142, 22)],
    "tree": ["M96 20L150 92H122L166 142H26L70 92H42Z", "M96 142V172"],
    "signpost": ["M96 20V172", "M34 34H140L166 58L140 82H34Z", "M158 98H66L42 118L66 138H158Z"],
    "pin": ["M96 172L46 108A60 60 0 1 1 146 108Z", ring(96, 74, 22)],
    "mountain": ["M18 162L78 42L112 104L130 76L174 162Z", "M56 88L78 104L100 86"],
    "train": ["M42 24H150V138H42Z", "M42 84H150", "M64 138L46 170", "M128 138L146 170", "M68 110V111", "M124 110V111"],
    "headphones": ["M26 130V98A70 70 0 0 1 166 98V130", "M26 104H58V164H26Z", "M134 104H166V164H134Z"],
    "speaker": ["M44 20H148V172H44Z", ring(96, 118, 30), ring(96, 56, 12)],
    "note": ["M70 142V44L152 26V126", ring(48, 142, 22), ring(130, 126, 22)],
    "disc": [ring(96, 96, 73), ring(96, 96, 22), "M96 52A44 44 0 0 1 140 96"],
    "warning": ["M96 24L174 164H18Z", "M96 74V114", "M96 138V139"],
    "magazines": ["M58 24H168V136H58Z", "M58 54H24V168H136V136", "M84 56H142", "M84 90H142"],
    "pram": ["M36 88H158C158 120 134 138 97 138C60 138 36 120 36 88Z", "M97 88V26A62 62 0 0 1 158 88", "M36 88L18 54", ring(68, 158, 13), ring(128, 158, 13)],
    "baby_bottle": ["M54 74H138V170H54Z", "M66 74V52H126V74", "M82 52L96 20L110 52", "M54 106H90", "M54 138H90"],
    "shield_child": [SHIELD, ring(96, 76, 19), "M62 134A34 34 0 0 1 130 134"],
    "calm": [ring(96, 96, 73), "M50 84A12 12 0 0 0 74 84", "M118 84A12 12 0 0 0 142 84", "M68 120A30 22 0 0 0 124 120"],
    "phone_star": ["M48 20H144V172H48Z", "M96 58L106 86L134 96L106 106L96 134L86 106L58 96L86 86Z"],
    "baby_monitor": ["M44 62H148V170H44Z", ring(96, 118, 26), "M124 62V20"],
    "bulb": ["M66 134A56 56 0 1 1 126 134V146H66Z", "M70 170H122"],
    "sticker": ["M26 26H166V118L118 166H26Z", "M118 166V118H166", "M62 66V72", "M112 66V72", "M58 100A32 26 0 0 0 100 118"],
    "broken_phone": ["M46 20H146V172H46Z", "M108 20L76 66L116 94L80 128L100 172"],
    "polaroid": ["M34 22H158V170H34Z", "M56 46H136V122H56Z"],
    "photo_book": ["M96 48L22 32V148L96 164L170 148V32Z", "M96 48V164", "M40 116L60 88L78 120"],
    "hammer": ["M30 34H122L164 72H122V84H30Z", "M66 84H100V170H66Z"],
    "roller": ["M24 26H140V72H24Z", "M140 48H168V102H94V122", "M78 122H110V172H78Z"],
    "sock": ["M70 22H132V98L76 160A32 32 0 0 1 30 116L70 82Z", "M70 54H132"],
    "shoe": ["M22 60L50 74L76 54L124 104L170 118V152H22Z", "M22 128H170", "M88 92L104 78"],
    "shoe_high": ["M34 24H94V84L128 104L168 116V162H34Z", "M34 138H168", "M68 52H94", "M68 82H94"],
    "jeans": ["M44 24H148L162 170H112L96 82L80 170H30Z", "M42 54H150"],
    "people": [ring(64, 62, 24), "M22 160A42 42 0 0 1 106 160", "M108 40A24 24 0 0 1 108 84", "M126 116A42 42 0 0 1 170 160"],
    "live_talk": [BUBBLE, "M58 74V90", "M84 56V108", "M108 64V100", "M134 74V90"],
    "vpn": [SHIELD, "M62 96L86 122L132 70"],
    "cabin": ["M96 22L174 168H18Z", "M96 98L130 168H62Z"],
    "lodge": ["M20 92L70 44L120 92", "M36 78V166H104V78", "M140 166V126", "M140 34L172 126H112"],
    "paw": ["M54 140C54 110 76 94 96 94C116 94 138 110 138 140C138 158 126 168 110 166H82C66 168 54 158 54 140Z", ring(36, 92, 15), ring(74, 48, 16), ring(118, 48, 16), ring(156, 92, 15)],
    "tail": ["M22 164L112 28H168L146 164Z", "M58 110H154"],
    "audio_pin": ["M96 172L46 108A60 60 0 1 1 146 108Z", "M72 66V84", "M96 50V100", "M120 66V84"],
    "bed": ["M22 38V166", "M22 140H170", "M170 166V104H22", "M44 104V74H92V104"],
    "tent": ["M96 30L174 162H18Z", "M96 30V162", "M96 96L126 162"],
    "kaaba": ["M30 40H162V164H30Z", "M30 78H162", "M104 164V112H134V164"],
    "steering": [ring(96, 96, 73), ring(96, 96, 20), "M24 90H76", "M116 90H168", "M96 116V168"],
    "balloon": ["M70 126C38 108 26 88 30 66A68 48 0 0 1 162 66C166 88 154 108 122 126Z", "M74 126V168H118V126", "M96 22V126"],
    "tv_play": TV + ["M78 56L124 85L78 114Z"],
    "sun_cloud": ["M58 160A32 32 0 0 1 58 96A42 42 0 0 1 138 102A29 29 0 0 1 138 160Z", "M104 46A32 32 0 0 1 156 82", "M130 14V26", "M172 40L162 50"],
    "radar": [ring(96, 96, 73), ring(96, 96, 36), "M96 96L148 44"],
    "snowflake": ["M96 20V172", "M30 58L162 134", "M162 58L30 134", "M74 30L96 52L118 30", "M74 162L96 140L118 162"],
    "aurora": ["M36 26V120", "M68 44V140", "M100 26V122", "M132 40V136", "M162 22V112", "M22 168H170"],
    "lottery": ["M20 46H172V146H20Z", "M62 46V146", "M116 64L124 88L148 96L124 104L116 128L108 104L84 96L108 88Z"],
    "scratch": ["M22 40H150V122", "M22 40V152H110", "M44 76L62 64L74 92L98 66L108 88", ring(142, 142, 27)],
    "film": ["M26 26H166V166H26Z", "M58 26V166", "M134 26V166", "M58 96H134", "M26 74H58", "M26 118H58", "M134 74H166", "M134 118H166"],
    "hand": ["M60 168V134L30 98L48 84L66 102V40H88V92V24H112V92V38H134V96V60H156V134L140 168Z"],
    "cctv": ["M24 48L150 24L164 84L38 108Z", "M78 102V146H24", "M24 122V170", "M134 28L148 86"],
    "drill": ["M22 34H116V84H22Z", "M44 84V164H86V84", "M116 48H140V70H116", "M140 59H174"],
    "swap_house": ["M20 86L96 26L172 86", "M40 72V166H152V72", "M70 104H122L108 90", "M122 134H70L84 148"],
    "compass_house": ["M20 86L96 26L172 86", "M40 72V166H152V72", "M96 82L112 118L96 150L80 118Z"],
    "bike": [ring(50, 130, 30), ring(142, 130, 30), "M50 130L78 74H124L142 130", "M78 74L96 130L124 74", "M66 74H90", "M124 74L118 50H138", "M50 130H96"],
}

APPS = """
com.anthropic.claude @claude_by_anthropic
# Games
com.CircleGames.TidyRoom sofa
com.oakever.meowdoku cat
puzzle.sand.art.drop hourglass
find.tidy.house.sort.puzzle.game broom
puzzle.happy.tidy.room sofa
com.grandgames.catblockjam blocks
com.agavegames.wordtiles =AZ
com.sled.surfers.game sled
com.puffer.basedemolish bomb
com.blockblast.lite @block_blast
com.tfgco.apps.coloring.free.color.by.number =123
com.mergegames.gossipharbor anchor
com.dreamgames.royalkingdom keep
com.dreamgames.royalmatch crown
com.playrix.township barn
com.grandgames.magicsort tube
# Art and design
com.vidix.aivideogenerator.aiphotogenerator ai_video
com.colorwisp.paint.by.number.coloring palette
com.trace.art.draw.drawing.paint pencil
aiphotogenerator.photoshoot.aiart.aiimagegenerator ai_photo
com.nxl.aiphotocreator.aivideogenerator.texttoimage ai_video
com.facechanger.agingapp.futureself @generic_clock
com.draw.drawing.paint.painting.classic.pixel.art palette
com.ai.photovideo.generator ai_photo
ai.photogenerator.aivideo.aivideogenerator.aiart ai_video
simple.draw.learn.now pencil
app.artworkout.learn.how.to.draw pencil_line
ai.leonardo.leonardo ai_photo
com.lemon.dreamina sparkle
com.adobe.firefly ai_photo
com.colorfy palette
ai.holymolly.tripo3daimodel cube
ai.interior.design.home.renovation.app sofa
# Cars
nl.gaspedaal.gaspedaal pedal
com.cspotternative speed_camera
com.autoscout24 car_search
com.mobgen.autotrack road
com.kpnwe.tango.prd charger
nl.rdw.voertuig =RDW
de.myaudi.mobile.assistant car_front
com.keyconnect.android car_key
com.byd.bydautolink =BYD
com.renault.myr @my_renault
com.dacia.mydacia.one.fr =DA
com.kia.oneapp.eu @kia_connect
nl.click.loogman car_wash
com.arval.app =AV
com.fleetcor.travelcard =TC
nl.leaseplan.berijdersapp =AY
com.alphabet.app.android.prod =AB
com.egeniq.schadeassistent clipboard
no.easee.apps.easee.users plug
com.sparks parking
nl.viabovag.app =BO
app.stekker battery
nl.astonic.apps.kentekencheck =KC
com.greenflux.charge.assist battery
com.autouncle.autouncle =AU
# Beauty
cam.sweet.selfie.effect.camera selfie
photo.cam.filter.beauty.effect selfie
cam.beauty.sticker.effect.camera selfie
com.tj.dslrprofessional.hdcamera @generic_camera
com.retouchphoto.objectremover.enhanceimage.ai ai_photo
com.photo.hd.camera.beauty.filter @generic_camera
com.crazyfilter.cam @generic_dialer
com.lajeuneandassociatesllc.barberchopdev scissors
sweet.snap.art.camera.lite.snap.cat.face.camera selfie
com.hairstyle.tryon.haircolor.ai scissors
ai.beauty.color.changer.hair.stylist scissors
com.hairstylo.app scissors
com.hairu.app scissors
com.fresha.Fresha hand_mirror
com.wahanda.marketplace lotus
com.smartsoftasia.perfume perfume
# Business
com.goguru.app =GG
com.swipe4work.app briefcase
com.pdfly.file @generic_pdf_file
nl.intus.myswisio =SW
nl.ampgroep.onlineidentification.new id_card
nl.vidua.wallet =CL
com.youngones.app =YO
com.rompslomp_react receipt
com.shurgard.selfstorage garage
nl.qubz21.burgerportaal.leiden.prod @generic_trash_can
de.ozerov.fully kiosk
com.ortec.ess7 =ESS
net.pkge.pkge parcel
com.sdworx.digital.assistant =SD
com.codensernetworks.themusthave hanger
# Communication
com.odido.switchapp sim:O
com.anonymous.afvalkalenderapp @generic_trash_can
nl.vijftigplusmobiel.app sim:50
nl.simpel.mijnsimpel sim:S
nl.dcentralize.beltegoed.hollandsnieuwe sim:H
com.youfone sim:Y
io.esim sim:E
nl.odido.startphone phone_star
com.peekdial.unseen.chat.read.message.private @generic_dialer
# Dating
net.ilius.android.lexa hearts
app.ginger.android heart_talk
chat.ometv.dating @ometv
com.deltalk.app heart_talk
social.breeze.breeze_app wind
app.bumpy.android heart_talk
net.ilius.android.dating.ourtime hearts
com.theinnercircle rings
com.flashgap.fruitz cherries
com.okcupid.okcupid heart_arrow
com.planetromeo.android.app =RO
webviewgold.matchmedia50plusnl =50
# Education
com.learnlanguage.speaklanguage.practice.aitutor ai_talk
com.lingua.ai.tutor ai_talk
com.learnlanguage.speaklanguage.ailanguagechat ai_talk
aitutor.ailanguagelearn.ailearning ai_talk
com.ailearning.conversationpractice.aispeakingpartner ai_talk
com.codeway.aitutor ai_talk
app.fablelabs.talky ai_talk
com.growly.speakup.ai ai_talk
ai.talkpal ai_talk
com.hellosimply.simplydraw pencil_line
com.joytunes.simplyguitar guitar
com.tomo.ai.plant leaf
com.florum.flora leaf
com.mojang.minecraftedu @minecraft
com.hellotalk two_bubbles
org.bb.app @generic_bible
# Events
com.quran_audioquran_quranmp3_listenquran_alquran @generic_quran
com.alqurankareem.holyquran.qibladirection.mp3quran.prayertimes @generic_quran
com.feverup.fever ticket
com.todaytix.TodayTix ticket
com.appswize.weddingcardmaker card_heart
com.cardmaker.invitationcardmaker.birthdayinvitation.weddinginvitation card_heart
com.greetingsisland.sam card_heart
com.hsdeveloper.cardmaker.birthdaycardmaker card_heart
com.istimewadev.modbussin bus
com.pandawadroid.modbussid.modbussidterbaru.modbussidterlengkap bus
com.luma.mobile sparkle
com.timeleft.app =TL
# Finance
nl.brandnewday sunrise
com.freecash.app2 euro
io.unlo padlock_open
nl.ockto.mobile octagon
com.driversnote.driversnote =KM
nl.belastingdienst.mkt.pub euro_paper
com.triodos.bankingnl =TR
bvm.bvmapp =KN
com.unitedconsumers.www.twa =UC
com.dyme.dyme =DY
com.remitly.androidapp paper_plane
com.abnamro.nl.buut =BU
com.fleurbudget flower
nl.devolksbank.regio.bankieren =RB
nl.tamtam.unive shield:U
nl.centraalbeheer.centraalbeheerapp shield:CB
com.global.allianz.app shield:A
nl.salland.mijn shield:S
com.fbto.fbtozorg shield:F
nl.achmea.zka.declaratie shield:Z
nl.menzis.android.declareren shield:M
nl.cz.app shield:CZ
# Food and drink
co.thefeelgoodproject.pickle pickle
nl.snackspert.app fries
com.mobgen.plus plus
com.beeorder.customer bee
nl.dirk.app bag:D
nl.ns.spaarstation cup
com.uitgekookt.maaltijdservice pan
com.mediabunker.nyp pizza
com.como.prod973720240131 bowl
com.viniou wine
app.oeni bottle
de.trinkgut.app beer
com.aimdigital.rudolph chef
nl.menutos.app recipe
com.hellofresh.androidapp leaf
com.zenchef.guestapp @generic_silverware
app.avocadish avocado
nl.voedingscentrum.slimkoken recipe
com.freshfoodventures.crisp carrot
com.nestle.us.nespresso.nespressosmartmachines @nespresso
# Home
com.fineart.universal.tv.remote.control @universal_remote_control
com.galixo.tv.remote.control.tvremote.alltvremote @universal_remote_control
com.frankenergie.frank =FR
com.ai.home.interior.design.makeover sofa
home.ai.decor sofa
nl.enviem.tinqe =TQ
nl.anwb.energie house_bolt
app.visory.security_camera cctv
app.homey house:H
sesam.technology.bold padlock
energy.chargee.android.companion battery
com.wijdoendingen.drillright drill
nl.zig.ap.app.wooniezie house:W
nl.zig.ap.app.thuispoort house:T
nl.zig.ap.app.haaglanden house:G
nl.zig.ap.app.thuiskompas compass_house
nl.zig.ap.app.hollandrijnland house:R
nl.zig.ap.app.frieslandhuurt house:F
nl.zig.ap.app.kvw house:K
nl.zig.ap.app.woninginzicht house:Z
nl.woningruil24 swap_house
com.buurtje.BuurtjeApp house:B
com.awox.homecontrol bulb
com.plejd.plejdapp bulb
com.inditex.ecommerce.zarahome.android @zara
nl.budgetthuis.app house_bolt
nl.essent.selfservice =ES
nl.engie.engieapp flame
# Lifestyle
io.playout play_coin
com.orbit.quran @generic_quran
com.mobiledevelopmentgroup.masterminds =MM
com.wachanga.superchat ai_chat
co.gocrush people
com.funda.two house:F
com.horoscope.tarotreader @generic_moon
com.dyson.mobile.android fan
fr.disneylandparis.android fairy_castle
com.freetrailer trailer
com.moovetechhk.athan @generic_quran
# On the road
com.themobilecompany.Onderweg signpost
com.earthglobemap.livesatellite.gps @generic_earth
com.gpsearth.maphd.view3d.livesatellite.route.finderfree.navigation @generic_earth
nl.coffeeit.range =R
com.phlocationshare.tracklocation pin
com.friend.location.gps pin
com.location.realtime.familytracker pin
com.familygpslocator.app pin
com.shell.sitibv.retail fuel
nl.natuurmonumenten.natuurmonumenten tree
nw.skiallday mountain
app.tapelectric.tap plug
nl.nuon.laadpunten bolt_ring
eu.allego.app =AG
com.alihanaktay.trainradar train
com.app_it_up.dl_tankservice pump:D
nl.tango pump:T
# Music
nl.omroep.npo.luister headphones
com.chroomsoft.top2000 =2000
com.appmind.radios.nl @generic_fm_radio
com.jbl.oneapp speaker
com.rhythmmusic.offline note
com.crstne.offmusicplayer note
com.gtmpradio.music note
com.playnest.mp3player note
com.beatcarry.offlineaudio note
com.mwm.piano @generic_piano
com.hellosimply.simplysingdroid @generic_microphone
com.spotify.tv.android @spotify
nl.skyradiogroup.skyradio =SKY
com.nakko.android.radio538 =538
# News
ma.safe.bn @news
be.persgroep.android.news.mobilevk news:VK
be.persgroep.android.news.mobilead news:AD
be.persgroep.red.mobile.android.adn news:AD
be.persgroep.android.news.mobiletr news:TR
be.persgroep.android.news.mobilepa news:PA
be.persgroep.android.news.mobileli news:LI
nl.tvgids tv:TV
com.mecom.gelderlander.nl news:DG
com.mecom.bd.nl news:BD
com.mecom.destentor.nl news:DS
com.mecom.tctubantia.nl news:TU
com.mecom.ed.nl news:ED
com.mecom.bndestem.nl news:BN
com.mecom.pzc.nl news:PZC
com.twipemobile.limburgernl news:DL
nl.rtvrijnmond.android tv:RM
com.eoffice.android tv:TT
co.cafeyn.readly magazines
com.readly.client magazines
net.tweakers.app =TW
nl.fd.compact news:FD
nl.fdmg.fd news:FD
nl.nl112.android @generic_112
nl.avrotros.opgelicht warning
nl.fd.bnr =BNR
nl.omroepbrabant.android tv:OB
nl.nos.jeugdjournaal tv:JJ
nl.eenlimburg.app tv:L1
nl.rtvdrenthe.android tv:RD
nl.ftm.ftmpulse news:FTM
nl.rd.app news:RD
nl.waldnet.app news:WN
nl.decorrespondent.mobile.android news:DC
nl.bigspark.androidplanet =AP
bbc.mobile.news.ww @bbc_news
# Parents
nl24.baby.android pram
com.hp.pregnancy.lite heart_ring
com.wachanga.pregnancy heart_ring
app.kids360.parent shield_child
app.kids360.kid shield_child
org.superchill.superchill calm
org.blubblub.app.speechblubs live_talk
com.neiman.contractions @generic_clock
com.wachanga.contractions @generic_clock
com.hetonbegrepenkind.meedenker bulb
com.napper @generic_moon
nl.coddin.slaaptipsvoorbabys @generic_moon
com.philips.ph.babymonitorplus baby_monitor
com.saby.babymonitor3g baby_monitor
com.arjonasoftware.babycam baby_monitor
com.tappytaps.android.babymonitor3g.trial baby_monitor
com.kovnet @own_ouderapp
nl.jaamo.jaamoouderapp.jaamo_android_app @own_ouderapp
com.nighp.babytracker_android baby_bottle
nl.coffeeit.babymanager baby_bottle
com.hp.babyapp pram
# Personal
com.stickermaker.funnyemojis.wastickers sticker
com.stickermaker.wastickers.stickerstudio.funnyemoji sticker
com.epic.stickermarker sticker
com.emoji.battery.icon.status.bar battery_smile
com.anime.shimeji.petonscreen battery_smile
fakephonescreen.brokenscreenprank.funnyprank.effectbroken.brokenscreen broken_phone
com.fontskeyboard.maker.theme @generic_keyboard
com.themes.neonlovethemekeyboard @generic_keyboard
com.icontrol.easy.widgets.themes @generic_grid_2x2
com.mahmoudzadah.glassifywidgets @generic_grid_2x2
com.hema.fasteditor photo_book
# Photos
com.photoeditor.cartoon.ai ai_photo
com.aiart.editor.picture.photoartlab ai_photo
com.ai.photo.generator.image.magic.editor ai_photo
com.fotowave.aigenerator ai_photo
com.aivideogenrator.phototovideo.videogen ai_video
com.aiphoto.restore.sharpen.image.enhancer ai_photo
com.ai.photo.artstyle.creator ai_photo
com.faceaging.camera.oldify.ageeditor @generic_clock
com.deepix.animefypic ai_photo
com.photo.enhancer.image ai_photo
io.lonepalm.retro polaroid
de.worldiety.photiety.kruidvat @kruidvat
nl.albumprinter.smartphone.editor photo_book
de.worldiety.photiety.cewe.mc.de photo_book
com.photogalleryapp.picturegallery @generic_gallery
# Getting things done
aichat.assistant.chatbot.askai ai_chat
open.chat.gpt.aichat.bot.free.app ai_chat
co.appnation.geniechat ai_chat
ai.x.grok.bot @grok
com.pdf.reader.document.edit.annotate.text @generic_pdf_file
com.bupavon.alldocument.reader.pdf.viewer @generic_pdf_file
com.pdfreader.pdfeditor.pdfviewer.document @generic_pdf_file
pdfgo.pdfreader.allofficedocumentreader @generic_pdf_file
com.espublishing.qrcode.reader.barcodescan @generic_qr_reader
nl.uwv.app =UWV
com.language.translate.all.voice.translator ai_talk
# Shops
nl.idreams hammer
com.icemobile.jumboclient bag:J
com.joybuy.jdi bag:B
nl.hema.mobiel bag:H
nl.apcreation.woolsocks sock
nl.gamma.app.android roller
nl.vanharen.vanharenapp shoe_high
com.canda.mobileapp bag:C
nl.scapino bag:S
com.picnic.android basket
nl.jeanscentre.app jeans
nl.etos.mijnetos bag:E
de.metro.alex.customer.digitalcard.makro bag:M
com.snipes shoe
com.only.onlystoresapp bag:O
com.iciparisxl.app =ICI
nl.aldi.android bag:A
# Social
com.webuildapps.huddle people
com.immomo.biz.yaahlan live_talk
com.live.soulchill live_talk
com.videochat.olive live_talk
# Tools
com.landvina.alldocument.reader.pdf.converter @generic_pdf_file
com.syntaxa.pdf.reader.pdfviewer.pdfeditor @generic_pdf_file
com.astramobi.pdfeditor.pdfreader @generic_pdf_file
com.digitntwsystems.official vpn
com.mighty.hit.v.p.n.master vpn
exo.vpn.app vpn
com.fast.vpn.v2ray.raytunnelvpn vpn
com.babavp.ms.org vpn
com.ufovpn.connect.velnet vpn
com.xstudios.cleanx broom
com.storage.androidcleaner broom
com.bupavon.qrcode.reader.scanner.barcode.generator @generic_qr_reader
# Travel
app.labby.passenger car_taxi
com.sneleentaxi.passenger car_taxi
ae.com.yalla.go.dubai.client car_taxi
com.easypath.maproute.drivingdirection.streetview pin
com.parkbee.mobile parking_hive
com.oneshoe.yellowbrick bricks
nl.anwb.laadpas card_bolt
com.landal.parkapp lodge
com.planet.centerparcs cabin
nl.beeksebergen.app paw
com.mttnow.droid.transavia tail
travel.opas.client audio_pin
nl.infoplazamob.ret =RET
nl.infoplazamob.htm =HTM
nl.valkexclusief bed
nl.kampeermeneer.app tent
com.moh.nusukapp kaaba
nl.mywheels.app steering
com.tourlandish.chronos balloon
# Video
com.dreamshot.aivideo.aiphoto.generator ai_video
com.asianmobile.aivideogenerator ai_video
com.aivideo.videoeditor ai_video
com.orbit.aivideogenerator ai_video
com.heygen.app ai_video
ai.pollo.ai ai_video
com.screencast.tv.mirroring.app @cast_to_tv
ib.player tv_play
com.iboprox.player tv_play
com.smartersiptvpro.player tv_play
com.bobplayer.player tv_play
# Going out and staying in
nl.jumbo.hitster disc
com.icemobile.staatsloterij lottery
info.postcodelottery.npl house:P
info.postcodelottery.android.friendslottery people
nl.nederlandseloterij.krasloten scratch
com.skyshowtime.skyshowtime.google =SST
com.talpa.kijk =KIJK
nl.beeldengeluid.app =BG
com.zyhwplatform.shortplay film
com.blink.drama.player film
com.vibeshort.visualnovel.android film
com.drama.free film
com.camera.filter.finger.handtracking hand
# Weather
com.weather.realinfo.really sun_cloud
com.deeporbit.regenradarlivenl radar
com.vandevberg.regenalert radar
com.roomthermometer.interior @thermometer
com.room.temperature.meter @thermometer
weather.forecast.radar.weatherchannel sun_cloud
com.wetter.androidclient sun_cloud
com.weather.forecast.weatherchannel sun_cloud
com.weather.daily.local.live sun_cloud
net.weathercloud.app sun_cloud
info.weernieuws.app sun_cloud
nl.weerplaza.app sun_cloud
com.jrustonapps.myauroraforecast aurora
nl.droogover.app bike
nl.sneeuwhoogte.android snowflake
co.windyapp.android wind
cz.ackee.ventusky wind
"""


def drawn():
    """Every app with the name of its drawing, and the drawings that are new, each a list of (width, path)."""
    apps, new = {}, {}
    for line in APPS.strip().splitlines():
        if line.startswith("#"):
            continue
        app, sign = line.split()
        if app in apps:
            raise ValueError(f"{app} is there twice")
        if sign[0] == "@":
            apps[app] = sign[1:]
            continue
        around, _, text = sign.rpartition(":") if sign[0] != "=" else ("", "", sign[1:])
        if sign[0] == "=":
            if len(text) == 4:
                lines = word(text[:2], 42, 24, 150, 84) + word(text[2:], 42, 108, 150, 168)
            else:
                lines = word(text, *{1: (52, 30, 140, 162), 2: (26, 42, 166, 150), 3: (18, 50, 174, 142)}[len(text)], between=0.62 if len(text) == 3 else 0.42)
            paths, name = [(10 if len(text) == 3 else 12, p) for p in lines], "letters_" + text.lower()
        elif around:
            outside, *box = AROUND[around]
            tight = len(text) > (1 if around in ("shield", "sim") else 2)
            # One letter stays narrow where there is room for more of them.
            if around in ("tv", "news", "shield", "sim") and len(text) == 1:
                middle = (box[0] + box[2]) / 2
                box[0], box[2] = middle - 20, middle + 20
            paths, name = [(12, p) for p in outside] + [(8 if tight else 10, p) for p in word(text, *box, between=0.7 if tight else 0.42)], f"{around}_{text.lower()}"
        else:
            paths, name = [(12, p) for p in SIGNS[sign]], sign
        apps[app] = "own_" + name
        new["own_" + name] = paths
    return apps, new
