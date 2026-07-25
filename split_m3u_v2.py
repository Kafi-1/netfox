import urllib.request
import json
import re
import os
import math

PLEX_URL = "https://plex.uskamlesh3.serv00.net/playlist.m3u8"
FIB_URL = "https://raw.githubusercontent.com/srhady/join_telegram_chennal-livesportsplay/refs/heads/main/latest_movies.m3u"
OUTPUT_DIR = "/storage/emulated/0/netfox/data/channels"
MAX_PER_FILE = 500

os.makedirs(OUTPUT_DIR, exist_ok=True)

def fetch(url):
    print(f"Fetching: {url[:60]}...")
    req = urllib.request.Request(url, headers={"User-Agent": "Mozilla/5.0"})
    with urllib.request.urlopen(req, timeout=60) as r:
        return r.read().decode("utf-8", errors="ignore")

def parse_m3u(content):
    items = []
    lines = content.split("\n")
    i = 0
    while i < len(lines):
        line = lines[i].strip()
        if line.startswith("#EXTINF:"):
            # Extract attributes
            logo_m = re.search(r'tvg-logo="([^"]*)"', line)
            group_m = re.search(r'group-title="([^"]*)"', line)
            title = line.split(",", 1)[-1].strip() if "," in line else ""

            # Find URL
            url = None
            j = i + 1
            while j < len(lines):
                l = lines[j].strip()
                if l and not l.startswith("#"):
                    url = l
                    break
                if l.startswith("#EXTINF:"):
                    break
                j += 1

            if url and title:
                # Determine type
                content_type = determine_type(title, group_m.group(1) if group_m else "")
                language = detect_language(title)

                items.append({
                    "extinf": line,
                    "url": url,
                    "title": title,
                    "group": group_m.group(1) if group_m else "",
                    "type": content_type,
                    "language": language,
                })
        i += 1
    return items

def determine_type(title, group):
    title_lower = title.lower()
    group_lower = group.lower()

    # Series detection
    if re.search(r's\d+e\d+', title_lower):
        return "Series"
    if re.search(r'season\s*\d+', title_lower):
        return "Series"
    if re.search(r'episode\s*\d+', title_lower):
        return "Series"

    # Anime
    if "anime" in group_lower or "anime" in title_lower:
        return "Anime"

    # TV Shows
    if "tv" in group_lower or "show" in group_lower:
        return "TV Shows"

    # Documentary
    if "documentary" in group_lower or "documentary" in title_lower:
        return "Documentary"

    # Music
    if "music" in group_lower:
        return "Music"

    # Animation
    if "animation" in group_lower:
        return "Animation"

    # Default = Movie
    return "Movies"

def detect_language(title):
    title_lower = title.lower()
    if "bengali" in title_lower or "bangla" in title_lower:
        return "Bengali"
    elif "hindi" in title_lower:
        return "Hindi"
    elif "tamil" in title_lower:
        return "Tamil"
    elif "telugu" in title_lower:
        return "Telugu"
    elif "dual" in title_lower:
        return "Dual"
    elif "multi" in title_lower:
        return "Multi"
    else:
        return "English"

def safe_filename(name):
    return re.sub(r'[^a-z0-9]+', '_', name.lower()).strip('_')

def write_m3u(filepath, items):
    with open(filepath, "w", encoding="utf-8") as f:
        f.write("#EXTM3U\n")
        for item in items:
            f.write(f"{item['extinf']}\n{item['url']}\n")

def split_and_write(category_name, items, index_categories):
    if len(items) <= MAX_PER_FILE:
        filename = f"{safe_filename(category_name)}.m3u"
        filepath = os.path.join(OUTPUT_DIR, filename)
        write_m3u(filepath, items)
        index_categories.append({
            "name": category_name,
            "file": filename,
            "count": len(items)
        })
        print(f"  {category_name}: {len(items)} items -> {filename}")
    else:
        # Split by language first
        by_lang = {}
        for item in items:
            by_lang.setdefault(item["language"], []).append(item)

        # Check if language split is enough
        all_small = all(len(v) <= MAX_PER_FILE for v in by_lang.values())

        if all_small and len(by_lang) > 1:
            # Language split works
            for lang, lang_items in sorted(by_lang.items(), key=lambda x: -len(x[1])):
                sub_name = f"{category_name} - {lang}"
                filename = f"{safe_filename(sub_name)}.m3u"
                filepath = os.path.join(OUTPUT_DIR, filename)
                write_m3u(filepath, lang_items)
                index_categories.append({
                    "name": sub_name,
                    "file": filename,
                    "count": len(lang_items)
                })
                print(f"  {sub_name}: {len(lang_items)} items -> {filename}")
        else:
            # Need to split into parts
            for lang, lang_items in sorted(by_lang.items(), key=lambda x: -len(x[1])):
                if len(lang_items) <= MAX_PER_FILE:
                    sub_name = f"{category_name} - {lang}"
                    filename = f"{safe_filename(sub_name)}.m3u"
                    filepath = os.path.join(OUTPUT_DIR, filename)
                    write_m3u(filepath, lang_items)
                    index_categories.append({
                        "name": sub_name,
                        "file": filename,
                        "count": len(lang_items)
                    })
                    print(f"  {sub_name}: {len(lang_items)} items -> {filename}")
                else:
                    # Split into numbered parts
                    num_parts = math.ceil(len(lang_items) / MAX_PER_FILE)
                    for part in range(num_parts):
                        start = part * MAX_PER_FILE
                        end = min(start + MAX_PER_FILE, len(lang_items))
                        chunk = lang_items[start:end]
                        sub_name = f"{category_name} - {lang} Part {part + 1}"
                        filename = f"{safe_filename(sub_name)}.m3u"
                        filepath = os.path.join(OUTPUT_DIR, filename)
                        write_m3u(filepath, chunk)
                        index_categories.append({
                            "name": sub_name,
                            "file": filename,
                            "count": len(chunk)
                        })
                        print(f"  {sub_name}: {len(chunk)} items -> {filename}")

# Main
print("="*50)
print("NetFox M3U Splitter v2")
print("Max per file:", MAX_PER_FILE)
print("="*50)

all_items = []

# Fetch both sources
plex_data = fetch(PLEX_URL)
plex_items = parse_m3u(plex_data)
print(f"  Plex: {len(plex_items)} items")
all_items.extend(plex_items)

fib_data = fetch(FIB_URL)
fib_items = parse_m3u(fib_data)
print(f"  Fibwatch: {len(fib_items)} items")
all_items.extend(fib_items)

print(f"\nTotal items: {len(all_items)}")

# Group by type (Movies, Series, TV Shows, etc.)
by_type = {}
for item in all_items:
    by_type.setdefault(item["type"], []).append(item)

print(f"\nTypes found: {len(by_type)}")
for t, items in sorted(by_type.items(), key=lambda x: -len(x[1])):
    print(f"  {t}: {len(items)}")

# Now split each type
print(f"\n{'='*50}")
print("Creating category files...")
print(f"{'='*50}\n")

index_categories = []

for type_name, items in sorted(by_type.items(), key=lambda x: -len(x[1])):
    split_and_write(type_name, items, index_categories)

# Also create a "Now Playing" and "Popular" from Plex categories
plex_now_playing = [i for i in plex_items if i["group"] == "Now Playing"]
plex_popular = [i for i in plex_items if i["group"] == "Popular"]

if plex_now_playing:
    filename = "now_playing.m3u"
    write_m3u(os.path.join(OUTPUT_DIR, filename), plex_now_playing)
    index_categories.insert(0, {"name": "Now Playing", "file": filename, "count": len(plex_now_playing)})
    print(f"  Now Playing: {len(plex_now_playing)} items -> {filename}")

if plex_popular:
    filename = "popular.m3u"
    write_m3u(os.path.join(OUTPUT_DIR, filename), plex_popular)
    index_categories.insert(1, {"name": "Popular", "file": filename, "count": len(plex_popular)})
    print(f"  Popular: {len(plex_popular)} items -> {filename}")

# Write index
index = {
    "lastUpdated": "",
    "totalItems": len(all_items),
    "totalFiles": len(index_categories),
    "maxPerFile": MAX_PER_FILE,
    "categories": index_categories
}

with open(os.path.join(OUTPUT_DIR, "index.json"), "w") as f:
    json.dump(index, f, indent=2)

print(f"\n{'='*50}")
print(f"DONE! {len(index_categories)} files created")
print(f"Total items: {len(all_items)}")
print(f"Max per file: {MAX_PER_FILE}")
print(f"Output: {OUTPUT_DIR}")
print(f"{'='*50}")
