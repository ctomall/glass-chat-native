"""GlassX zh-CN string translation helper.

Kept as a tool so it can be re-run after every upstream merge: it only asks
for translations of strings that are new, or whose English source changed.

    python tools/i18n/zh_cn.py extract [--batch 170]   # write pending batches to the work dir
    python tools/i18n/zh_cn.py apply <batch-file>     # merge a translated batch into zh-CN.tsv
    python tools/i18n/zh_cn.py render                  # write app/src/main/res/values-zh-rCN/strings.xml
    python tools/i8n.py status                         # counts only

Work dir defaults to %TEMP%/glassx-zh (override with --work-dir).

Batch file lines:  <id> <TAB> <English source>
Applied file lines: <id> <TAB> <Chinese translation>   (blank translations are skipped)

Translation store: tools/i18n/zh-CN.tsv  (name <TAB> sha1(English source) <TAB> Chinese)
Plurals are translated by hand in tools/i18n/zh-CN-plurals.json:
    {"plural_name": {"zero": "...", "one": "...", "other": "..."}}
"""
import argparse
import hashlib
import io
import os
import re
import sys
from collections import Counter

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
RES = os.path.join(ROOT, "app", "src", "main", "res")
BASE = os.path.join(RES, "values", "strings.xml")
OUT_DIR = os.path.join(RES, "values-zh-rCN")
STORE = os.path.join(os.path.dirname(os.path.abspath(__file__)), "zh-CN.tsv")
PLURALS = os.path.join(os.path.dirname(os.path.abspath(__file__)), "zh-CN-plurals.json")
WORK = os.path.join(os.environ.get("TEMP", "."), "glassx-zh")

STRING_RE = re.compile(r'<string\s+name="([^"]+)"([^>]*)>(.*?)</string>', re.S)
PLURAL_RE = re.compile(r'<plurals\s+name="([^"]+)"[^>]*>(.*?)</plurals>', re.S)
ITEM_RE = re.compile(r'<item\s+quantity="([a-z]+)"[^>]*>(.*?)</item>', re.S)


def read(path):
    return io.open(path, encoding="utf-8", newline="").read()


def write(path, text):
    d = os.path.dirname(path)
    if d and not os.path.isdir(d):
        os.makedirs(d)
    io.open(path, "w", encoding="utf-8", newline="\n").write(text)


def base_entries():
    """Translatable strings in file order: list of (name, text)."""
    return [(n, t) for n, attrs, t in STRING_RE.findall(read(BASE)) if 'translatable="false"' not in attrs]


def base_plurals():
    return {name: dict(ITEM_RE.findall(body)) for name, body in PLURAL_RE.findall(read(BASE))}


def digest(text):
    return hashlib.sha1(text.encode("utf-8")).hexdigest()[:16]


def load_store():
    store = {}
    if os.path.exists(STORE):
        for line in io.open(STORE, encoding="utf-8"):
            parts = line.rstrip("\n").split("\t")
            if len(parts) == 3:
                store[parts[0]] = (parts[1], parts[2])
    return store


def save_store(store):
    rows = sorted(store.items())
    write(STORE, "".join("%s\t%s\t%s\n" % (n, h, zh) for n, (h, zh) in rows))


def placeholders(text):
    """Java format placeholders a translation must carry over unchanged."""
    return sorted(re.findall(r"%\d+\$[sdfFeEgGxXoOcCbBaAhHnstl%]|%[sdfFeEgGxXoOcCbBaAhHnstl%]", text))


def validate(name, src, zh):
    """Return a list of problems for one translated string."""
    problems = []
    if placeholders(src) != placeholders(zh):
        problems.append("placeholders differ: %s vs %s" % (placeholders(src), placeholders(zh)))
    for tag in re.findall(r"</?[a-zA-Z][^>]*>", src):
        if tag not in zh:
            problems.append("missing tag %s" % tag)
    for ent in re.findall(r"&[a-zA-Z#0-9]+;", src):
        if ent not in zh:
            problems.append("missing entity %s" % ent)
    for ent in re.findall(r"&(?![a-zA-Z#0-9]+;)", zh):
        problems.append("raw & must be written as &amp;")
    if zh.count("<") != src.count("<") or zh.count(">") != src.count(">"):
        problems.append("angle bracket count differs")
    if not zh.strip():
        problems.append("empty")
    return problems


def escape_android(text):
    """Escape characters Android resource parsing would otherwise eat."""
    # Strings wrapped in real double quotes keep their leading/trailing space; keep the wrapper.
    if len(text) >= 2 and text.startswith('"') and text.endswith('"'):
        return '"' + re.sub(r"(?<!\\)'", r"\\'", text[1:-1]) + '"'
    out = text.replace('"', '\\"')
    out = re.sub(r"(?<!\\)'", r"\\'", out)
    return out


def cmd_extract(args):
    entries = base_entries()
    store = load_store()
    plural_src = base_plurals()
    import json
    done_plurals = {}
    if os.path.exists(PLURALS):
        done_plurals = json.load(io.open(PLURALS, encoding="utf-8"))
    pending = [(i, n, t) for i, (n, t) in enumerate(entries) if store.get(n, ("", ""))[0] != digest(t)]
    table = "".join("%d\t%s\t%s\n" % (i, n, t.replace("\n", "\\n")) for i, (n, t) in enumerate(entries))
    write(os.path.join(WORK, "base.tsv"), table)
    for f in os.listdir(WORK) if os.path.isdir(WORK) else []:
        if f.startswith("batch_") or f.startswith("done_"):
            os.remove(os.path.join(WORK, f))
    size = args.batch
    for b in range(0, len(pending), size):
        chunk = pending[b:b + size]
        write(os.path.join(WORK, "batch_%02d.txt" % (b // size + 1)),
              "".join("%d\t%s\n" % (i, t.replace("\n", "\\n")) for i, n, t in chunk))
    print("translatable: %d, translated: %d, pending: %d in %d batch(es) -> %s" %
          (len(entries), len(entries) - len(pending), len(pending), (len(pending) + size - 1) // size, WORK))
    miss_p = [n for n in plural_src if n not in done_plurals]
    if miss_p:
        print("plurals still needing hand translation:", ", ".join(miss_p))


def cmd_apply(args):
    entries = base_entries()
    store = load_store()
    bad = 0
    used = 0
    for line in io.open(args.file, encoding="utf-8"):
        parts = line.rstrip("\n").split("\t")
        if len(parts) < 2 or not parts[0].strip().isdigit():
            continue
        i = int(parts[0])
        zh = parts[1].strip()
        name, src = entries[i]
        if not zh:
            continue
        problems = validate(name, src, zh)
        if problems:
            bad += 1
            print("REJECT %s (%s): %s" % (name, src[:60], "; ".join(problems)))
            continue
        store[name] = (digest(src), zh)
        used += 1
    if bad:
        print("%d rejected, nothing saved; fix and re-apply" % bad)
        sys.exit(1)
    save_store(store)
    src_path = os.path.abspath(args.file)
    os.replace(src_path, os.path.join(WORK, "done_" + os.path.basename(src_path)))
    print("applied %d translations, store now holds %d" % (used, len(store)))


def cmd_render(args):
    import json
    entries = base_entries()
    store = load_store()
    plural_src = base_plurals()
    done_plurals = json.load(io.open(PLURALS, encoding="utf-8")) if os.path.exists(PLURALS) else {}
    base = read(BASE)
    order = re.findall(r'<(?:string|plurals)\s+name="([^"]+)"', base)
    string_map = {}
    for name, text in entries:
        h, zh = store.get(name, ("", ""))
        if h == digest(text):
            string_map[name] = escape_android(zh)
    lines = ['<?xml version="1.0" encoding="utf-8"?>',
             '<!-- Simplified Chinese. Generated by tools/i18n/zh_cn.py render; edit tools/i18n/zh-CN.tsv instead. -->',
             '<resources>']
    missing_plurals = []
    for name in order:
        if name in string_map:
            lines.append('    <string name="%s">%s</string>' % (name, string_map[name]))
        elif name in plural_src and name in done_plurals:
            lines.append('    <plurals name="%s">' % name)
            for q, text in plural_src[name].items():
                zh = done_plurals[name].get(q)
                if zh:
                    problems = validate(name, text, zh)
                    if problems:
                        print("PLURAL %s[%s]: %s" % (name, q, "; ".join(problems)))
                        missing_plurals.append(name)
                    lines.append('        <item quantity="%s">%s</item>' % (q, escape_android(zh)))
            lines.append('    </plurals>')
    lines.append('</resources>')
    write(os.path.join(OUT_DIR, "strings.xml"), "\n".join(lines) + "\n")
    print("rendered %d strings and %d plurals; %d strings still fall back to English" %
          (len(string_map), len([n for n in plural_src if n in done_plurals and n not in missing_plurals]),
           len(entries) - len(string_map)))


def cmd_status(args):
    entries = base_entries()
    store = load_store()
    done = sum(1 for n, t in entries if store.get(n, ("", ""))[0] == digest(t))
    stale = [n for n, (h, _) in store.items() if n not in dict(entries) or store.get(n, ("",))[0] != digest(dict(entries).get(n, ""))]
    print("%d / %d translated (%.1f%%), %d stale or renamed entries in store" % (done, len(entries), 100.0 * done / max(1, len(entries)), len(stale)))


def main():
    p = argparse.ArgumentParser()
    p.add_argument("--work-dir")
    sub = p.add_subparsers(dest="cmd", required=True)
    e = sub.add_parser("extract")
    e.add_argument("--batch", type=int, default=170)
    a = sub.add_parser("apply")
    a.add_argument("file")
    sub.add_parser("render")
    sub.add_parser("status")
    args = p.parse_args()
    if args.work_dir:
        globals()["WORK"] = args.work_dir
    {"extract": cmd_extract, "apply": cmd_apply, "render": cmd_render, "status": cmd_status}[args.cmd](args)


if __name__ == "__main__":
    main()
