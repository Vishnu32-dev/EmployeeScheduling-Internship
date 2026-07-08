/**
 * Semicolon-delimited CSV: skip first 3 lines (title, subtitle, header row).
 * Data begins on line 4 (1-based).
 */
export function parseSemicolonCsvSkip3(text: string): string[][] {
  const lines = text
    .replace(/^\uFEFF/, "")
    .split(/\r?\n/)
    .map((l) => l.trim())
    .filter((l) => l.length > 0);

  const headerIdx = detectHeaderLineIndex(lines);
  const dataStart = headerIdx >= 0 ? headerIdx + 1 : Math.min(3, lines.length);

  const rows: string[][] = [];
  for (let i = dataStart; i < lines.length; i++) {
    rows.push(lines[i].split(";").map((c) => c.trim()));
  }
  return rows;
}

function detectHeaderLineIndex(lines: string[]): number {
  for (let i = 0; i < lines.length; i++) {
    const first = lines[i].split(";")[0]?.trim().toLowerCase() ?? "";
    if (
      first === "dealer_id" ||
      first === "asm_id" ||
      first === "rsm_id" ||
      first === "ch_id" ||
      first === "zd_id"
    ) {
      return i;
    }
  }
  return -1;
}
