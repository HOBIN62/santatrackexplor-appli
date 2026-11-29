"""Copie les images de l'appli Android vers l'appli iPhone (ios/)."""
import os, shutil, re, subprocess
from PIL import Image
R = "/home/claude/ste/app"
DST = f"{R}/ios/SantaTrackExplor/Ressources/Images"
os.makedirs(DST, exist_ok=True)
def cp(src, nom):
    shutil.copy(src, f"{DST}/{nom}")
st = f"{R}/santa-tracker/src/main/res"
for n in ["countdown_box_end", "countdown_box_middle", "google_logo", "santatracker_logo_startup",
          "santa_arm", "santa_body", "village_bg_countdown", "locked"]:
    cp(f"{st}/drawable-xxhdpi/{n}.webp", f"{n}@3x.webp")
for n in ["village_bg_launch", "cloud", "plane", "tracker_card_bg", "android_game_cards_track_santa",
          "android_game_cards_track_santa_no_arrow", "android_video_cards_carpool",
          "android_video_cards_office_prank", "android_video_cards_santas_back", "locked_layer"]:
    cp(f"{st}/drawable-nodpi/{n}.webp", f"{n}.webp")
cp(f"{R}/common/src/main/res/drawable-xxhdpi/ornament.webp", "ornament@3x.webp")
tr = f"{R}/tracker/src/main/res/drawable-xxhdpi"
for n in ["follow_santa", "avatar_santa", "avatar_natgeo", "avatar_video", "avatar_photo"] + \
         [f"marker_santa_presents{i}" for i in range(1, 9)] + \
         [f"santa_{d}" for d in "n ne e se s sw w nw".split()]:
    cp(f"{tr}/{n}.webp", f"{n}@3x.webp")
# bouton rouge (9-patch) : on enlève le bord de 1 px
im = Image.open(f"{st}/drawable-xxhdpi/track_santa_btn.9.png").convert("RGBA")
im.crop((1, 1, im.width - 1, im.height - 1)).save(f"{DST}/track_santa_btn@3x.png")
print("bouton", im.size)
# vecteurs Android -> PNG
def vecteur(src, nom, echelle=3, couleur=None):
    x = open(src).read()
    vw = float(re.search(r'viewportWidth="([\d.]+)"', x).group(1)); vh = float(re.search(r'viewportHeight="([\d.]+)"', x).group(1))
    w = float(re.search(r'android:width="([\d.]+)dp"', x).group(1)); h = float(re.search(r'android:height="([\d.]+)dp"', x).group(1))
    paths = re.findall(r'<path[^>]*?/>', x, re.S)
    svg = [f'<svg xmlns="http://www.w3.org/2000/svg" width="{w*echelle}" height="{h*echelle}" viewBox="0 0 {vw} {vh}">']
    for p in paths:
        d = re.search(r'pathData="([^"]+)"', p).group(1)
        c = re.search(r'fillColor="([^"]+)"', p)
        c = couleur or (c.group(1) if c else "#ffffff")
        if c.startswith("@") or c.startswith("?"): c = couleur or "#ffffff"
        svg.append(f'<path d="{d}" fill="{c}"/>')
    svg.append("</svg>")
    open("/tmp/v.svg", "w").write("".join(svg))
    subprocess.run(["rsvg-convert", "/tmp/v.svg", "-o", f"{DST}/{nom}@{echelle}x.png"], check=True)
td = f"{R}/tracker/src/main/res/drawable"
vecteur(f"{td}/marker_pin.xml", "marker_pin")
vecteur(f"{td}/marker_pin_active.xml", "marker_pin_active")
vecteur(f"{td}/ic_arrival.xml", "ic_arrival", couleur="#ffffff")
vecteur(f"{td}/ic_weather.xml", "ic_weather", couleur="#ffffff")
vecteur(f"{td}/ic_arrow_upward.xml", "ic_arrow_upward", couleur="#ffffff")
print(len(os.listdir(DST)), "images")
