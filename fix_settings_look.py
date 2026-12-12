import pathlib, shutil
p = pathlib.Path("app/src/main/java/de/du/tobigoatai/NewSettingsScreen.kt")
lines = p.read_text().splitlines(keepends=True)
idx = [i for i,l in enumerate(lines) if "AccountExtrasSection(" in l]
if not idx:
    print("nichts zu entfernen"); raise SystemExit(0)
shutil.copy(p, str(p) + ".before-remove-extras")
for i in reversed(idx):
    del lines[i]
p.write_text("".join(lines))
print("entfernt", len(idx), "Zeile(n)")
