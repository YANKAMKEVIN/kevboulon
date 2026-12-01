#!/usr/bin/env python3
"""Icône, écran de démarrage et visuels de Planches et boulons, dessinés en SVG puis rendus par Chromium.

    python3 outils/icone.py     # régénère les icônes Android et iOS (déterministe)

L'icône est le visage de Zémi, le minibus mascotte (le même dessin que dans le jeu, voir
ui/components/Mascot.kt) : pas de texte, lisible à 48 px. `--saison` ajoute la variante de fin d'année.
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
GLASS = "#23344A"
BODY = "#FFC62E"
BODY_DARK = "#C98A06"
ACTION = "#0E9384"
ACTION_LIGHT = "#3CC9B8"
SAND = "#F7EAD2"


def zemi(saison: bool = False) -> str:
    """Zémi dans un repère de 100 x 100 (mêmes cotes que Mascot.kt, humeur joyeuse)."""
    bundles = (
        '<rect x="24" y="9" width="20" height="15" rx="5" fill="#45ADF7"/>'
        '<rect x="42" y="4" width="22" height="20" rx="6" fill="#F06BB0"/>'
        '<rect x="62" y="11" width="15" height="13" rx="5" fill="#1E9450"/>'
        f'<path d="M26 16H42M53 5V23" stroke="{INK}" stroke-width="1.6" stroke-linecap="round"/>'
    )
    if saison:
        bundles = (
            '<rect x="24" y="9" width="20" height="15" rx="3" fill="#AE1D24"/>'
            '<rect x="42" y="4" width="22" height="20" rx="3" fill="#1E9450"/>'
            '<rect x="62" y="11" width="15" height="13" rx="3" fill="#F06BB0"/>'
            '<path d="M34 9V24M24 16H44M53 4V24M42 13H64M69.500 11V24M62 17H77" stroke="#FFF3C4" stroke-width="2.200"/>'
            '<path d="M49 4c-3-5-9-1-4 1.500M57 4c3-5 9-1 4 1.500" stroke="#FFF3C4" stroke-width="2" fill="none" stroke-linecap="round"/>'
        )
    eyes = "".join(
        f'<circle cx="{x}" cy="67" r="9.500" fill="{BODY_DARK}"/><circle cx="{x}" cy="67" r="8" fill="#fff"/>'
        f'<circle cx="{x}" cy="67" r="4.200" fill="{INK}"/><circle cx="{x - 1.6}" cy="65.200" r="1.500" fill="#fff"/>'
        for x in (30, 70)
    )
    garland = ""
    if saison:
        garland = "".join(
            f'<circle cx="{22 + i * 8}" cy="{55.8 + (1.6 if i % 2 else 0)}" r="1.700" fill="{c}"/>'
            for i, c in enumerate(("#F06BB0", "#FFF3C4", "#45ADF7", "#FFF3C4", "#F07A1C", "#FFF3C4", "#3CC9B8", "#FFF3C4"))
        )
    return (
        '<ellipse cx="50" cy="92.500" rx="36" ry="4.500" fill="#301808" opacity=".2"/>'
        f'<rect x="20" y="78" width="14" height="13" rx="4" fill="{GLASS}"/><rect x="66" y="78" width="14" height="13" rx="4" fill="{GLASS}"/>'
        + bundles
        + f'<rect x="18" y="22" width="64" height="5" rx="2.500" fill="{INK}"/>'
        f'<rect x="12" y="25" width="76" height="62" rx="16" fill="{BODY_DARK}"/>'
        f'<rect x="14.500" y="27.500" width="71" height="55" rx="14" fill="{BODY}"/>'
        '<rect x="19" y="30.500" width="30" height="3" rx="1.500" fill="#fff" opacity=".35"/>'
        f'<rect x="20" y="34" width="60" height="21" rx="8" fill="{GLASS}"/>'
        '<path d="M29 51L40 38" stroke="#fff" stroke-width="3.500" stroke-linecap="round" opacity=".3"/>'
        '<path d="M37 51L46 40" stroke="#fff" stroke-width="2" stroke-linecap="round" opacity=".2"/>'
        + garland
        + eyes
        + f'<path d="M43 68Q50 76 57 68" stroke="{INK}" stroke-width="2.800" fill="none" stroke-linecap="round"/>'
        f'<rect x="15" y="80" width="70" height="6.500" rx="3.200" fill="{INK}"/>'
    )


def fond(shape: str) -> str:
    """Fond turquoise en dégradé, avec un halo clair derrière Zémi."""
    return (
        '<defs><radialGradient id="g" cx="50%" cy="42%" r="70%">'
        f'<stop offset="0" stop-color="{ACTION_LIGHT}"/><stop offset="1" stop-color="{ACTION}"/></radialGradient></defs>'
        + shape
    )


def svg(inner: str) -> str:
    return f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100">{inner}</svg>'


def pose(scale: float, saison: bool = False, dy: float = 0.0) -> str:
    """Zémi centré, à l'échelle [scale] du canevas."""
    off = 50 * (1 - scale)
    return f'<g transform="translate({off} {off + dy}) scale({scale})">{zemi(saison)}</g>'


def icone(saison: bool = False) -> str:
    return svg(fond('<rect width="100" height="100" rx="22" fill="url(#g)"/>') + pose(0.86, saison, 1.5))


def premier_plan() -> str:
    """Icône adaptative : Zémi dans la zone sûre (66 % du canevas), fond fourni par le système."""
    return svg(pose(0.56, dy=0.8))


def arriere_plan() -> str:
    return svg(fond('<rect width="100" height="100" fill="url(#g)"/>'))


def demarrage() -> str:
    """Écran de démarrage du système : Zémi seul, dans le disque central du canevas."""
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
