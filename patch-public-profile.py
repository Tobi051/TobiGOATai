from pathlib import Path
p = Path('app/src/main/java/de/du/tobigoatai/ProfileScreen.kt')
c = p.read_text()
if 'PUBLIC_PROFILE_PLAYLISTS_V1' in c:
    raise SystemExit('bereits vorhanden')
anchor = '''            }
        }
    }
}
@Composable
private fun ProfileNumber'''
block = '''                val playlists = data.optJSONArray("playlists")

                Text(
                    "Playlists",
                    modifier = Modifier.padding(top = 20.dp),
                    style = MaterialTheme.typography.titleMedium
                )

                if (playlists == null || playlists.length() == 0) {
                    Text("Keine sichtbaren Playlists.")
                } else {
                    for (i in 0 until playlists.length()) {
                        val item = playlists.optJSONObject(i) ?: continue
                        val name = item.optString("name").ifBlank {
                            item.optString("title").ifBlank { "Playlist" }
                        }
                        Text(name, modifier = Modifier.padding(vertical = 6.dp))
                    }
                }
            }
        }
    }
}
// PUBLIC_PROFILE_PLAYLISTS_V1
@Composable
private fun ProfileNumber'''
if anchor not in c:
    raise SystemExit('Anker nicht gefunden')
c = c.replace(anchor, block, 1)
p.write_text(c)
print('Playlists in PublicProfileScreen eingefuegt.')
