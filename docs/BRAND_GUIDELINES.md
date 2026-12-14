# LedgerPilot brand and interface

Positioning: a calm, precise workspace that gives businesses clarity for every financial decision. Voice: direct, professional, specific, and honest about what a record means.

## Identity

The original mark combines a ledger-shaped L with a rising directional path. The SVG is defined in `ledgerpilot-frontend/src/components/Brand.tsx`; the matching small-format mark is `public/favicon.svg`. Use the full wordmark in navigation and authentication, and the standalone mark for browser tabs. Leave at least a quarter mark width of clear space. Do not distort, add gradients to the mark, or replace it with unrelated finance clip art. For monochrome output, replace the gold square with a suitable single ink and preserve contrast in the inner mark.

## Palette and typography

| Purpose | Light | Dark |
| --- | --- | --- |
| Canvas | `#f5f6f2` | `#101c18` |
| Surface | `#ffffff` | `#182820` |
| Main text | `#172c24` | `#e3ece6` |
| Secondary text | `#61746a` | `#a4b8ab` |
| Primary action | `#173f35` | `#bad7c4` |
| Accent text | `#896c30` | `#d5b572` |
| Brand gold | `#c8a45a` | `#c8a45a` |

Use system sans-serif for navigation, controls, and data, and Georgia for editorial headings. No external font service is required. Use tabular numerals for metrics and Lucide outline icons at a consistent weight. Color supports status labels; it does not replace text.

Shared tokens and responsive behavior live in `src/index.css`. Prefer 8–16px component gaps, 12px card corners, restrained borders, and meaningful whitespace. Buttons describe actions. Use real HTML table headers, labelled form inputs, visible focus rings, keyboard-accessible dialogs, reduced-motion support, and persistent light/dark preference. Keep long tables scrollable within their own region on mobile.

Avoid promotional illustrations in accounting workflows. Empty states explain the next useful action, skeletons indicate loading, errors provide retry or correction, and success messages confirm saved changes. Show financial metrics only when backed by a defined API and clear accounting basis.
