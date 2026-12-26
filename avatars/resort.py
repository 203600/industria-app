"""Makes resort.json and heights.png for the ski game from open data: slopes, lifts, chalets and forests from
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
name = lambda row: (row.get('names') or {}).get('primary')
pieces = {}
for row in overture('base/land_use', columns):
    tags = dict(row['source_tags'] or [])
    if row['subtype'] != 'winter_sports' or row['geo'][0] != 'LineString' or row['class'] != 'downhill' or not name(row): continue
    if tags.get('piste:grooming') == 'backcountry' or tags.get('piste:difficulty') not in COLORS: continue
    points = [place(p) for p in shapely.from_wkt(row['geo'][1]).coords]
    if height(*points[0]) < height(*points[-1]) - 3: points.reverse()
    if inside(points): pieces.setdefault(name(row).replace("'", '’').replace('Aigüe', 'Aiguë'), []).append((points, COLORS[tags['piste:difficulty']]))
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
        long, down = shapely.LineString(points).length, height(*points[0]) - height(*points[-1])
        if long > 300 and down > 25: runs.append({'name': title, 'color': color, 'line': flat(points)})
runs.sort(key=lambda run: (run['name'], -len(run['line'])))

lifts = []
for row in overture('base/infrastructure', columns):
    if row['subtype'] != 'aerialway' or row['geo'][0] != 'LineString' or row['class'] in ('zip_line', 'goods', 'magic_carpet'): continue
    points = [place(p) for p in shapely.from_wkt(row['geo'][1]).coords]
    if not inside(points) or not name(row): continue
    if height(*points[0]) > height(*points[-1]): points.reverse()
    if math.dist(points[0], points[-1]) > 200: lifts.append({'name': name(row).replace("'", '’'), 'kind': 'chair' if row['class'] in ('chair_lift', 'gondola') else 'drag', 'line': flat([points[0], points[-1]])})

near = shapely.union_all([shapely.LineString(np.reshape(run['line'], (-1, 2))) for run in runs]).buffer(170)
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

spots = [(name(row), row['geo'], 'peak') for row in overture('base/land', columns) if row['class'] == 'peak' and name(row) in PEAKS] + [(name(row), row['geo'], 'village') for row in overture('divisions/division', columns) if name(row) in VILLAGES]
labels = [{'name': RENAMED.get(title, title).replace("'", '’'), 'kind': kind, 'at': [round(v) for v in place(shapely.from_wkt(geo[1]).coords[0])]} for title, geo, kind in spots]

here = pathlib.Path(__file__).parent
half = np.round(ground * 2).astype(int)
Image.fromarray(np.dstack([half // 256, half % 256, np.asarray(woods)]).astype('uint8')).save(here / 'heights.png', optimize=True)
(here / 'resort.json').write_text(json.dumps({'step': round(METRES * STEP, 3), 'runs': runs, 'lifts': lifts, 'chalets': chalets, 'labels': labels}, ensure_ascii=False, separators=(',', ':')))
print(len(runs), 'slopes,', round(sum(shapely.LineString(np.reshape(r['line'], (-1, 2))).length for r in runs) / 1000), 'km,', len(lifts), 'lifts,', len(chalets), 'chalets,', len(labels), 'labels')
