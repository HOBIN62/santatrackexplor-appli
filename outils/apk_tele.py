"""SantaTrackExplor : tire le fichier télé (SantaTrackExplor-TV.apk) de l'appli complète.

La télé n'affiche que le compte à rebours et le suivi : on retire les jeux du site, les images
des cartes postales, le spectacle du téléphone et les bibliothèques des émulateurs (x86), puis on
dépose le repère « edition_tele » lu par Tele.kt. Même appli, même version : à signer ensuite avec
la même clé que l'appli du téléphone.

    python outils/apk_tele.py SantaTrackExplor.apk SantaTrackExplor-TV.apk
"""
import sys
import zipfile

GARDER = {'assets/noel/st/v2026/img/menu-tracker.png', 'assets/cartes/cartes.json'}
RETIRER = ('assets/noel/', 'assets/cartes/', 'assets/decollage/', 'lib/x86/', 'lib/x86_64/', 'META-INF/')


def garder(nom):
    if nom in GARDER:
        return True
    if nom.startswith('META-INF/'):
        # seule l'ancienne signature part
        return not nom.upper().endswith(('.SF', '.RSA', '.DSA', '.EC', 'MANIFEST.MF'))
    return not nom.startswith(RETIRER)


def ecrire(sortie, info, donnees):
    n = zipfile.ZipInfo(info.filename, (1981, 1, 1, 1, 1, 2))
    n.compress_type = info.compress_type
    n.external_attr = info.external_attr
    if info.compress_type == zipfile.ZIP_STORED:
        # Android lit ces fichiers directement : ils doivent être alignés
        pas = 16384 if info.filename.endswith('.so') else 4
        debut = sortie.fp.tell() + 30 + len(info.filename.encode('utf-8'))
        manque = -debut % pas
        if manque:
            while manque < 6:
                manque += pas
            # champ d'alignement d'Android (0xd935)
            n.extra = b'\x35\xd9' + (manque - 4).to_bytes(2, 'little') + pas.to_bytes(2, 'little') + b'\0' * (manque - 6)
    sortie.writestr(n, donnees)


def main(entree, sortie):
    with zipfile.ZipFile(entree) as e, zipfile.ZipFile(sortie, 'w', zipfile.ZIP_DEFLATED) as s:
        noms = set(e.namelist())
        absents = GARDER - noms
        if absents:
            sys.exit('fichiers attendus absents : %s' % ', '.join(sorted(absents)))
        for info in e.infolist():
            if garder(info.filename):
                ecrire(s, info, e.read(info))
        ecrire(s, zipfile.ZipInfo('assets/edition_tele'), b'tele\n')


if __name__ == '__main__':
    if len(sys.argv) != 3:
        sys.exit(__doc__)
    main(sys.argv[1], sys.argv[2])
