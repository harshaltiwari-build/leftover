"""Copies what the web app shares with the Android app: shops and their logos, everyday words, characters, the font.
Run from web/ after changing any of them there:  python3 scripts/from-app.py"""
import json, pathlib, re, shutil
app = pathlib.Path('../app/src/main'); kt = app / 'java/app/leftover'
read = lambda p: (kt / p).read_text()
strings = lambda s: re.findall(r'"((?:[^"\\]|\\.)*)"', s)
pictures = dict(re.findall(r'"(\w+)" to R\.drawable\.(\w+)', read('ui/components/BrandPictures.kt')))
paths = dict(re.findall(r'"(\w+)" to\s+"([^"]+)"', read('ui/components/BrandLogos.kt')))
brands = []
out = pathlib.Path('public/brands'); shutil.rmtree(out, ignore_errors=True); out.mkdir(parents=True)
for key, name, words, tile, mark in re.findall(r'Brand\("(\w+)", "([^"]+)", listOf\(([^)]*)\), (?:"[^"]*"|null), 0x(\w{6}), 0x(\w{6})\)', read('domain/Brands.kt')):
    if key in pictures: shutil.copy(app / f'res/drawable-nodpi/{pictures[key]}.webp', out / f'{key}.webp')
    elif key in paths: (out / f'{key}.svg').write_text(f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24"><path fill="#{"000000" if mark == tile else mark}" d="{paths[key]}"/></svg>')
    brands.append({'k': key, 'n': name, 'w': strings(words), 't': '#' + tile, **({'p': 1} if key in pictures else {'s': 1} if key in paths else {})})
guess = read('domain/CategoryGuess.kt')
def table(name):
    body = guess[guess.index(f'val {name} = '):]; body = body[:body.index('\n    )')]
    return dict(re.findall(r'"([^"]+)" to "([^"]*)"', body))
words = {
    'brands': brands,
    'things': re.findall(r'^        "([^"]+)" to "([^"]+)",', read('domain/EntryPictures.kt'), re.M),
    'topics': table('names'), 'byBrand': table('byBrand'), 'byPicture': table('byPicture'),
    'icons': dict(re.findall(r'"(\w+)" -> "([^"\w]+)"', read('ui/theme/Icons.kt'))),
}
pathlib.Path('src/core/words.json').write_text(json.dumps(words, ensure_ascii=False, separators=(',', ':')))
who = pathlib.Path('public/who'); shutil.rmtree(who, ignore_errors=True); who.mkdir()
for f in pathlib.Path('../docs/img/who').glob('*.webp'):
    if 'big' not in f.name: shutil.copy(f, who / f.name)
shutil.copy(app / 'res/font/figtree.ttf', 'public/figtree.ttf')
print(len(brands), 'shops,', sum('p' in b for b in brands), 'pictures,', sum('s' in b for b in brands), 'marks, without a logo:', [b['k'] for b in brands if 'p' not in b and 's' not in b], len(words['things']), 'things', len(words['icons']), 'icons', [len(words[k]) for k in ('topics', 'byBrand', 'byPicture')])
