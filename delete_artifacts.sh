#!/bin/bash
REPO="Tobi051/TobiGOATai"
for page in 1 2; do
  curl -s -H "Authorization: Bearer $TOKEN" \
    "https://api.github.com/repos/$REPO/actions/artifacts?per_page=100&page=$page" \
  | grep -oE '"id": *[0-9]+|"created_at": *"[^"]*"' \
  | awk '/"id":/{match($0,/[0-9]+/); id=substr($0,RSTART,RLENGTH)} /"created_at":/{match($0,/"[^"]*"/); print id, substr($0,RSTART+1,RLENGTH-2)}' \
  | sort -k2,2r \
  | tail -n +2 \
  | cut -d' ' -f1 \
  | while read id; do
      curl -s -o /dev/null -w "%{http_code} " -X DELETE \
        -H "Authorization: Bearer $TOKEN" \
        "https://api.github.com/repos/$REPO/actions/artifacts/$id"
    done
done
echo "Fertig"
