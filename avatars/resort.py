"""Makes resort.json and heights.png for the ski game from open data: slopes, lifts, buildings and forests from
OpenStreetMap (through Overture Maps) and heights from the Terrain Tiles on AWS (EU-DEM of Copernicus).

pip install pyarrow numpy pillow shapely, then: python resort.py <folder for the downloads>"""
import concurrent.futures, io, json, math, pathlib, sys, urllib.request
import numpy as np, pyarrow.compute as pc, pyarrow.fs as fs, pyarrow.parquet as pq, shapely, shapely.wkb
from PIL import Image, ImageDraw

RELEASE = 'overturemaps-us-west-2/release/2026-12-16.0/'
WEST, SOUTH, EAST, NORTH = 6.12, 45.14, 6.34, 45.28
# The part of the map in the game, in pixels of 13.5 metres from the corner of the first tile. One height every two pixels.
ZOOM, LEFT, TOP, WIDE, HIGH, STEP = 13, 220, 40, 1020, 980, 2
METRES = 156543.03 * math.cos(math.radians(45.225)) / 2 ** ZOOM
COLORS = {'novice': 'green', 'easy': 'blue', 'intermediate': 'red', 'advanced': 'black'}
VILLAGES = {'La Toussuire', 'Le Corbier', 'Les Bottieres', "Saint-Sorlin-d'Arves", 'La Chal'}
RENAMED = {'Les Bottieres': 'Les Bottières', 'La Chal': "Saint-Jean-d'Arves"}
PEAKS = {"Pointe de L'Ouillon", 'Le Grand Truc', 'Tête de Bellard', 'Pointe du Corbier', 'Le Petit Perron', 'Le Grand Perron', 'Mont Cuinat', 'Pierre du Turc', 'Le Marolay'}
# Résidence Les Fermes in Saint-Sorlin-d'Arves, where Industria stays according to industria.be/ski.
HOTEL = 6.21825, 45.2208
saved = pathlib.Path(sys.argv[1])


def overture(kind, columns):
    """Everything of one kind in the box, kept in the folder for the next time."""
    file = saved / f"theme={kind.replace('/', '_type=')}_.json"
    if file.exists(): return json.loads(file.read_text())
    s3 = fs.S3FileSystem(anonymous=True, region='us-west-2')
    theme, type_ = kind.split('/')

    def scan(path):
        table = pq.ParquetFile(s3.open_input_file(path)); meta = table.metadata
        names = [meta.schema.column(i).path for i in range(meta.num_columns)]; found = []
        for g in range(meta.num_row_groups):
            s = {k: meta.row_group(g).column(names.index('bbox.' + k)).statistics for k in ('xmin', 'xmax', 'ymin', 'ymax')}
            if s['xmin'].min > EAST or s['xmax'].max < WEST or s['ymin'].min > NORTH or s['ymax'].max < SOUTH: continue
            rows = table.read_row_group(g, columns=[c for c in columns + ['geometry', 'bbox'] if c in table.schema_arrow.names]); b = rows['bbox'].combine_chunks()
            keep = pc.and_(pc.and_(pc.less(b.field('xmin'), EAST), pc.greater(b.field('xmax'), WEST)), pc.and_(pc.less(b.field('ymin'), NORTH), pc.greater(b.field('ymax'), SOUTH)))
            found += rows.filter(keep).to_pylist()
        return found
    files = [f.path for f in s3.get_file_info(fs.FileSelector(f'{RELEASE}theme={theme}/type={type_}/')) if f.size]
    with concurrent.futures.ThreadPoolExecutor(24) as many: rows = [row for part in many.map(scan, files) for row in part]
    for row in rows: shape = shapely.wkb.loads(row.pop('geometry')); row['geo'] = [shape.geom_type, shape.wkt]; row.pop('bbox')
    file.write_text(json.dumps(rows, default=str))
    return rows


def pixel(lon, lat): return (lon + 180) / 360 * 2 ** ZOOM * 256, (1 - math.asinh(math.tan(math.radians(lat))) / math.pi) / 2 * 2 ** ZOOM * 256


first = [int(v // 256) for v in pixel(WEST, NORTH)]
def place(point):
    """Metres to the east and the south from the corner of the game's map."""
    x, y = pixel(*point[:2])
    return (x - first[0] * 256 - LEFT) * METRES, (y - first[1] * 256 - TOP) * METRES


def heights():
    whole = np.zeros((1280, 1280))
    for j in range(5):
        for i in range(5):
            with urllib.request.urlopen(f'https://s3.amazonaws.com/elevation-tiles-prod/terrarium/{ZOOM}/{first[0] + i}/{first[1] + j}.png') as tile:
                r, g, b = np.moveaxis(np.asarray(Image.open(io.BytesIO(tile.read())).convert('RGB')).astype(float), 2, 0)
            whole[j * 256:j * 256 + 256, i * 256:i * 256 + 256] = r * 256 + g + b / 256 - 32768
    part = whole[TOP:TOP + HIGH + STEP, LEFT:LEFT + WIDE + STEP]
    # Each height is the mean of the pixels around it.
    return part.reshape(part.shape[0] // STEP, STEP, -1, STEP).mean((1, 3))


ground = heights()
def height(x, z):
    # The middle of the first block is half a step from the corner.
    u, v = [min(max(k / METRES / STEP - 0.5, 0), n - 1.001) for k, n in ((x, ground.shape[1]), (z, ground.shape[0]))]
    i, j, a, b = int(u), int(v), u % 1, v % 1
    return (ground[j, i] * (1 - a) + ground[j, i + 1] * a) * (1 - b) + (ground[j + 1, i] * (1 - a) + ground[j + 1, i + 1] * a) * b


def inside(points): return all(60 < x < WIDE * METRES - 60 and 60 < z < HIGH * METRES - 60 for x, z in points)
def flat(points, off=1.5): return [round(v) if off > 1 else round(v, 1) for p in shapely.LineString(points).simplify(off).coords for v in p]


columns = ['id', 'names', 'subtype', 'class', 'source_tags']
name = lambda row: ((row.get('names') or {}).get('primary') or '').replace("'", '’').replace('Aigüe', 'Aiguë')
pieces, kinds = {}, {}
for number, row in enumerate(overture('base/land_use', columns)):
    tags = dict(row['source_tags'] or [])
    if row['subtype'] != 'winter_sports' or row['geo'][0] != 'LineString' or row['class'] not in ('downhill', 'connection', 'snow_park'): continue
    if tags.get('piste:grooming') == 'backcountry' or tags.get('piste:difficulty') not in {**COLORS, None: ''}: continue
    # The snowpark, the boardercross courses and the slopes with moguls.
    if row['class'] == 'snow_park': kinds[name(row)] = 'park'
    elif name(row).replace(' ', '').lower() == 'boardercross': kinds[name(row)] = 'cross'
    elif tags.get('piste:grooming') == 'mogul': kinds[name(row)] = 'moguls'
    points = [place(p) for p in shapely.from_wkt(row['geo'][1]).coords]
    if height(*points[0]) < height(*points[-1]) - (3 if name(row) else 0): points.reverse()
    # Slopes without a name and the short pieces between slopes and lifts have no name.
    if inside(points): pieces.setdefault(name(row) or number, []).append((points, COLORS.get(tags.get('piste:difficulty'), 'link')))
runs = []
for title, parts in pieces.items():
    # Pieces with the same name that follow each other are one slope.
    joined = True
    while joined:
        joined = False
        for a in parts:
            for b in parts:
                if a is not b and math.dist(a[0][-1], b[0][0]) < 30:
                    length = lambda part: shapely.LineString(part[0]).length
                    parts = [p for p in parts if p is not a and p is not b] + [(a[0] + b[0][1:], max(a, b, key=length)[1])]
                    joined = True
                    break
            if joined: break
    for points, color in parts:
        if shapely.LineString(points).length > 40: runs.append({'name': title if isinstance(title, str) else '', 'color': color, 'line': flat(points), **({'kind': kinds[title]} if title in kinds else {})})
runs.sort(key=lambda run: (not run['name'], run['name'], -len(run['line'])))

lifts, pylons = [], []
for row in overture('base/infrastructure', columns):
    if row['subtype'] != 'aerialway': continue
    if row['class'] == 'pylon': pylons.append(place(shapely.from_wkt(row['geo'][1]).coords[0])); continue
    if row['geo'][0] != 'LineString' or row['class'] in ('zip_line', 'goods') or not name(row): continue
    points = [place(p) for p in shapely.from_wkt(row['geo'][1]).coords]
    if not inside(points): continue
    if height(*points[0]) > height(*points[-1]): points.reverse()
    kind = {'chair_lift': 'chair', 'gondola': 'cabin', 'magic_carpet': 'carpet'}.get(row['class'], 'drag')
    minutes = dict(row['source_tags'] or []).get('aerialway:duration', '')
    lifts.append({'name': name(row), 'kind': kind, 'line': flat([points[0], points[-1]]), **({'minutes': round(float(minutes))} if minutes.replace('.', '').isdigit() and float(minutes) >= 1 else {})})
for lift in lifts:
    # The real places of the pylons, as metres from the bottom.
    line = shapely.LineString(np.reshape(lift['line'], (-1, 2)))
    lift['pylons'] = sorted(round(line.project(shapely.Point(p))) for p in pylons if line.distance(shapely.Point(p)) < 9) if lift['kind'] != 'carpet' else []

# Where you can go from one slope to another or to a lift: [metres down this slope, which one, metres down that one].
lines = [shapely.LineString(np.reshape(run['line'], (-1, 2))) for run in runs]
CLOSE, STEPS = 16, 6
for i, (run, line) in enumerate(zip(runs, lines)):
    run['to'], run['lifts'] = [], []
    for j, other in enumerate(lines):
        if i == j or line.distance(other) > CLOSE: continue
        spots = [(s, other.project(p), other.distance(p)) for s in np.append(np.arange(0, line.length, STEPS), line.length) for p in [line.interpolate(s)]]
        group = []
        for spot in spots + [(1e9, 0, 1e9)]:
            if spot[2] <= CLOSE: group.append(spot); continue
            if group:
                # Where they part. A slope that has just begun or is nearly over is no choice there.
                s, at, _ = group[-1]
                if other.length - at > 45 and s > 12 and not (len(group) > 1 and at < group[0][1] - 20): run['to'].append([round(s), j, round(at)])
            group = []
    for j, lift in enumerate(lifts):
        foot = shapely.Point(lift['line'][:2])
        if line.distance(foot) < 45: run['lifts'].append([round(line.project(foot)), j])
    run['to'].sort(); run['lifts'].sort()

hotel = [round(v) for v in place(HOTEL)]
near = shapely.union_all(lines + [shapely.Point(hotel).buffer(150)]).buffer(170)
chalets = []
for row in overture('buildings/building', ['id', 'height', 'class']):
    shape = shapely.Polygon([place(p) for p in getattr(shapely.from_wkt(row['geo'][1]), 'exterior', shapely.LinearRing()).coords] or None)
    if shape.is_empty or shape.area < 40 or not near.contains(shape.centroid): continue
    a, b, c = list(shape.minimum_rotated_rectangle.exterior.coords)[:3]
    chalets.append([round(shape.centroid.x), round(shape.centroid.y), round(math.dist(a, b)), round(math.dist(b, c)), round(math.atan2(b[1] - a[1], b[0] - a[0]), 2)])

woods = Image.new('L', (ground.shape[1], ground.shape[0]))
for row in overture('base/land', columns):
    if row['subtype'] != 'forest': continue
    for part in getattr(shapely.from_wkt(row['geo'][1]), 'geoms', [shapely.from_wkt(row['geo'][1])]):
        if part.geom_type == 'Polygon': ImageDraw.Draw(woods).polygon([(v / METRES / STEP - 0.5) for p in part.exterior.coords for v in place(p)], fill=255)

spots = [(name(row).replace('’', "'"), row['geo'], 'peak') for row in overture('base/land', columns) if row['class'] == 'peak' and name(row).replace('’', "'") in PEAKS] + [(name(row).replace('’', "'"), row['geo'], 'village') for row in overture('divisions/division', columns) if name(row).replace('’', "'") in VILLAGES]
labels = [{'name': RENAMED.get(title, title).replace("'", '’'), 'kind': kind, 'at': [round(v) for v in place(shapely.from_wkt(geo[1]).coords[0])]} for title, geo, kind in spots]

here = pathlib.Path(__file__).parent
half = np.round(ground * 2).astype(int)
Image.fromarray(np.dstack([half // 256, half % 256, np.asarray(woods)]).astype('uint8')).save(here / 'heights.png', optimize=True)
(here / 'resort.json').write_text(json.dumps({'step': round(METRES * STEP, 3), 'runs': runs, 'lifts': lifts, 'chalets': chalets, 'labels': labels, 'hotel': hotel}, ensure_ascii=False, separators=(',', ':')))
print(len(runs), 'slopes,', len({run['name'] for run in runs}) - 1, 'names,', round(sum(shapely.LineString(np.reshape(r['line'], (-1, 2))).length for r in runs) / 1000), 'km,', len(lifts), 'lifts,', len(chalets), 'chalets,', len(labels), 'labels')
