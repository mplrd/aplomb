#!/usr/bin/env python3
"""Dépouille les traces du prototype magnétomètre.

    python proto/magnetometre/depouille.py traces/*.csv

Répond aux cinq questions du point de bascule (docs/ROADMAP.md) à partir des
traces au format M7.2, et rien de plus. Il ne détecte pas les montants : il
mesure ce que le signal permettrait de détecter.

Jetable avec le prototype. Le banc de mesure durable est `tool/rejoue_trace.dart`
(lot 0), qui fera passer une trace dans les algorithmes Dart réels — ce script
ne les implémente pas, exprès : régler un seuil ici reviendrait à le régler
avant d'avoir l'algorithme qu'il gouverne.

Bibliothèque standard uniquement.
"""

import csv
import math
import statistics
import sys
from collections import defaultdict
from pathlib import Path

# La console Windows est en cp1252 : sans ça, le premier accent de la sortie
# lève UnicodeEncodeError et le dépouillement s'arrête au milieu d'un tableau.
# `errors="replace"` plutôt que `strict` — un caractère de remplacement dans un
# libellé vaut mieux qu'un résumé perdu.
if hasattr(sys.stdout, "reconfigure"):
    sys.stdout.reconfigure(encoding="utf-8", errors="replace")

# Le seuil de M4.5 est « de l'ordre de trois écarts types ». On ne le fixe pas
# ici — on affiche le rapport signal/bruit et on laisse la lecture se faire
# contre ce repère.
K_SIGMA = 3.0


def lire(chemin):
    """Rend les échantillons magnéto d'une trace, groupés par note d'opérateur.

    Le fichier porte les trois capteurs mêlés, dans leur ordre d'arrivée : c'est
    la forme réelle du flux, et celle que le rejeu doit retrouver.
    """
    normes = []          # (t_ns, norme, note)
    par_capteur = defaultdict(int)

    with open(chemin, newline="", encoding="utf-8") as f:
        for ligne in csv.DictReader(f):
            capteur = ligne["capteur"]
            par_capteur[capteur] += 1
            if capteur != "magneto_uncal":
                continue
            x, y, z = float(ligne["x"]), float(ligne["y"]), float(ligne["z"])
            normes.append(
                (int(ligne["t_ns"]), math.sqrt(x * x + y * y + z * z), ligne["note"].strip())
            )

    return normes, par_capteur


def cadence(normes):
    """Cadence réelle, mesurée — question 1.

    On rend aussi le pire écart entre deux échantillons consécutifs. Une cadence
    moyenne correcte peut cacher des trous, et un filtre écrit en supposant un
    pas constant se casse précisément dessus.
    """
    if len(normes) < 2:
        return None, None, None

    ecarts = [
        (normes[i][0] - normes[i - 1][0]) / 1e9
        for i in range(1, len(normes))
        if normes[i][0] > normes[i - 1][0]
    ]
    if not ecarts:
        return None, None, None

    moyen = statistics.fmean(ecarts)
    return 1.0 / moyen, max(ecarts) * 1000, statistics.median(ecarts) * 1000


def segments(normes):
    """Découpe la trace en segments de note constante.

    C'est tout l'intérêt d'une note tenue comme un état plutôt que posée comme
    un marqueur : sans segments, il n'y a rien à comparer.
    """
    blocs = []
    for t, n, note in normes:
        if blocs and blocs[-1]["note"] == note:
            blocs[-1]["normes"].append(n)
            blocs[-1]["fin"] = t
        else:
            blocs.append({"note": note, "normes": [n], "debut": t, "fin": t})
    return blocs


def resume(chemin):
    normes, par_capteur = lire(chemin)
    print(f"\n{'=' * 72}\n{Path(chemin).name}\n{'=' * 72}")

    if not normes:
        print("  Aucun échantillon magneto_uncal. Rien à dépouiller.")
        return

    total = par_capteur.get("magneto_uncal", 0)
    duree = (normes[-1][0] - normes[0][0]) / 1e9
    hz, pire_ms, median_ms = cadence(normes)

    print(f"\n1. ACQUISITION")
    print(f"   durée                {duree:.1f} s")
    print(f"   échantillons magnéto {total}")
    for c in ("accel", "gyro"):
        if par_capteur.get(c):
            print(f"   {c:20} {par_capteur[c]}")
    if hz:
        print(f"   cadence réelle       {hz:.1f} Hz  (pas médian {median_ms:.1f} ms)")
        print(f"   pire trou            {pire_ms:.1f} ms", end="")
        # Le repère qui compte pour M8.1 : au-delà de 20 ms de pas, on est
        # sous 50 Hz, donc sous Nyquist pour le 50 Hz du réseau. Ça ne change
        # rien à la décision — M8.1 est un refus définitif — mais ça se
        # constate plutôt que de se supposer.
        print("  <- trou franc" if pire_ms > 3 * median_ms else "")

    blocs = segments(normes)
    par_note = defaultdict(list)
    for b in blocs:
        par_note[b["note"] or "(sans note)"].extend(b["normes"])

    print(f"\n2. NOTES D'OPÉRATEUR")
    if set(par_note) == {"(sans note)"}:
        print("   AUCUNE. Cette trace ne prouve rien (M7.2) : elle n'a pas de")
        print("   vérité terrain. Refaire le relevé en annotant.")
        return

    for note, valeurs in sorted(par_note.items()):
        print(f"   {note:16} {len(valeurs):6} éch.  "
              f"med {statistics.median(valeurs):7.2f} µT  "
              f"min {min(valeurs):7.2f}  max {max(valeurs):7.2f}")

    # Le bruit se mesure là où l'opérateur a déclaré qu'il n'y a rien. C'est la
    # seule référence honnête : un écart type calculé sur toute la trace inclut
    # les anomalies qu'on cherche à détecter et gonfle le plancher.
    calme = par_note.get("rien")
    print(f"\n3. BRUIT ET RAPPORT SIGNAL/BRUIT")
    if not calme or len(calme) < 30:
        print("   Pas de segment « rien » exploitable (30 échantillons minimum).")
        print("   Le bruit de fond n'est mesuré par rien — question 5 sans réponse.")
        return

    sigma = statistics.pstdev(calme)
    base = statistics.median(calme)
    print(f"   référence « rien »   {base:.2f} µT")
    print(f"   sigma du bruit       {sigma:.3f} µT")
    print(f"   seuil à {K_SIGMA:.0f} sigma      {K_SIGMA * sigma:.3f} µT  (M4.5)")

    if sigma < 1e-6:
        print("   sigma nul — capteur figé ou trace tronquée. À vérifier.")
        return

    print()
    for note, valeurs in sorted(par_note.items()):
        if note in ("rien", "(sans note)"):
            continue
        # L'anomalie se compte en écart maximal à la référence, dans les deux
        # sens : un objet ferromagnétique peut renforcer comme affaiblir la
        # composante mesurée selon son orientation.
        amplitude = max(abs(v - base) for v in valeurs)
        snr = amplitude / sigma
        verdict = (
            "franchement au-dessus" if snr >= 10
            else "exploitable" if snr >= K_SIGMA
            else "DANS LE BRUIT"
        )
        print(f"   {note:16} écart max {amplitude:7.2f} µT  "
              f"= {snr:6.1f} sigma  -> {verdict}")

    print(f"\n4. CE QUE CETTE TRACE NE DIT PAS")
    print("   La portée (question 4) et l'entraxe (M4.7) demandent des relevés")
    print("   dédiés : ce résumé ne les infère pas d'un balayage libre.")


def main(argv):
    if len(argv) < 2:
        print(__doc__)
        return 1
    for chemin in argv[1:]:
        resume(chemin)
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
