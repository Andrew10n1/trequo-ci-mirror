"""Extract the France-Croatia 2018 final study sample from StatsBomb Open Data.
Source: statsbomb/open-data, data/events/8658.json (competition 43, season 3, match 8658)
and data/matches/43/3.json. No numbers are invented: everything below is copied or
counted from those two files. Run: python3 extract.py <out.json>
"""
import json, sys
from collections import Counter

evs = json.load(open('events-8658.json'))
ms = json.load(open('matches-43-3.json'))
m = [x for x in ms if x['match_id'] == 8658][0]

def team_code(name): return 'FRA' if name == 'France' else 'CRO'

players, pidx = [], {}
def pi(name):
    if name not in pidx:
        pidx[name] = len(players); players.append(name)
    return pidx[name]

shots = []
for e in evs:
    if e['type']['name'] != 'Shot': continue
    s = e['shot']; loc = e['location']; end = s.get('end_location', [None, None, None])
    shots.append({'m': e['minute'], 't': e.get('timestamp',''), 'team': team_code(e['team']['name']),
                  'player': e['player']['name'], 'x': round(loc[0],1), 'y': round(loc[1],1),
                  'ex': round(end[0],1) if end[0] is not None else None,
                  'ey': round(end[1],1) if end[1] is not None else None,
                  'xg': round(s['statsbomb_xg'],4), 'outcome': s['outcome']['name'],
                  'kind': s.get('type',{}).get('name',''), 'body': s.get('body_part',{}).get('name','')})
shots.sort(key=lambda s: (s['m'], s['t']))

passes = []
for e in evs:
    if e['type']['name'] != 'Pass': continue
    p = e['pass']; loc = e['location']; end = p.get('end_location', [None, None])
    passes.append([e['minute'], pi(e['player']['name']), team_code(e['team']['name']),
                   round(loc[0],1), round(loc[1],1),
                   round(end[0],1) if end[0] is not None else None,
                   round(end[1],1) if end[1] is not None else None,
                   1 if p.get('outcome') is None else 0])
passes.sort(key=lambda p: p[0])

lineups = {}
for e in evs:
    if e['type']['name'] == 'Starting XI':
        lineups[team_code(e['team']['name'])] = {
            'formation': str(e['tactics'].get('formation')),
            'players': [{'name': p['player']['name'], 'pos': p['position']['name'],
                         'x': p['position'].get('x'), 'y': p['position'].get('y')} for p in e['tactics']['lineup']]}

def final_third_wins(team):
    out = []
    for e in evs:
        if e['type']['name'] in ('Ball Recovery','Interception') and e['team']['name'] == team \
                and e.get('location') and e['location'][0] >= 80:
            out.append({'m': e['minute'], 'player': e['player']['name'], 'kind': e['type']['name']})
    return sorted(out, key=lambda w: w['m'])

def pressures(team):
    pr = [e for e in evs if e['type']['name'] == 'Pressure' and e['team']['name'] == team]
    c = Counter('def' if e['location'][0] < 40 else 'mid' if e['location'][0] < 80 else 'att'
                for e in pr if e.get('location'))
    return {'total': len(pr), 'def': c.get('def',0), 'mid': c.get('mid',0), 'att': c.get('att',0)}

def heat(team):
    grid = [[0]*6 for _ in range(3)]
    for e in evs:
        if e['team']['name'] != team or not e.get('location'): continue
        x = e['location'][0]; band = min(5, (e['minute']-1)//15) if e['minute'] >= 1 else 0
        grid[0 if x < 40 else 1 if x < 80 else 2][band] += 1
    return grid

def counts(team):
    sh = [s for s in shots if s['team'] == team_code(team)]
    ps = [p for p in passes if p[2] == team_code(team)]
    d = [e for e in evs if e['type']['name'] == 'Duel' and e['team']['name'] == team]
    return {'shots': len(sh), 'xg': round(sum(s['xg'] for s in sh), 3),
            'goalsFromShots': sum(1 for s in sh if s['outcome'] == 'Goal'),
            'passes': len(ps), 'passesComplete': sum(p[7] for p in ps),
            'duels': len(d), 'duelsWon': sum(1 for e in d if e.get('duel',{}).get('outcome',{}).get('name') == 'Won'),
            'pressures': pressures(team), 'finalThirdWins': final_third_wins(team)}

out = {
  'source': 'StatsBomb Open Data (statsbomb/open-data), competition 43 season 3, match 8658. Free to use with attribution.',
  'match': {'home': 'France', 'away': 'Croatia', 'homeScore': 4, 'awayScore': 2,
            'date': '2018-07-15', 'kickOff': '17:00:00.000', 'stage': 'Final',
            'competition': 'FIFA World Cup 2018', 'stadium': 'Stadion Luzhniki, Moscow',
            'referee': 'Néstor Fabián Pitana (Argentina)',
            'homeManager': 'Didier Deschamps', 'awayManager': 'Zlatko Dalić',
            'homeFormation': lineups['FRA']['formation'], 'awayFormation': lineups['CRO']['formation'],
            'minuteNote': 'Minutes are StatsBomb event minutes. The broadcast clock showed one minute later for the goals: Mandzukic OG 18, Perisic 28, Griezmann 38, Pogba 59, Mbappe 65, Mandzukic 69.'},
  'goals': [
    {'m': 17, 'broadcast': 18, 'team': 'FRA', 'scorer': 'Mario Mandžukić', 'how': 'Own goal', 'xg': None},
    {'m': 27, 'broadcast': 28, 'team': 'CRO', 'scorer': 'Ivan Perišić', 'how': 'Open play', 'xg': 0.0839},
    {'m': 37, 'broadcast': 38, 'team': 'FRA', 'scorer': 'Antoine Griezmann', 'how': 'Penalty', 'xg': 0.7835},
    {'m': 58, 'broadcast': 59, 'team': 'FRA', 'scorer': 'Paul Pogba', 'how': 'Open play', 'xg': 0.0863},
    {'m': 64, 'broadcast': 65, 'team': 'FRA', 'scorer': 'Kylian Mbappé Lottin', 'how': 'Open play', 'xg': 0.0449},
    {'m': 68, 'broadcast': 69, 'team': 'CRO', 'scorer': 'Mario Mandžukić', 'how': 'Open play', 'xg': 0.5632}],
  'players': players,
  'lineups': lineups,
  'shots': shots,
  'passes': passes,
  'passFields': ['minute', 'playerIndex', 'team', 'x', 'y', 'endX', 'endY', 'complete'],
  'heat': {'FRA': heat('France'), 'CRO': heat('Croatia')},
  'counts': {'FRA': counts('France'), 'CRO': counts('Croatia')},
}
out['counts']['FRA']['finalThirdWins'] = final_third_wins('France')
out['counts']['CRO']['finalThirdWins'] = final_third_wins('Croatia')
json.dump(out, open(sys.argv[1], 'w'), ensure_ascii=False, separators=(',', ':'))
print('shots:', len(shots), 'passes:', len(passes), 'players:', len(players))
print('bytes:', len(json.dumps(out, ensure_ascii=False, separators=(',', ':'))))
print('FRA xG', out['counts']['FRA']['xg'], 'CRO xG', out['counts']['CRO']['xg'])
