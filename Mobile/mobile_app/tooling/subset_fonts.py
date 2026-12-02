#!/usr/bin/env python3
"""Subset the bundled NotoSansSC TTFs to the characters the app actually uses.

Why: Flutter Web (CanvasKit) has no CJK fallback font, so the full 10.5MB
per-weight NotoSansSC TTFs are downloaded before any Chinese text renders,
which made the first cold visit show a blank page for a long time on slow
links (GitLab issue #4). Subsetting keeps the same file names, so pubspec
does not change.

What it does:
  1. Scans the UI text sources (all dart files under lib/, both arb files,
     web/index.html) and collects every character found.
  2. Merges in a fixed safety set: printable ASCII, common CJK punctuation,
     full-width forms and frequent unit symbols.
  3. Writes the deduplicated character set to tooling/font_charset.txt.
  4. Runs fontTools.subset (pyftsubset) over each weight, replacing the TTF
     in place. The name table is preserved so the family names stay intact.
  5. Verifies each output: size, family name and that every charset char
     still has a cmap entry.

Re-run this script after adding copy that introduces new (esp. rare) CJK
characters. See tooling/README-font-subsetting.md.

Usage: python3 tooling/subset_fonts.py   (run from the mobile_app root)
Requires: python3 with the fontTools package (pip install fonttools).
"""

import glob
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "assets" / "fonts"
# Full (unsubsetted) source fonts live here, git-ignored (~10.5MB each).
# The script never subsets the already-subsetted asset files: that would
# freeze the glyph coverage and silently drop newly added characters.
SOURCES = ROOT / "tooling" / "font-sources"
CHARSET_FILE = ROOT / "tooling" / "font_charset.txt"

WEIGHTS = ["Regular", "Medium", "Bold"]

# Text sources scanned for used characters. Dart sources are globbed; arb
# files are scanned in full so both the zh values and any Chinese inside en
# values are covered. test/ is included because widget/golden tests render
# fixture strings through the bundled fonts — a missing glyph there shows up
# as golden pixel diffs.
SCAN_GLOBS = ["lib/**/*.dart", "test/**/*.dart", "integration_test/**/*.dart"]
SCAN_FILES = [
    "lib/l10n/app_zh.arb",
    "lib/l10n/app_en.arb",
    "web/index.html",
]

# Fixed safety additions (beyond scanned text):
# - U+0020-U+007E printable ASCII (letters, digits, punctuation)
# - CJK punctuation block subset, full-width forms, common symbols
EXTRA_RANGES = [
    (0x0020, 0x007E),  # ASCII printable
    (0x00A0, 0x00FF),  # Latin-1 supplement (© ° ± × é etc.)
    (0x2010, 0x2027),  # hyphens, dashes, quote marks, ellipsis, bullet
    (0x2030, 0x203A),  # per-mille, primes, guillemets
    (0x20AC, 0x20AC),  # euro sign
    (0x2103, 0x2103),  # degree celsius
    (0x2212, 0x2212),  # minus sign
    (0x3000, 0x3017),  # CJK punctuation (。、《》【】 etc.)
    (0x30FB, 0x30FB),  # katakana middle dot
    (0xFF01, 0xFF5E),  # full-width forms (！＂＃ digits ％ etc.)
]

# Characters observed in product copy but easy to miss in scans (units,
# math, misc symbols). Cheap to include.
EXTRA_CHARS = "℃℉㎡㎏㎝㎜kmh%‰§¶†‡‰←→↑↓↔⇒∈∉∑∏√∞≠≈≡≤≥±×÷¬µΩåäöüßÅÄÖÜçÇèéêëàâïôûùüœŒãõñÑáíóúÁÉÍÓÚÀÂÛÏÎŁłŠšŽžĆćĐđ"


def collect_charset() -> str:
    chars: set[str] = set()

    files: list[Path] = []
    for pattern in SCAN_GLOBS:
        files.extend(p for p in ROOT.glob(pattern) if p.is_file())
    for rel in SCAN_FILES:
        p = ROOT / rel
        if p.exists():
            files.append(p)

    for path in sorted(files):
        text = path.read_text(encoding="utf-8", errors="replace")
        chars.update(text)

    for lo, hi in EXTRA_RANGES:
        chars.update(chr(cp) for cp in range(lo, hi + 1))
    chars.update(EXTRA_CHARS)

    # Drop control chars and line breaks; keep everything printable.
    cleaned = sorted(c for c in chars if not c.isspace() or c == " ")
    return "".join(cleaned)


def subset_font(weight: str, text_file: Path) -> set[str]:
    """Subset the full source font for [weight] into assets/fonts.
    Returns the charset chars the source font actually supports (used later
    to assert zero coverage loss)."""
    from fontTools.ttLib import TTFont  # local: verification-only import

    source = SOURCES / f"NotoSansSC-{weight}.ttf"
    if not source.exists():
        raise SystemExit(
            f"missing full source font: {source}\n"
            "Put the unsubsetted NotoSansSC TTFs into tooling/font-sources/ "
            "(see tooling/README-font-subsetting.md) — subsetting the already "
            "subsetted assets would freeze glyph coverage."
        )
    target = ASSETS / f"NotoSansSC-{weight}.ttf"

    source_cmap = TTFont(str(source)).getBestCmap()
    charset = text_file.read_text(encoding="utf-8")
    supported = {c for c in charset if ord(c) in source_cmap}

    # --name-IDs='*' keeps the whole name table (family names intact);
    # --layout-features='*' keeps GSUB/GPOS features for shaping quality.
    cmd = [
        sys.executable,
        "-m",
        "fontTools.subset",
        str(source),
        f"--text-file={text_file}",
        "--name-IDs=*",
        "--layout-features=*",
        "--notdef-outline",
        "--recommended-glyphs",
        f"--output-file={target}",
    ]
    subprocess.run(cmd, check=True, capture_output=True, text=True)
    size_mb = target.stat().st_size / 1e6
    print(f"{target.name}: subsetted from {source.stat().st_size/1e6:.2f} MB "
          f"-> {size_mb:.2f} MB")
    return supported


def verify(weight: str, supported: set[str]) -> None:
    from fontTools.ttLib import TTFont  # local: verification-only import

    ttf = ASSETS / f"NotoSansSC-{weight}.ttf"
    font = TTFont(str(ttf))
    family = font["name"].getDebugName(1)
    subfamily = font["name"].getDebugName(2)
    glyphs = font["maxp"].numGlyphs
    cmap = font.getBestCmap()
    # Chars the original font did not cover (emoji etc.) are rendered by the
    # platform fallback and are NOT expected in the subset.
    missing = sorted(c for c in supported if ord(c) not in cmap)
    size_mb = ttf.stat().st_size / 1e6
    print(
        f"  verify {weight}: family='{family}' subfamily='{subfamily}' "
        f"glyphs={glyphs} size={size_mb:.2f}MB missing={len(missing)}"
    )
    if size_mb >= 2:
        raise SystemExit(f"{ttf.name} exceeds the 2MB guard limit")
    if missing:
        sample = "".join(missing[:30])
        raise SystemExit(f"{ttf.name} lost {len(missing)} chars, e.g. {sample!r}")


def main() -> None:
    print("Collecting charset ...")
    charset = collect_charset()
    CHARSET_FILE.write_text(charset, encoding="utf-8")
    print(f"Charset: {len(charset)} unique chars -> {CHARSET_FILE}")

    supported_per_weight = {}
    for weight in WEIGHTS:
        supported_per_weight[weight] = subset_font(weight, CHARSET_FILE)

    print("Verifying ...")
    for weight in WEIGHTS:
        verify(weight, supported_per_weight[weight])

    print("Done.")


if __name__ == "__main__":
    main()
