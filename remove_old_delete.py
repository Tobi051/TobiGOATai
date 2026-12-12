import pathlib, shutil
p = pathlib.Path("app/src/main/java/de/du/tobigoatai/NewSettingsScreen.kt")
lines = p.read_text().splitlines(keepends=True)
c = next((i for i,l in enumerate(lines) if ".clickable { confirmDelete = true }" in l), None)
if c is None:
    print("Anker nicht gefunden"); raise SystemExit(1)
start = next((i for i in range(c,0,-1) if "background(Color(0xFF2A1215))" in lines[i]), None)
if start is None:
    print("Blockanfang nicht gefunden"); raise SystemExit(1)
end = next((i for i in range(c+1,len(lines)) if lines[i].strip()=="}"), None)
if end is None:
    print("Blockende nicht gefunden"); raise SystemExit(1)
if start > 0 and "Spacer(Modifier.height(12.dp))" in lines[start-1]:
    start -= 1
shutil.copy(p, str(p) + ".before-old-delete-removal")
del lines[start:end+1]
p.write_text("".join(lines))
print("entfernt Zeilen", start+1, "bis", end+1)
