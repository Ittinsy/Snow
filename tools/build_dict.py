import csv
import re
import sqlite3
import sys

csv.field_size_limit(10**9)
VALID = re.compile(r"^[a-z0-9][a-z0-9 '.\-/&]*$")
KINDS = "pdi3rts"
MAX_GLOSSES = 8
MAX_COMMON_PHRASE = 3
LEAD = re.compile(r"^(?:\[[^\]]*\]\s*|(?:[a-z]+\.)+\s*)+")
TAGGED = re.compile(r"^\[[^\]]*\]")
SPLIT = re.compile(r"[,;\uff0c\uff1b]\s*")
FIELDS = re.compile("\\[(?:\u8ba1|\u6570|\u7269|\u7535|\u673a)\\]")


def number(value):
    try:
        found = int(value)
    except ValueError:
        return 0
    return found if found > 0 else 0


def rank(row):
    values = [n for n in (number(row["frq"]), number(row["bnc"])) if n]
    return min(values) if values else 10**9


def is_common(row):
    return bool(
        number(row["frq"])
        or number(row["bnc"])
        or row["tag"].strip()
        or row["collins"].strip() not in ("", "0")
        or row["oxford"].strip() not in ("", "0")
    )


def gloss(raw):
    lines = [line.strip() for line in raw.replace("\\n", "\n").replace("\r", "").split("\n") if line.strip()]
    plain = [line for line in lines if not TAGGED.match(line)]
    tagged = [line for line in lines if TAGGED.match(line)]
    seen = set()
    out = []
    for line in plain + tagged:
        for item in SPLIT.split(LEAD.sub("", line).strip()):
            item = item.strip()
            if item and item not in seen:
                seen.add(item)
                out.append(item)
    return "; ".join(out[:MAX_GLOSSES])


def parse_exchange(value):
    out = {}
    for part in value.split("/"):
        if ":" in part:
            name, form = part.split(":", 1)
            out[name] = form
    return out


def load(source):
    rows = {}
    lemma_of = {}
    for row in csv.DictReader(open(source, encoding="utf-8", newline="")):
        word = row["word"].strip()
        key = " ".join(word.lower().split())
        text = gloss(row["translation"])
        if not key or not text or not VALID.match(key):
            continue
        exchange = parse_exchange(row["exchange"])
        is_lower = word == word.lower()
        old = rows.get(key)
        if old is None or (is_lower and not old["lower"]):
            rows[key] = {
                "text": text,
                "rank": rank(row),
                "lower": is_lower,
                "common": is_common(row),
                "field": bool(FIELDS.search(row["translation"])),
                "exchange": exchange,
            }
        lemma = exchange.get("0", "").lower()
        if lemma and lemma != key:
            lemma_of.setdefault(key, {})[lemma] = exchange.get("1", "")
    return rows, lemma_of


def select(rows):
    common = {k for k, v in rows.items() if v["common"] and " " not in k}
    kept = {}
    for key, value in rows.items():
        tokens = key.split()
        if len(tokens) == 1 or value["field"]:
            keep = True
        else:
            keep = len(tokens) <= MAX_COMMON_PHRASE and all(t in common for t in tokens)
        if keep:
            kept[key] = value
    return kept


def apply_extra(rows, path):
    count = 0
    for line in open(path, encoding="utf-8"):
        line = line.rstrip("\n")
        if not line or line.startswith("#") or "\t" not in line:
            continue
        key, text = line.split("\t", 1)
        key = " ".join(key.lower().split())
        if not VALID.match(key) or not text.strip():
            continue
        old = rows.get(key)
        if old is None:
            rows[key] = {
                "text": text.strip(),
                "rank": 10**8,
                "lower": True,
                "common": True,
                "field": True,
                "exchange": {},
            }
        else:
            items = old["text"].split("; ")
            for item in text.split("; "):
                item = item.strip()
                if item and item not in items:
                    items.append(item)
            old["text"] = "; ".join(items[:MAX_GLOSSES + 4])
        count += 1
    return count


def collect_forms(rows, lemma_of):
    forms = {}
    for key, value in rows.items():
        for kind in KINDS:
            form = value["exchange"].get(kind, "").lower()
            if form and form != key:
                slot = forms.setdefault(form, {}).setdefault(key, "")
                if kind not in slot:
                    forms[form][key] += kind
    for form, lemmas in lemma_of.items():
        for lemma, kinds in lemmas.items():
            forms.setdefault(form, {}).setdefault(lemma, "")
            for kind in kinds:
                if kind in KINDS and kind not in forms[form][lemma]:
                    forms[form][lemma] += kind
    return forms


def write(rows, forms, target):
    db = sqlite3.connect(target)
    db.execute("CREATE TABLE d (w TEXT PRIMARY KEY, t TEXT) WITHOUT ROWID")
    db.execute("CREATE TABLE f (w TEXT, o INTEGER, l TEXT, k TEXT, PRIMARY KEY (w, o)) WITHOUT ROWID")
    db.executemany("INSERT INTO d VALUES (?,?)", ((k, v["text"]) for k, v in rows.items()))
    out = []
    for form, lemmas in forms.items():
        known = [(lemma, kinds) for lemma, kinds in lemmas.items() if lemma in rows]
        known.sort(key=lambda item: (rows[item[0]]["rank"], item[0]))
        for index, (lemma, kinds) in enumerate(known[:3]):
            out.append((form, index, lemma, kinds))
    db.executemany("INSERT INTO f VALUES (?,?,?,?)", out)
    db.commit()
    db.execute("VACUUM")
    db.close()
    return len(rows), len(out)


if __name__ == "__main__":
    rows, lemma_of = load(sys.argv[1])
    forms = collect_forms(rows, lemma_of)
    rows = select(rows)
    extra = apply_extra(rows, sys.argv[3]) if len(sys.argv) > 3 else 0
    print(write(rows, forms, sys.argv[2]), extra)
