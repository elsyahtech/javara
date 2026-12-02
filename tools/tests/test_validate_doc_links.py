import contextlib
import io
import tempfile
import unittest
from pathlib import Path

from tools.validate_doc_links import main, validate_links


class ValidateDocLinksTests(unittest.TestCase):
    def setUp(self) -> None:
        self.temporary_directory = tempfile.TemporaryDirectory()
        self.root = Path(self.temporary_directory.name) / "repository"
        self.docs = self.root / "docs"
        self.docs.mkdir(parents=True)

    def tearDown(self) -> None:
        self.temporary_directory.cleanup()

    def write(self, relative_path: str, content: str) -> Path:
        path = self.root / relative_path
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(content, encoding="utf-8")
        return path

    def check(self) -> tuple[int, int, list[str]]:
        return validate_links(self.docs, self.root)

    def test_relative_links_report_valid_and_missing_targets(self) -> None:
        self.write("docs/target.md", "# Available\n")
        self.write("docs/image.png", "placeholder")
        self.write(
            "docs/source.md",
            "[valid](target.md#available) ![image](image.png) "
            "[missing](missing.md)\n",
        )

        _, link_count, failures = self.check()

        self.assertEqual(link_count, 3)
        self.assertEqual(len(failures), 1)
        self.assertIn("missing target missing.md", failures[0])

    def test_atx_and_setext_heading_fragments_resolve(self) -> None:
        self.write(
            "docs/target.md",
            "## ATX Heading\n\nSetext Heading\n==============\n",
        )
        self.write(
            "docs/source.md",
            "[ATX](target.md#atx-heading) "
            "[Setext](target.md#setext-heading)\n",
        )

        self.assertEqual(self.check()[2], [])

    def test_duplicate_headings_receive_numbered_fragments(self) -> None:
        self.write("docs/target.md", "# Repeat\n\n# Repeat\n")
        self.write("docs/source.md", "[second](target.md#repeat-1)\n")

        self.assertEqual(self.check()[2], [])

    def test_explicit_html_id_and_name_anchors_resolve(self) -> None:
        self.write(
            "docs/target.md",
            '<span id="custom-id"></span>\n<a name="legacy-name"></a>\n',
        )
        self.write(
            "docs/source.md",
            "[id](target.md#custom-id) [name](target.md#legacy-name)\n",
        )

        self.assertEqual(self.check()[2], [])

    def test_query_and_fragment_are_separated_from_target_path(self) -> None:
        self.write("docs/target.md", "# Details\n")
        self.write("docs/source.md", "[details](target.md?view=full#details)\n")

        self.assertEqual(self.check()[2], [])

    def test_percent_encoded_path_resolves(self) -> None:
        self.write("docs/my page.md", "# Encoded Target\n")
        self.write("docs/source.md", "[encoded](my%20page.md#encoded-target)\n")

        self.assertEqual(self.check()[2], [])

    def test_links_in_fenced_and_inline_code_are_ignored(self) -> None:
        self.write(
            "docs/source.md",
            "`[inline](missing-inline.md)`\n\n"
            "```markdown\n[block](missing-block.md)\n```\n"
            "[valid](target.md)\n",
        )
        self.write("docs/target.md", "Target\n")

        _, link_count, failures = self.check()

        self.assertEqual(link_count, 1)
        self.assertEqual(failures, [])

    def test_external_uri_scheme_is_case_insensitive(self) -> None:
        self.write("docs/source.md", "[external](HTTPS://example.com/path)\n")

        _, link_count, failures = self.check()

        self.assertEqual(link_count, 0)
        self.assertEqual(failures, [])

    def test_directory_and_file_outside_docs_resolve(self) -> None:
        self.write(
            "docs/source.md",
            "[guide](guide/) [assets](assets/) "
            "[shared](../shared/ref.md#shared)\n",
        )
        self.write("docs/guide/README.md", "# Guide\n")
        self.write("docs/assets/image.png", "placeholder")
        self.write("shared/ref.md", "# Shared\n")

        self.assertEqual(self.check()[2], [])

    def test_cli_reports_errors_for_docs_outside_repository(self) -> None:
        external_docs = Path(self.temporary_directory.name) / "external-docs"
        external_docs.mkdir()
        (external_docs / "source.md").write_text(
            "[missing](missing.md)\n", encoding="utf-8"
        )
        output = io.StringIO()

        with contextlib.redirect_stdout(output):
            result = main([str(external_docs)])

        self.assertEqual(result, 1)
        self.assertIn(
            "ERROR: source.md:1: missing target missing.md", output.getvalue()
        )


if __name__ == "__main__":
    unittest.main()
