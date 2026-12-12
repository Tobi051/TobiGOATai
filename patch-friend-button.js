const fs = require('fs');
const NL = String.fromCharCode(10);
const file = 'app/src/main/java/de/du/tobigoatai/ProfileScreen.kt';
let s = fs.readFileSync(file, 'utf8');

const functionMarker = 'fun PublicProfileScreen(viewModel: ChatViewModel, targetUserId: String)';
const functionIndex = s.indexOf(functionMarker);

if (functionIndex === -1) {
  throw new Error('PublicProfileScreen nicht gefunden.');
}

if (s.includes('FriendRequestButton(viewModel = viewModel, targetUserId = targetUserId)')) {
  console.log('Der Freund-hinzufuegen-Button ist bereits vorhanden.');
  process.exit(0);
}

const songsMarker = 'val songs = data.optJSONArray("likedSongs")';
const songsIndex = s.indexOf(songsMarker, functionIndex);

if (songsIndex === -1) {
  throw new Error('likedSongs nicht gefunden.');
}

const columnMarker = 'Column(Modifier.fillMaxWidth().padding(16.dp)) {';
const columnIndex = s.indexOf(columnMarker, songsIndex);

if (columnIndex === -1) {
  throw new Error('Profil-Column nicht gefunden.');
}

const columnEnd = columnIndex + columnMarker.length;
const indent = '                ';
const insert = NL + indent + 'FriendRequestButton(' + NL +
  indent + '    viewModel = viewModel,' + NL +
  indent + '    targetUserId = targetUserId' + NL +
  indent + ')';

s = s.slice(0, columnEnd) + insert + s.slice(columnEnd);
fs.writeFileSync(file, s);

console.log('FriendRequestButton wurde in PublicProfileScreen eingefuegt.');
