#!/usr/bin/env bash
# Démarre l'appli sur un simulateur iPhone, vérifie qu'elle reste en vie et prend des captures.
set -euo pipefail
APP="$1"
OUT=captures
mkdir -p "$OUT"
DEVICE=$(xcrun simctl list devices available -j | python3 -c '
import json,sys
d=json.load(sys.stdin)["devices"]
c=[x for k,v in d.items() if "iOS" in k for x in v if x["name"].startswith("iPhone")]
print(c[-1]["udid"])')
echo "Simulateur : $DEVICE"
xcrun simctl boot "$DEVICE" || true
xcrun simctl bootstatus "$DEVICE" -b
xcrun simctl install "$DEVICE" "$APP"
xcrun simctl launch --stdout="$PWD/$OUT/sortie.txt" --stderr="$PWD/$OUT/erreurs.txt" "$DEVICE" dev.kevin.kevboulon
sleep 20
xcrun simctl io "$DEVICE" screenshot "$OUT/ios-accueil.png"
if ! xcrun simctl spawn "$DEVICE" launchctl list | grep "dev.kevin.kevboulon" >/dev/null; then
  echo "::error::L'appli iOS s'est arrêtée au démarrage"
  xcrun simctl spawn "$DEVICE" log show --last 2m --predicate 'process == "KevBoulon"' > "$OUT/journal.txt" || true
  # Le journal part aussi dans la sortie du travail : la cause se lit sans télécharger l'artefact.
  echo "--- erreurs de l'appli ---"; tail -n 80 "$OUT/erreurs.txt" 2>/dev/null || true
  echo "--- sortie de l'appli ---"; tail -n 40 "$OUT/sortie.txt" 2>/dev/null || true
  echo "--- journal système ---"
  grep -i -E "exception|fatal|abort|crash|terminat|kotlin|error" "$OUT/journal.txt" | tail -n 60 || true
  for r in "$HOME"/Library/Logs/DiagnosticReports/KevBoulon*; do
    [ -f "$r" ] || continue
    cp "$r" "$OUT/" || true
    echo "--- rapport de plantage : $r ---"; head -c 6000 "$r" || true
  done
  exit 1
fi
echo "Appli iOS démarrée et en vie."
