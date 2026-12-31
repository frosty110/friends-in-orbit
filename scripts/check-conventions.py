#!/usr/bin/env python3
"""Enforce the documentation and code conventions in features/_foundations/rules.md.

Seven checks. Six are hard gates that must always pass; the seventh is a
ratchet over pre-existing debt, so the build goes red only if the debt grows.

  A. rules.md citations resolve   (hard)  — `rules.md §Design 3` names a real rule
  B. PII-free layers              (hard)  — no logging in ui/domain/data/nav
  C. Markdown links resolve       (hard)  — no dangling relative doc links
  E. Page views follow the schema (hard)  : the header fields and section headings
                                            PAGE_VIEWS.md declares, once each, in order
  F. Green text reads positiveText (hard) : `colors.positive` is never passed as a
                                            `color =` outside ui/theme/ (rules.md Design 4)
  G. No badges                    (hard)  : no badge component, Material badge,
                                            badge-named function or launcher badge
                                            in app code, and no notification
                                            channel left to Android's default dot
                                            (rules.md Design 9, NOTIF-17)
  D. Undocumented requirement IDs (ratchet) — count may fall, never rise

Platforms. The Android app (android/, Kotlin) and the iPhone app (ios/, Swift)
are both scanned. A, B, D and G apply to both: rule citations, PII-free layers,
requirement IDs and badges are product rules, not Kotlin ones. F reads a
Compose theme API and stays Android-only until the iOS theme exists. ios/ holds
no Swift yet (see ios/README.md), so today the Swift legs scan nothing.

Usage:
    python3 scripts/check-conventions.py            # check, exit 1 on failure
    python3 scripts/check-conventions.py --update-baseline
    python3 scripts/check-conventions.py --quiet    # only print failures

No third-party dependencies, matching scripts/coverage-summary.py.
"""

from __future__ import annotations

import argparse
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
RULES_DOC = ROOT / "features" / "_foundations" / "rules.md"
PAGE_VIEWS_INDEX = ROOT / "features" / "PAGE_VIEWS.md"
PAGE_VIEWS_DIR = ROOT / "features" / "page-views"
BASELINE = Path(__file__).resolve().parent / "conventions-baseline.json"

KOTLIN_ROOTS = [ROOT / "android" / "app" / "src"]
# The iPhone app. Its layer folders (UI/, Domain/, Data/, Nav/) are planned in
# ios/README.md; B finds them by name, so they need not exist yet.
SWIFT_ROOTS = [ROOT / "ios"]
DOC_ROOTS = [ROOT / "features", ROOT / "docs", ROOT / "design", ROOT / "vision"]
DOC_FILES_EXTRA = [ROOT / "README.md", ROOT / "DESIGN.md", ROOT / "CLAUDE.md"]

# Layers that hold contact data. rules.md Code 4: no logging calls at all here —
# PII must never reach a log line, and call-site discipline is the first of the
# three layers that guarantee it. Infrastructure (notify/, calllog/, widget/)
# logs structured non-PII events and is deliberately not listed.
PII_FREE_PACKAGES = ["ui", "domain", "data", "nav"]
LOGGING_CALL = re.compile(r"\bTimber\s*\.|\bandroid\.util\.Log\b|(?<![\w.])Log\.[dviwe]\s*\(|(?<![\w.])println\s*\(")
# Swift's ways to write a log line. A `Logger(...)` built in a PII-bearing layer
# is the smell on its own: its `.debug(...)` calls look like any other method.
# `os.` is allowed in front: `os.Logger(...)` and `os.os_log(...)` are the
# module-qualified spellings of the same calls (a plain `.Logger(` after any
# other receiver is still not matched).
SWIFT_LOGGING_CALL = re.compile(
    r"(?<![\w.])(?:os\.)?(?:print|debugPrint|dump|NSLog|os_log|Logger)\s*\("
)

# `rules.md §Design 3`, `rules.md Design 3`, `rules.md design rule 5`,
# `rules.md Code 4` — and the bare `§Design 5` form used once in source.
CITE_NEAR_RULES = re.compile(
    r"rules\.md[\s,;:*/]*(?:§\s*)?(Design|Code)\s+(?:rule\s+)?(\d+)", re.IGNORECASE
)
CITE_SECTION = re.compile(r"§\s*(Design|Code)\s+(\d+)", re.IGNORECASE)

# A rule heading is `**Design 9: No badges.**`; older ones put a dash after the
# number, and both forms define the rule.
RULE_DEF = re.compile(r"^\*\*(Design|Code)\s+(\d+)(?:\s+\u2014|:)", re.MULTILINE)
ARCH_DEF = re.compile(r"^\*\*(ARCH-\d+)\s+—", re.MULTILINE)

REQUIREMENT_ID = re.compile(r"\b([A-Z][A-Z0-9]{2,9})-(\d{2})\b")

# Relative markdown links, minus anchors/external schemes.
MD_LINK = re.compile(r"\[[^\]]*\]\(([^)]+)\)")

# rules.md Design 4: green status text is `positiveText`; `positive` is a fill.
# A `color =` argument is how Text, Icon and the like take their colour, so
# `colors.positive` handed to one outside the theme layer is the smell. (A
# `positive` background on a badge is fine and is not matched.)
POSITIVE_AS_TEXT_COLOUR = re.compile(r"\bcolor\s*=\s*(?:OrbitTheme\.)?colors\.positive\b(?!Text)")

# rules.md Design 9: no badges. Nothing tags a row, card, title, avatar or icon
# with a small marker, so the app keeps no badge component to reach for. Each
# pattern is one way a badge comes back: the app's own retired components (and
# `ChipTone`, which only colours them), Material's badge, a composable named for
# one, and the launcher icon's count. `OrbitFilterChip` is a control, which
# Design 9 allows, and `\bOrbitChip\b` does not match it. Pattern order decides
# which description a line gets when it matches more than one.
BADGE_PATTERNS = [
    (re.compile(r"\b(?:OrbitChip|ListContextChip|CountBadge|MutedBadge|ChipTone|BadgedBox)\b"),
     "badge component"),
    (re.compile(r"\bBadge\s*\("), "Material badge"),
    # A receiver or type parameters (`fun Modifier.statusBadge(`) still name a badge.
    (re.compile(r"\bfun\s+(?:<[^>]*>\s*)?(?:[\w.]+\.)?\w*Badge\w*\s*\("), "badge-named function"),
    (re.compile(r"setShowBadge\(\s*true|\.setNumber\(|setBadgeIconType\(|ShortcutBadger"),
     "launcher badge"),
]

# The launcher dot needs no call to come back: Android shows it for any channel
# that does not say otherwise, so a channel built without `setShowBadge(false)`
# matches nothing above (NOTIF-17). Counted per file, each channel built needs
# its own `setShowBadge(false)`.
CHANNEL_BUILT = re.compile(r"\bNotificationChannel\s*\(|\bNotificationChannelCompat\.Builder\s*\(")
CHANNEL_NO_DOT = re.compile(r"setShowBadge\(\s*false\s*\)")

# The same rule in Swift. `.badge` covers SwiftUI's `.badge(...)` modifier, a
# notification's `content.badge = ...`, and asking for `.badge` permission in
# `requestAuthorization(options:)`: an app that asks to badge will. The rest set
# the icon's count directly, or name a function for one.
SWIFT_BADGE_PATTERNS = [
    (re.compile(r"\.badge\b"), "badge modifier, option or count"),
    (re.compile(r"\bapplicationIconBadgeNumber\b|\bsetBadgeCount\s*\("), "app icon badge"),
    (re.compile(r"\bfunc\s+(?:\w*Badge\w*|badge\w*)\s*[(<]"), "badge-named function"),
]

ONE_LINE_STRING = re.compile(r'"(?:\\.|[^"\\\n])*"')

# A Kotlin char literal: 'a', '\n', a '\u' escape, and the '"' that must not open a string.
CHAR_LITERAL = re.compile(r"'(?:\\u[0-9a-fA-F]{4}|\\.|[^'\\\n])'")


def kotlin_files() -> list[Path]:
    out: list[Path] = []
    for root in KOTLIN_ROOTS:
        if root.exists():
            out.extend(sorted(root.rglob("*.kt")))
    return out


def swift_files() -> list[Path]:
    out: list[Path] = []
    for root in SWIFT_ROOTS:
        if root.exists():
            out.extend(sorted(root.rglob("*.swift")))
    return out


def code_files() -> list[Path]:
    """Every app source file, both platforms: what A and D scan."""
    return kotlin_files() + swift_files()


def doc_files() -> list[Path]:
    out: list[Path] = []
    for root in DOC_ROOTS:
        if root.exists():
            out.extend(sorted(root.rglob("*.md")))
    out.extend(p for p in DOC_FILES_EXTRA if p.exists())
    return sorted(set(out))


def rel(path: Path) -> str:
    try:
        return str(path.relative_to(ROOT))
    except ValueError:
        return str(path)


# ── A. rules.md citations resolve ──────────────────────────────────────────────

def check_citations() -> list[str]:
    if not RULES_DOC.exists():
        return [f"{rel(RULES_DOC)} is missing — every `rules.md` citation dangles."]

    text = RULES_DOC.read_text(encoding="utf-8")
    defined = {(m.group(1).lower(), int(m.group(2))) for m in RULE_DEF.finditer(text)}
    if not defined:
        return [f"{rel(RULES_DOC)} defines no rules — expected `**Design N — …**` headings."]

    failures = []
    for path in code_files():
        body = path.read_text(encoding="utf-8", errors="replace")
        cited = set()
        for pattern in (CITE_NEAR_RULES, CITE_SECTION):
            for m in pattern.finditer(body):
                cited.add((m.group(1).lower(), int(m.group(2))))
        for section, number in sorted(cited):
            if (section, number) not in defined:
                failures.append(
                    f"{rel(path)}: cites {section.capitalize()} {number}, "
                    f"which {rel(RULES_DOC)} does not define"
                )
    return failures


# ── B. PII-free layers ─────────────────────────────────────────────────────────

def check_pii_layers() -> list[str]:
    failures = []
    base = ROOT / "android" / "app" / "src" / "main" / "java" / "app" / "orbit"
    for package in PII_FREE_PACKAGES:
        pkg = base / package
        if not pkg.exists():
            continue
        for path in sorted(pkg.rglob("*.kt")):
            for lineno, line in enumerate(
                path.read_text(encoding="utf-8", errors="replace").splitlines(), 1
            ):
                stripped = line.strip()
                # Comments discuss the rule constantly; only real calls count.
                if stripped.startswith(("*", "//", "/*")):
                    continue
                if LOGGING_CALL.search(line):
                    failures.append(
                        f"{rel(path)}:{lineno}: logging call in a PII-bearing layer "
                        f"(rules.md Code 4) — {stripped[:70]}"
                    )
    # Swift: a file is in a PII-bearing layer when any folder above it, inside
    # ios/, is named for one (`ios/Orbit/Domain/...`), in any case.
    for path in swift_files():
        layers = {part.lower() for part in path.relative_to(ROOT / "ios").parts[:-1]}
        if not layers & set(PII_FREE_PACKAGES):
            continue
        for lineno, line in enumerate(
            path.read_text(encoding="utf-8", errors="replace").splitlines(), 1
        ):
            stripped = line.strip()
            if stripped.startswith(("*", "//", "/*")):
                continue
            if SWIFT_LOGGING_CALL.search(line):
                failures.append(
                    f"{rel(path)}:{lineno}: logging call in a PII-bearing layer "
                    f"(rules.md Code 4): {stripped[:70]}"
                )
    return failures


# ── C. Markdown links resolve ──────────────────────────────────────────────────

def check_doc_links() -> list[str]:
    failures = []
    for path in doc_files():
        body = path.read_text(encoding="utf-8", errors="replace")
        for m in MD_LINK.finditer(body):
            target = m.group(1).strip()
            if not target or target.startswith(("http://", "https://", "#", "mailto:", "<")):
                continue
            target = target.split()[0]          # drop ` "title"`
            target = target.split("#", 1)[0]    # drop anchor
            if not target:
                continue
            resolved = (path.parent / target).resolve()
            if not resolved.exists():
                failures.append(f"{rel(path)}: link to `{target}` does not resolve")
    return failures


# ── E. Page views follow the schema ────────────────────────────────────────────

def page_view_schema() -> tuple[list[str], list[str]]:
    """The header fields and `##` headings from PAGE_VIEWS.md's fenced schema block.

    The schema is read from the doc rather than repeated here, so there is one
    place to change it, and a page view is held to exactly what the index says.
    """
    text = PAGE_VIEWS_INDEX.read_text(encoding="utf-8")
    marker = text.find("## Page view schema")
    block = re.search(r"```\n(.*?)```", text[marker:], re.DOTALL) if marker != -1 else None
    if not block:
        return [], []
    fields = re.findall(r"^\*\*([^*]+):\*\*", block.group(1), re.MULTILINE)
    headings = re.findall(r"^## (.+)$", block.group(1), re.MULTILINE)
    return fields, headings


def check_page_views() -> list[str]:
    fields, headings = page_view_schema()
    if not fields or not headings:
        return [f"{rel(PAGE_VIEWS_INDEX)} has no `## Page view schema` block to check page views against"]

    failures = []
    for path in sorted(PAGE_VIEWS_DIR.glob("*.md")):
        body = path.read_text(encoding="utf-8")
        for field in fields:
            if len(re.findall(rf"^\*\*{re.escape(field)}:\*\*", body, re.MULTILINE)) != 1:
                failures.append(f"{rel(path)}: header field `**{field}:**` must appear exactly once")
        found = re.findall(r"^## (.+)$", body, re.MULTILINE)
        if found != headings:
            failures.append(
                f"{rel(path)}: `##` headings are {found}; the schema is {headings} "
                f"(each once, in this order; see {rel(PAGE_VIEWS_INDEX)})"
            )
    return failures


# ── F. Green text reads positiveText ───────────────────────────────────────────

def check_positive_text_colour() -> list[str]:
    failures = []
    base = ROOT / "android" / "app" / "src" / "main" / "java" / "app" / "orbit"
    theme = base / "ui" / "theme"
    for path in sorted(base.rglob("*.kt")):
        if theme in path.parents:
            continue
        for lineno, line in enumerate(path.read_text(encoding="utf-8", errors="replace").splitlines(), 1):
            if line.strip().startswith(("*", "//", "/*")):
                continue
            if POSITIVE_AS_TEXT_COLOUR.search(line):
                failures.append(
                    f"{rel(path)}:{lineno}: colors.positive as a colour argument; green text reads "
                    f"colors.positiveText (rules.md Design 4): {line.strip()[:70]}"
                )
    return failures


# ── G. No badges ───────────────────────────────────────────────────────────────

def kotlin_code_lines(text: str) -> tuple[list[str], bool]:
    """Return the file's lines with their comments removed, and whether it scanned cleanly.

    B and F skip a line that starts with a comment marker. G needs more, because
    the retired components are named in comments that stay true after they go:
    a trailing note on a code line (Type.kt's `val label: TextStyle, // ...
    was `badge` until CountBadge went ...`) and a block comment's inner lines
    are not code either. So
    this reads the file as Kotlin does: `//` to the end of the line, `/* */`
    nested, neither inside a string or char literal, and a raw string may span
    lines. The list keeps one entry per source line, so line numbers hold.

    A file that ends inside a block comment or a raw string returns False: G
    then fails on that file rather than pass code it could not read (rules.md
    Code 3). String templates are not parsed; a quote inside `${...}` pairs off
    on its own line, which is enough for names and calls.
    """
    lines: list[str] = []
    buf: list[str] = []
    depth = 0       # block-comment nesting
    raw = False     # inside a """raw string"""
    i, n = 0, len(text)
    while i < n:
        ch = text[i]
        if ch == "\n":
            lines.append("".join(buf))
            buf = []
            i += 1
        elif depth:
            if text.startswith("/*", i):
                depth += 1
                i += 2
            elif text.startswith("*/", i):
                depth -= 1
                i += 2
            else:
                i += 1
        elif raw:
            if text.startswith('"""', i):
                # Quotes before the closing three belong to the string (`""""`).
                j = i
                while j < n and text[j] == '"':
                    j += 1
                buf.append(text[i:j])
                raw = False
                i = j
            else:
                buf.append(ch)
                i += 1
        elif text.startswith("//", i):
            end = text.find("\n", i)
            i = n if end == -1 else end
        elif text.startswith("/*", i):
            depth = 1
            i += 2
        elif text.startswith('"""', i):
            buf.append('"""')
            raw = True
            i += 3
        elif ch == '"':
            # An ordinary string ends at its closing quote or, malformed, at the line's end.
            j = i + 1
            while j < n and text[j] not in '"\n':
                j += 2 if text[j] == "\\" and j + 1 < n and text[j + 1] != "\n" else 1
            if j < n and text[j] == '"':
                j += 1
            buf.append(text[i:j])
            i = j
        else:
            m = CHAR_LITERAL.match(text, i)
            if m:
                buf.append(m.group(0))
                i = m.end()
            else:
                buf.append(ch)
                i += 1
    lines.append("".join(buf))
    return lines, depth == 0 and not raw


def check_no_badges() -> list[str]:
    failures = []
    base = ROOT / "android" / "app" / "src" / "main" / "java" / "app" / "orbit"
    for path in sorted(base.rglob("*.kt")):
        failures.extend(badge_failures(path, BADGE_PATTERNS))
    # Swift's comments and strings read the same way for this purpose (`//`,
    # nested `/* */`, `"..."`, `"""..."""`), so the Kotlin reader serves it.
    # Raw strings (`#"..."#`) are not parsed; a quote inside one pairs off on
    # its own line, as a template's does in Kotlin.
    for path in swift_files():
        failures.extend(badge_failures(path, SWIFT_BADGE_PATTERNS, blank_strings=True))
    return failures


def badge_failures(path: Path, patterns: list, blank_strings: bool = False) -> list[str]:
    """One source file's Design 9 findings, against its language's patterns.

    blank_strings empties every one-line string literal before matching. Swift
    needs it because `.badge` is short enough to turn up in prose inside a
    string; no Kotlin pattern does, and the Kotlin leg is left as it was.
    """
    raw_lines = path.read_text(encoding="utf-8", errors="replace").splitlines()
    code_lines, clean = kotlin_code_lines("\n".join(raw_lines))
    if not clean:
        return [
            f"{rel(path)}: ends inside a block comment or a raw string, so the badge "
            f"check (rules.md Design 9) cannot tell code from comment here"
        ]
    failures = []
    for lineno, (code, line) in enumerate(zip(code_lines, raw_lines), 1):
        if blank_strings:
            code = ONE_LINE_STRING.sub('""', code)
        for pattern, what in patterns:
            m = pattern.search(code)
            if m:
                failures.append(
                    f"{rel(path)}:{lineno}: {what} `{m.group(0).strip()}`; "
                    f"rules.md Design 9 allows no badges: {line.strip()[:70]}"
                )
                break
    # Android only: a notification channel puts a dot on the icon unless told not to.
    code = "\n".join(code_lines)
    built = len(CHANNEL_BUILT.findall(code))
    if built > len(CHANNEL_NO_DOT.findall(code)):
        failures.append(
            f"{rel(path)}: builds {built} notification channel(s) with fewer "
            f"`setShowBadge(false)` calls, and Android's default puts a dot on "
            f"Orbit's icon (rules.md Design 9, NOTIF-17)"
        )
    return failures


# ── D. Undocumented requirement IDs (ratchet) ──────────────────────────────────

def collect_requirement_ids() -> tuple[set[str], set[str]]:
    """Return (cited in app code, either platform; defined in docs)."""
    cited: set[str] = set()
    for path in code_files():
        body = path.read_text(encoding="utf-8", errors="replace")
        cited.update(f"{m.group(1)}-{m.group(2)}" for m in REQUIREMENT_ID.finditer(body))

    documented: set[str] = set()
    for path in doc_files():
        body = path.read_text(encoding="utf-8", errors="replace")
        documented.update(f"{m.group(1)}-{m.group(2)}" for m in REQUIREMENT_ID.finditer(body))

    return cited, documented


def check_id_ratchet(update: bool, quiet: bool) -> list[str]:
    cited, documented = collect_requirement_ids()
    undocumented = sorted(cited - documented)
    count = len(undocumented)

    if update:
        BASELINE.write_text(
            json.dumps(
                {
                    "_comment": (
                        "Ratchet baseline for scripts/check-conventions.py. "
                        "Requirement IDs cited in app code but defined in no spec. "
                        "This number may fall, never rise — see "
                        "features/_foundations/rules.md 'Known documentation debt'."
                    ),
                    "undocumented_requirement_ids": count,
                    "prefixes": sorted({i.split("-")[0] for i in undocumented}),
                    "ids": undocumented,
                },
                indent=2,
            )
            + "\n",
            encoding="utf-8",
        )
        print(f"baseline updated: {count} undocumented requirement IDs")
        return []

    if not BASELINE.exists():
        return [f"{rel(BASELINE)} is missing — run with --update-baseline once."]

    baseline = json.loads(BASELINE.read_text(encoding="utf-8"))
    allowed = baseline["undocumented_requirement_ids"]
    if count > allowed:
        # Name the IDs *this change* introduced, not the alphabetically-first
        # ones — the author needs to know which of theirs to document.
        added = sorted(set(undocumented) - set(baseline.get("ids", [])))
        detail = ", ".join(added[:10]) if added else ", ".join(undocumented[:10])
        return [
            f"undocumented requirement IDs rose to {count} (baseline {allowed}). "
            f"Define these in the owning feature spec — see rules.md "
            f"'Citing conventions': {detail}"
        ]

    if not quiet:
        trend = "unchanged" if count == allowed else f"down from {allowed} — update the baseline"
        print(f"  requirement-ID debt: {count} undocumented ({trend})")
    return []


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--update-baseline", action="store_true")
    parser.add_argument("--quiet", action="store_true")
    args = parser.parse_args()

    if args.update_baseline:
        check_id_ratchet(update=True, quiet=args.quiet)
        return 0

    checks = [
        ("rules.md citations resolve", check_citations()),
        ("PII-free layers (Code 4)", check_pii_layers()),
        ("markdown links resolve", check_doc_links()),
        ("page views follow the schema", check_page_views()),
        ("green text reads positiveText (Design 4)", check_positive_text_colour()),
        ("no badges (Design 9)", check_no_badges()),
    ]

    failed = False
    for name, failures in checks:
        if failures:
            failed = True
            print(f"FAIL  {name} — {len(failures)} problem(s):")
            for f in failures[:40]:
                print(f"        {f}")
            if len(failures) > 40:
                print(f"        … and {len(failures) - 40} more")
        elif not args.quiet:
            print(f"ok    {name}")

    ratchet = check_id_ratchet(update=False, quiet=args.quiet)
    if ratchet:
        failed = True
        print("FAIL  requirement-ID ratchet:")
        for f in ratchet:
            print(f"        {f}")
    elif not args.quiet:
        print("ok    requirement-ID ratchet")

    if failed:
        print("\nSee features/_foundations/rules.md and development-cycle.md.")
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
