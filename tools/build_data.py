#!/usr/bin/env python3
"""Build data/hanzi.tsv.gz and app/src/main/assets/hsk.json.

Inputs (download first, see tools/README.md):
  --strokes  folder of hanzi-writer-data JSON files (npm package hanzi-writer-data)
  --dict     Make Me a Hanzi dictionary.txt
  --hsk      ivankra/hsk30 hsk30-chars.csv

Output line format of hanzi.tsv.gz:  <char> TAB <json>
json keys: c, strokes, medians, pinyin, def, radical, decomp, hsk, examples
"""
import argparse, csv, gzip, json, os, sys

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--strokes", required=True)
    ap.add_argument("--dict", required=True)
    ap.add_argument("--hsk", required=True)
    ap.add_argument("--out-data", default="data/hanzi.tsv.gz")
    ap.add_argument("--out-hsk", default="app/src/main/assets/hsk.json")
    a = ap.parse_args()

    dictionary = {}
    with open(a.dict, encoding="utf-8") as f:
        for line in f:
            d = json.loads(line)
            dictionary[d["character"]] = d

    hsk = {}
    with open(a.hsk, encoding="utf-8") as f:
        for row in csv.DictReader(f):
            hsk[row["Hanzi"]] = row

    count = 0
    os.makedirs(os.path.dirname(a.out_data), exist_ok=True)
    with gzip.open(a.out_data, "wt", encoding="utf-8", compresslevel=9) as out:
        for name in sorted(os.listdir(a.strokes)):
            if not name.endswith(".json") or name in ("package.json",):
                continue
            ch = name[:-5]
            if len(ch) != 1:
                continue
            with open(os.path.join(a.strokes, name), encoding="utf-8") as f:
                s = json.load(f)
            d = dictionary.get(ch, {})
            h = hsk.get(ch)
            level = None
            if h and h["Level"].isdigit():
                level = int(h["Level"])
            elif h:
                level = 7
            rec = {
                "c": ch,
                "strokes": s["strokes"],
                "medians": s["medians"],
                "pinyin": d.get("pinyin", []),
                "def": d.get("definition", ""),
                "radical": d.get("radical", ""),
                "decomp": d.get("decomposition", ""),
                "hsk": level,
                "examples": h["Examples"].split(" ")[:4] if h else [],
            }
            out.write(ch + "\t" + json.dumps(rec, ensure_ascii=False, separators=(",", ":")) + "\n")
            count += 1

    levels = {}
    for ch, row in hsk.items():
        lv = row["Level"]
        if lv in ("1", "2", "3"):
            levels.setdefault(lv, []).append(ch)
    os.makedirs(os.path.dirname(a.out_hsk), exist_ok=True)
    with open(a.out_hsk, "w", encoding="utf-8") as f:
        json.dump({"levels": [{"level": int(k), "chars": "".join(v)} for k, v in sorted(levels.items())]},
                  f, ensure_ascii=False, indent=1)
    print(f"{count} characters written to {a.out_data}", file=sys.stderr)

if __name__ == "__main__":
    main()
