const fs = require('fs');
const NL = String.fromCharCode(10);
const f = 'app/src/main/java/de/du/tobigoatai/ProfileScreen.kt';
let c = fs.readFileSync(f, 'utf8');
if (c.includes('PUBLIC_PROFILE_PLAYLISTS_V1')) throw new Error('bereits vorhanden');
const anchor = ['            }', '        }', '    }', '}', '@Composable', 'private fun ProfileNumber'].join(NL);
const block = [
'                val playlists = data.optJSONArray("playlists")',
'',
'                Text(',
'                    "Playlists",',
'                    modifier = Modifier.padding(top = 20.dp),',
'                    style = MaterialTheme.typography.titleMedium',
'                )',
'',
'                if (playlists == null || playlists.length() == 0) {',
'                    Text("Keine sichtbaren Playlists.")',
'                } else {',
'                    for (i in 0 until playlists.length()) {',
'                        val item = playlists.optJSONObject(i) ?: continue',
'                        val name = item.optString("name").ifBlank {',
'                            item.optString("title").ifBlank { "Playlist" }',
'                        }',
'                        Text(name, modifier = Modifier.padding(vertical = 6.dp))',
'                    }',
'                }',
'            }',
'        }',
'    }',
'}',
'// PUBLIC_PROFILE_PLAYLISTS_V1',
'@Composable',
'private fun ProfileNumber'
].join(NL);
if (!c.includes(anchor)) throw new Error('Anker nicht gefunden');
c = c.replace(anchor, block);
fs.writeFileSync(f, c);
console.log('Playlists in PublicProfileScreen eingefuegt.');
