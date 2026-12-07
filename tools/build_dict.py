import csv
import re
import sqlite3
import sys

csv.field_size_limit(10**9)
VALID = re.compile(r"^[a-z0-9][a-z0-9 '.\-/&]*$")
KINDS = "pdi3rts"
MAX_LINES = 8


def number(value):
    try:
        found = int(value)
    except ValueError:
        return 0
    return found if found > 0 else 0


def rank(row):
    values = [n for n in (number(row["frq"]), number(row["bnc"])) if n]
    return min(values) if values else 10**9


def clean(value):
    lines = [line.strip() for line in value.replace("\\n", "\n").replace("\r", "").split("\n") if line.strip()]
    return "\n".join(lines[:MAX_LINES])


def parse_exchange(value):
    out = {}
    for part in value.split("/"):
        if ":" in part:
            name, form = part.split(":", 1)
            out[name] = form
    return out


def load(source):
    entries = {}
    lemma_of = {}
    for row in csv.DictReader(open(source, encoding="utf-8", newline="")):
        word = row["word"].strip()
        key = " ".join(word.lower().split())
        translation = clean(row["translation"])
        if not key or not translation or not VALID.match(key):
            continue
        exchange = parse_exchange(row["exchange"])
        is_lower = word == word.lower()
        old = entries.get(key)
        if old is None or (is_lower and not old[3]):
            phonetic = row["phonetic"].strip().replace("\u04d9", "\u0259")
            entries[key] = (phonetic, translation, rank(row), is_lower, exchange)
        lemma = exchange.get("0", "").lower()
        if lemma and lemma != key:
            lemma_of.setdefault(key, {})[lemma] = exchange.get("1", "")
    return entries, lemma_of


def collect_forms(entries, lemma_of):
    forms = {}
    for key, entry in entries.items():
        for kind in KINDS:
            form = entry[4].get(kind, "").lower()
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


def write(entries, forms, target):
    db = sqlite3.connect(target)
    db.execute("CREATE TABLE d (w TEXT PRIMARY KEY, p TEXT, t TEXT) WITHOUT ROWID")
    db.execute("CREATE TABLE f (w TEXT, o INTEGER, l TEXT, k TEXT, PRIMARY KEY (w, o)) WITHOUT ROWID")
    db.executemany("INSERT INTO d VALUES (?,?,?)", ((k, v[0], v[1]) for k, v in entries.items()))
    rows = []
    for form, lemmas in forms.items():
        known = [(lemma, kinds) for lemma, kinds in lemmas.items() if lemma in entries]
        known.sort(key=lambda item: (entries[item[0]][2], item[0]))
        for index, (lemma, kinds) in enumerate(known[:3]):
            rows.append((form, index, lemma, kinds))
    db.executemany("INSERT INTO f VALUES (?,?,?,?)", rows)
    db.commit()
    db.execute("VACUUM")
    db.close()
    return len(entries), len(rows)


if __name__ == "__main__":
    entries, lemma_of = load(sys.argv[1])
    print(write(entries, collect_forms(entries, lemma_of), sys.argv[2]))
