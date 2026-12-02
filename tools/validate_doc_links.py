#!/usr/bin/env python3
"""Validate a documented subset of relative Markdown links and heading fragments."""

from __future__ import annotations

import argparse
import re
import sys
from pathlib import Path
from urllib.parse import unquote, urlsplit


VERSION = "1.2.0"
LINK_PATTERN = re.compile(
    r"!?\[(?:\\.|[^\]])*\]\(\s*(?:<(?P<angle>[^>]+)>|(?P<bare>(?:\\.|[^)\s])+))"
)
HEADING_PATTERN = re.compile(r"^ {0,3}#{1,6}\s+(.+?)\s*#*\s*$")
SETEXT_PATTERN = re.compile(r"^ {0,3}(?:=+|-+)\s*$")
FENCE_PATTERN = re.compile(r"^ {0,3}(`{3,}|~{3,})")
INLINE_CODE_PATTERN = re.compile(r"(`+)(.*?)\1", re.DOTALL)
ANCHOR_PATTERN = re.compile(
    r"""\b(?:id|name)\s*=\s*["']([^"']+)["']""", re.IGNORECASE
)
INLINE_LINK_PATTERN = re.compile(r"!\[([^\]]+)\]\([^)]+\)")
HTML_TAG_PATTERN = re.compile(r"<[^>]*>")


def remove_fenced_blocks(text: str) -> str:
    output: list[str] = []
    fence_char: str | None = None
    fence_length = 0

    for line in text.splitlines():
        match = FENCE_PATTERN.match(line)
        if match:
            marker = match.group(1)
            if fence_char is None:
                fence_char = marker[0]
                fence_length = len(marker)
            elif marker[0] == fence_char and len(marker) >= fence_length:
                fence_char = None
                fence_length = 0
            output.append("")
        elif fence_char is None:
            output.append(line)
        else:
            output.append("")

    return "\n".join(output)


def remove_inline_code_spans(text: str) -> str:
    def blank_code(match: re.Match[str]) -> str:
        return "".join(
            "\n" if character == "\n" else " " for character in match.group()
        )

    return INLINE_CODE_PATTERN.sub(blank_code, text)


def heading_slug(heading: str) -> str:
    heading = INLINE_LINK_PATTERN.sub(r"\1", heading)
    heading = re.sub(r"`([^`]*)`", r"\1", heading)
    heading = HTML_TAG_PATTERN.sub("", heading).strip().lower()
    heading = "".join(
        character
        for character in heading
        if character.isalnum() or character in {" ", "-", "_"}
    )
    return re.sub(r"\s+", "-", heading).strip("-")


def markdown_anchors(path: Path) -> set[str]:
    text = remove_fenced_blocks(path.read_text(encoding="utf-8"))
    lines = text.splitlines()
    anchors: set[str] = set()
    slug_counts: dict[str, int] = {}

    for index, line in enumerate(lines):
        heading = HEADING_PATTERN.match(line)
        heading_text = heading.group(1) if heading else None
        if (
            heading_text is None
            and line.strip()
            and index + 1 < len(lines)
            and SETEXT_PATTERN.match(lines[index + 1])
        ):
            heading_text = line.strip()

        if heading_text is not None:
            slug = heading_slug(heading_text)
            count = slug_counts.get(slug, 0)
            slug_counts[slug] = count + 1
            anchors.add(slug if count == 0 else f"{slug}-{count}")

        anchors.update(ANCHOR_PATTERN.findall(remove_inline_code_spans(line)))

    return anchors


def is_external(target: str) -> bool:
    if target.startswith("//"):
        return True
    return urlsplit(target).scheme.lower() in {
        "http",
        "https",
        "mailto",
        "tel",
        "data",
    }


def resolve_target(source: Path, target: str) -> tuple[Path, str]:
    parsed = urlsplit(target)
    fragment = unquote(parsed.fragment)
    raw_path = unquote(parsed.path)

    if raw_path:
        destination = (source.parent / raw_path).resolve()
        if destination.is_dir() and (destination / "README.md").is_file():
            destination = destination / "README.md"
    else:
        destination = source.resolve()

    return destination, fragment


def validate_links(
    docs_dir: Path, repository: Path
) -> tuple[int, int, list[str]]:
    markdown_files = sorted(docs_dir.rglob("*.md"))
    anchor_cache: dict[Path, set[str]] = {}
    unresolved: list[str] = []
    relative_links = 0

    for source in markdown_files:
        text = remove_inline_code_spans(
            remove_fenced_blocks(source.read_text(encoding="utf-8"))
        )
        for match in LINK_PATTERN.finditer(text):
            target = match.group("angle") or match.group("bare") or ""
            target = target.replace("\\ ", " ")
            if not target or is_external(target):
                continue

            relative_links += 1
            destination, fragment = resolve_target(source, target)
            try:
                display_path = source.relative_to(repository)
            except ValueError:
                display_path = source.relative_to(docs_dir)
            location = (
                f"{display_path}:{text.count(chr(10), 0, match.start()) + 1}"
            )

            if not destination.exists():
                unresolved.append(f"{location}: missing target {target}")
                continue

            if fragment and destination.suffix.lower() == ".md":
                anchors = anchor_cache.setdefault(
                    destination, markdown_anchors(destination)
                )
                if fragment not in anchors and fragment.lower() not in {
                    anchor.lower() for anchor in anchors
                }:
                    unresolved.append(f"{location}: missing fragment {target}")

    return len(markdown_files), relative_links, unresolved


def main(argv: list[str] | None = None) -> int:
    repository = Path(__file__).resolve().parents[1]
    parser = argparse.ArgumentParser(
        description="Check relative Markdown targets and heading fragments."
    )
    parser.add_argument(
        "docs_dir",
        nargs="?",
        type=Path,
        default=repository / "docs",
        help="Markdown documentation root (default: repository docs/)",
    )
    args = parser.parse_args(argv)
    docs_dir = args.docs_dir.resolve()

    if not docs_dir.is_dir():
        parser.error(f"documentation directory does not exist: {docs_dir}")

    markdown_count, relative_links, unresolved = validate_links(
        docs_dir, repository
    )

    print(f"Checker version: {VERSION}")
    print(f"Markdown files scanned: {markdown_count}")
    print(f"Relative links checked: {relative_links}")
    print(f"Unresolved targets/fragments: {len(unresolved)}")
    for failure in unresolved:
        print(f"ERROR: {failure}")

    return 1 if unresolved else 0


if __name__ == "__main__":
    sys.exit(main())
