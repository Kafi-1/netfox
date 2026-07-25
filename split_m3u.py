import urllib.request
import json
import re
import os

PLEX_URL = "https://plex.uskamlesh3.serv00.net/playlist.m3u8"
FIBWATCH_URL = "https://raw.githubusercontent.com/srhady/join_telegram_chennal-livesportsplay/refs/heads/main/latest_movies.m3u"

OUTPUT_DIR = "/storage/emulated/0/netfox/data/channels"

def fetch_url(url):
    req = urllib.request.Request(url, headers={"User-Agent": "Mozilla/5.0"})
    with urllib.request.urlopen(req, timeout=60) as resp:
        return resp.read().decode("utf-8", errors="replace")

def parse_m3u(content):
    categories = {}
    lines = content.split("\n")
    i = 0
    while i < len(lines):
        line = lines[i].strip()
        if line.startswith("#EXTINF:"):
            match = re.search(r'group-title="([^"]*)"', line)
            group = match.group(1) if match else "Uncategorized"
            url_line = ""
            j = i + 1
            while j < len(lines):
                next_line = lines[j].strip()
                if next_line and not next_line.startswith("#"):
                    url_line = next_line
                    break
                if next_line.startswith("#EXTINF:"):
                    break
                j += 1
            if url_line:
                if group not in categories:
                    categories[group] = []
                categories[group].append(line + "\n" + url_line)
        i += 1
    return categories

def sanitize_filename(name):
    name = name.lower().strip()
    name = re.sub(r'[^a-z0-9]+', '_', name)
    name = name.strip('_')
    return name if name else "uncategorized"

def main():
    os.makedirs(OUTPUT_DIR, exist_ok=True)

    all_categories = {}

    print("Fetching Plex M3U...")
    try:
        plex_content = fetch_url(PLEX_URL)
        plex_cats = parse_m3u(plex_content)
        for cat, items in plex_cats.items():
            key = cat
            if key not in all_categories:
                all_categories[key] = []
            all_categories[key].extend(items)
        print(f"  Plex: {len(plex_cats)} categories")
    except Exception as e:
        print(f"  Plex error: {e}")

    print("Fetching Fibwatch M3U...")
    try:
        fib_content = fetch_url(FIBWATCH_URL)
        fib_cats = parse_m3u(fib_content)
        for cat, items in fib_cats.items():
            key = cat
            if key not in all_categories:
                all_categories[key] = []
            all_categories[key].extend(items)
        print(f"  Fibwatch: {len(fib_cats)} categories")
    except Exception as e:
        print(f"  Fibwatch error: {e}")

    print(f"\nTotal categories: {len(all_categories)}")

    index = []

    for cat_name, items in sorted(all_categories.items(), key=lambda x: -len(x[1])):
        filename = sanitize_filename(cat_name) + ".m3u"
        filepath = os.path.join(OUTPUT_DIR, filename)

        with open(filepath, "w", encoding="utf-8") as f:
            f.write("#EXTM3U\n")
            f.write(f"# Category: {cat_name}\n")
            f.write(f"# Total: {len(items)} items\n\n")
            for item in items:
                f.write(item + "\n")

        index.append({
            "name": cat_name,
            "file": filename,
            "count": len(items)
        })
        print(f"  {cat_name}: {len(items)} items -> {filename}")

    index_path = os.path.join(OUTPUT_DIR, "index.json")
    with open(index_path, "w", encoding="utf-8") as f:
        json.dump({
            "lastUpdated": "",
            "totalItems": sum(c["count"] for c in index),
            "categories": index
        }, f, indent=2)

    print(f"\nDone! {len(index)} files created in {OUTPUT_DIR}")
    print(f"Index: {index_path}")

if __name__ == "__main__":
    main()
