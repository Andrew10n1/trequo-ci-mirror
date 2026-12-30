#!/bin/bash
# (Re-)download the VAEP training corpus: StatsBomb Open Data, FIFA World
# Cup 2018 (competition 43, season 3), all 64 matches, into
# data/statsbomb-open-data/data/ (the open-data repo layout, so
# socceraction's StatsBombLoader(getter="local") reads it directly).
# Licence: StatsBomb Public Data User Agreement (NOT a CC licence --
# corrected 5 Dec 2026 ~11:20 CET) -- personal/research use only,
# attribution to StatsBomb. ~180 MB. Run from the analysis-vaep directory.
set -e
cd "$(dirname "$0")"
ROOT=data/statsbomb-open-data/data
mkdir -p "$ROOT/matches/43" "$ROOT/events" "$ROOT/lineups"
BASE=https://raw.githubusercontent.com/statsbomb/open-data/master/data
curl -sfL --max-time 60 -o "$ROOT/competitions.json" "$BASE/competitions.json"
curl -sfL --max-time 60 -o "$ROOT/matches/43/3.json" "$BASE/matches/43/3.json"
python3 -c "
import json
games = json.load(open('$ROOT/matches/43/3.json'))
print('games:', len(games))
open('$ROOT/../wc2018-ids.txt', 'w').write('\n'.join(str(g['match_id']) for g in games))
"
while read -r id; do
  [ -f "$ROOT/events/$id.json" ] || \
    curl -sfL --max-time 60 -o "$ROOT/events/$id.json" "$BASE/events/$id.json"
done < "$ROOT/../wc2018-ids.txt"
echo "event files: $(ls "$ROOT/events" | wc -l) (expect 64)"
du -sh "$ROOT"
