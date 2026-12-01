#!/usr/bin/env python3
"""Icône, écran de démarrage et visuels de Planches et boulons, dessinés en SVG puis rendus par Chromium.

    python3 outils/icone.py     # régénère les icônes Android et iOS (déterministe)

L'icône est Toki, le pic-vert menuisier mascotte (le même dessin que dans le jeu, voir
ui/components/Mascot.kt) : pas de texte, lisible à 48 px (calotte rouge, long bec). La variante de fin
d'année lui noue une écharpe rayée et pose une étoile sur sa huppe.
"""
import json
import pathlib
import subprocess
import sys
import tempfile

from PIL import Image

ROOT = pathlib.Path(__file__).resolve().parent.parent
RES = ROOT / "androidApp/src/main/res"
IOS = ROOT / "iosApp/iosApp/Assets.xcassets"
VITRINE = ROOT / "vitrine"

INK = "#4A2B1A"
GREEN = "#6DAF3B"
GREEN_DARK = "#3E7A1E"
BELLY = "#E9E6A6"
RED = "#D9423B"
BEAK = "#E7B53C"
BEAK_DARK = "#9C6D0E"
LEATHER = "#A8683A"
LEATHER_DARK = "#6E3F1E"
STEEL = "#A7B0B9"
SUN = "#FFC53D"
ACTION = "#0E9384"
ACTION_LIGHT = "#3CC9B8"
SAND = "#F7EAD2"


def toki(saison: bool = False) -> str:
    """Toki dans un repère de 100 x 100 (mêmes cotes que Mascot.kt, humeur joyeuse)."""
    corps = (
        '<ellipse cx="50" cy="94" rx="28" ry="4" fill="#301808" opacity=".2"/>'
        f'<path d="M36 78L24 95L44 86Z" fill="{GREEN_DARK}"/>'
        f'<path d="M42 84V92L46 93M56 84V92L60 93" stroke="{BEAK}" stroke-width="2.600" fill="none" stroke-linecap="round"/>'
        f'<ellipse cx="51" cy="63" rx="26" ry="27" fill="{GREEN_DARK}"/>'
        f'<ellipse cx="51" cy="63" rx="24" ry="25" fill="{GREEN}"/>'
        f'<ellipse cx="55" cy="68" rx="15" ry="18" fill="{BELLY}"/>'
        f'<path d="M38 58L70 58L67 86Q54 90 41 86Z" fill="{LEATHER}" stroke="{LEATHER_DARK}" stroke-width="1.600"/>'
        f'<path d="M38 58L46 46M70 58L64 46" stroke="{LEATHER_DARK}" stroke-width="1.800" stroke-linecap="round"/>'
        f'<rect x="45" y="68" width="18" height="11" rx="2.500" fill="{LEATHER_DARK}"/>'
        f'<rect x="48" y="61" width="3.500" height="12" rx="1" fill="{SUN}"/>'
        f'<path d="M49.700 59.500V61.500" stroke="{INK}" stroke-width="2" stroke-linecap="round"/>'
        f'<path d="M57 62V72" stroke="{STEEL}" stroke-width="2.600" stroke-linecap="round"/>'
        f'<circle cx="57" cy="61" r="2.600" fill="{STEEL}"/><circle cx="57" cy="60" r="1.200" fill="{LEATHER}"/>'
        f'<ellipse cx="31" cy="63" rx="9" ry="15" fill="{GREEN_DARK}"/>'
        f'<ellipse cx="31" cy="62.500" rx="7.500" ry="13" fill="{GREEN}"/>'
        f'<path d="M27 58L33 70" stroke="{GREEN_DARK}" stroke-width="1.400" stroke-linecap="round"/>'
    )
    tete = (
        f'<ellipse cx="50" cy="30" rx="19" ry="18" fill="{GREEN_DARK}"/>'
        f'<ellipse cx="50" cy="30" rx="17" ry="16" fill="{GREEN}"/>'
        f'<path d="M34 24Q44 4 64 16L58 22Q46 16 34 24Z" fill="{RED}"/>'
        f'<path d="M41 14L36 6" stroke="{RED}" stroke-width="3.400" stroke-linecap="round"/>'
        f'<path d="M64 27L91 31L64 36Z" fill="{BEAK}" stroke="{BEAK_DARK}" stroke-width="1.200" stroke-linejoin="round"/>'
        '<circle cx="54" cy="28" r="6.500" fill="#fff"/>'
        f'<circle cx="55.500" cy="28" r="3.400" fill="{INK}"/><circle cx="54.500" cy="26.800" r="1.200" fill="#fff"/>'
        '<circle cx="47" cy="35" r="3" fill="#FF7A6B" opacity=".33"/>'
    )
    fete = ""
    if saison:
        fete = (
            '<rect x="35" y="43" width="31" height="7" rx="3.500" fill="#AE1D24"/>'
            '<rect x="56" y="46" width="7" height="15" rx="2" fill="#AE1D24"/>'
            '<path d="M41 43V50M47 43V50M53 43V50M59 43V50M56 53H63M56 57H63" stroke="#FFF3C4" stroke-width="1.800"/>'
            f'<path d="M35 1.500L36.300 4.600L39.600 4.900L37.100 7.100L37.900 10.300L35 8.600L32.100 10.300L32.900 7.100L30.400 4.900L33.700 4.600Z" fill="{SUN}"/>'
        )
    return corps + tete + fete


def fond(shape: str) -> str:
    """Fond turquoise en dégradé, avec un halo clair derrière Toki."""
    return (
        '<defs><radialGradient id="g" cx="50%" cy="42%" r="70%">'
        f'<stop offset="0" stop-color="{ACTION_LIGHT}"/><stop offset="1" stop-color="{ACTION}"/></radialGradient></defs>'
        + shape
    )


def svg(inner: str) -> str:
    return f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100">{inner}</svg>'


def pose(scale: float, saison: bool = False, dy: float = 0.0) -> str:
    """Toki centré, à l'échelle [scale] du canevas."""
    off = 50 * (1 - scale)
    return f'<g transform="translate({off} {off + dy}) scale({scale})">{toki(saison)}</g>'


def icone(saison: bool = False) -> str:
    return svg(fond('<rect width="100" height="100" rx="22" fill="url(#g)"/>') + pose(0.86, saison, 1.5))


def premier_plan() -> str:
    """Icône adaptative : Toki dans la zone sûre (66 % du canevas), fond fourni par le système."""
    return svg(pose(0.56, dy=0.8))


def arriere_plan() -> str:
    return svg(fond('<rect width="100" height="100" fill="url(#g)"/>'))


def demarrage() -> str:
    """Écran de démarrage du système : Toki seul, dans le disque central du canevas."""
    return svg(pose(0.5, dy=0.8))


def plein(inner_scale: float = 0.78) -> str:
    """Icône iOS : carré plein (le système arrondit les coins)."""
    return svg(fond('<rect width="100" height="100" fill="url(#g)"/>') + pose(inner_scale, dy=1.5))


def rendre(jobs: list[tuple[str, int, pathlib.Path]]) -> None:
    with tempfile.TemporaryDirectory() as tmp:
        plan = []
        for i, (markup, size, out) in enumerate(jobs):
            plan.append({"svg": markup, "taille": size, "sortie": f"{tmp}/{i}.png"})
        spec = pathlib.Path(tmp) / "travaux.json"
        spec.write_text(json.dumps(plan))
        subprocess.run(["node", str(ROOT / "outils/rendre.js"), str(spec)], check=True)
        for i, (_, _, out) in enumerate(jobs):
            out.parent.mkdir(parents=True, exist_ok=True)
            image = Image.open(f"{tmp}/{i}.png").convert("RGBA")
            if out.suffix == ".webp":
                image.save(out, "WEBP", quality=92, method=6)
            elif out.name.startswith("AppIcon"):
                flat = Image.new("RGB", image.size, ACTION)
                flat.paste(image, mask=image.split()[3])
                flat.save(out, "PNG", optimize=True)
            else:
                image.save(out, "PNG", optimize=True)


DENSITIES = {"mdpi": 1, "hdpi": 1.5, "xhdpi": 2, "xxhdpi": 3, "xxxhdpi": 4}

if __name__ == "__main__":
    jobs = []
    for name, k in DENSITIES.items():
        jobs.append((premier_plan(), round(108 * k), RES / f"mipmap-{name}/ic_launcher_foreground.webp"))
        jobs.append((demarrage(), round(288 * k), RES / f"drawable-{name}/splash_icon.webp"))
    jobs.append((plein(), 1024, IOS / "AppIcon.appiconset/AppIcon-512@2x.png"))
    for i, size in enumerate((200, 400, 600), start=1):
        jobs.append((svg(pose(0.9)), size, IOS / f"Splash.imageset/splash-{i}x.png"))
    jobs.append((icone(), 512, VITRINE / "icone-512.png"))
    jobs.append((icone(), 48, VITRINE / "icone-48.png"))
    jobs.append((icone(saison=True), 512, VITRINE / "icone-saison-512.png"))
    jobs.append((icone(saison=True), 48, VITRINE / "icone-saison-48.png"))
    rendre(jobs)
    print(f"{len(jobs)} images écrites")
