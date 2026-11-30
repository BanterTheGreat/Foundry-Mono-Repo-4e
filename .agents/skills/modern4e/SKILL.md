---
name: modern4e
description: Modern 4e rulebook layout, local rules, content authoring, Typst conventions, and validation. Use when working on the rulebook or its content JSON, adapting published mechanics to its local rules, or changing the skill playtest charts.
---

# Modern 4e

This is a Typst rulebook for the author's semi-homebrew D&D 4e setup, titled by
`editionName` in `helpers/configuration.typ`. It centralizes character creation
and rules, combines community homebrew with the author's changes, and expands
out-of-combat specialization without sacrificing combat effectiveness. Treat the
local rules as authoritative when adapting published 4e material.

All paths below are relative to `src/modern4e/` unless stated otherwise.
This directory is a rulebook, never a Foundry module or deployment input.

For published D&D 4e lookups, compendium entry IDs, or `iws.mx/dnd` links, use
the local [4e-compendium skill](../4e-compendium/SKILL.md) to read or search
`content/compendium/` offline.

For explaining, running, or adapting Draw Steel Negotiation, use the
`draw-steel-negotiation` skill and read `DRAW_STEEL_NEGOTIATION.md`. It records
the source system; local rules remain authoritative for adaptations.

## Where to work

**A file is part of the book only if `main.typ` reaches it through imports.**
Follow imports from `main.typ` to the page before editing. Older versions still
sit beside live files and look current:

- `glossary/skill_checks.typ`, `glossary/background.typ`, and
  `glossary/bonds.typ` are outside the book. Live skill rules are in
  `glossary/skills.typ`.
- The ability-named files in `glossary/utility/` and
  `helpers/class_utilities.typ` are also outside the book. The utility chapter
  prints skill and power source utilities; class utility sections stay in the
  content catalog without printed pages.
- `templates/` holds starting points that may lag behind current pages.

The book's structure:

- `main.typ` sets typography, page geometry, cover, outline, ability
  highlighting, and chapter order. Chapters are collected with `showPages`.
- `ancestries/root.typ` and `classes/root.typ` assemble their sections. Classes
  are grouped by combat role. Register new pages in the relevant root.
- `ancestries/*.typ` and `classes/*.typ` hold page layout for each option.
- `glossary/` holds the other chapters. Files there mix layout with prose, and
  some rules and tables exist only in Typst.
- `helpers/theme.typ` owns shared colors, titles, banners, tables, feat and path
  rendering, and ability formatting. `helpers/power_content.typ` renders power
  cards from JSON. `helpers/classes.typ`, `helpers/class_reference.typ`,
  `helpers/class_content.typ`, and `helpers/ancestry_content.typ` render class
  and ancestry blocks.
- `images/` supplies illustrations and `svgs/` supplies layout icons.

## Content authoring

Classes, ancestries, powers, utilities, feats, paragon paths, themes, equipment,
rituals, and creation and advancement are authored in `content/` as JSON. Edit
the JSON for wording and mechanics, and Typst for layout and page breaks.

Before editing an area, read its `content/<area>/README.md` where one exists.
It is the contract for that area's schema, validator, and tests. The shared
contracts are in `docs/` at the repository root:
[content model](../../../docs/modern4e-content-model.md),
[power authoring](../../../docs/modern4e-power-authoring.md), and
[selection rules](../../../docs/modern4e-selection-rules.md).

- Keep stored IDs unchanged through renames and moves.
- Content text is literal data, never evaluated as Typst.
- Most of this content also builds into the Character Builder, so a schema or
  rules change can affect it as well as the PDF.
- The files in `content/paths/` named after classes use a simpler `paths` array
  read by `theme.pathBlocksFromJson`. `class-paths.json` and `zeitgeist.json`
  follow the structured path contract in that README.

## Rules

### Skills

The book uses the 2.0 skill system. Before changing skills, checks, or
skill-dependent content, read these sources:

| Subject | Source |
| --- | --- |
| Skill list, ranks, check formula, outcomes | `glossary/skills.typ` |
| DCs and the levels for Skill Points | `helpers/revised_rules.typ` |
| Starting training | `content/creation/standard.json` |
| Required rank for utility powers | introduction in `glossary/utility/skill-utilities.typ` and each card's prerequisite |

- Skills have ranks, bought with Skill Points.
- The GM picks the ability to fit the character's approach, so any skill can pair
  with any ability.
- In content data, a `proficiency` condition means Trained or better.
- Adapt older and published material to the current names: Intimidate is
  Command, Thievery is Finesse, Bluff is Deception, History and Society are
  Culture, Heal is Medicine, and Dungeoneering is Nature.
- Diplomacy and Perception have no single replacement. Choose a skill by what
  the character does, using the social check and noticing sections of
  [the skills design note](../../../src/modern4e/upcoming/2.0/SKILLS_OVERHAUL.md).
  Ask the user when the choice would change what an option does.
- For skill changes, check creation, feats, class and ancestry features, themes,
  paragon paths, utility prerequisites, and rituals for affected
  references. Read a utility card's own skill and mechanics; its file or
  section name may not match.

### Abilities, defenses, and advancement

Ability values are direct points, not stock ability scores. Starting allocation
and the level table come from `content/creation/standard.json`. Ability increase
and extra armor bonus levels come from `helpers/revised_rules.typ`; armor values
and ability caps come from `content/equipment/equipment.json`. Preserve local
formulas, prerequisites, advancement, and balance changes when adapting source
material.

Read `glossary/balance_changes.typ` and `glossary/quick_rules.typ` for
combat-rule edits. They include baseline expertise and defenses, intrinsic
bonuses, defense rolls, action-point stun relief, and main-ability melee basic
attacks.

### Campaign selection and completeness

`helpers/configuration.typ` selects ZEITGEIST or HOMEBREW and supplies the
edition name and footer version. The checked-in selection is ZEITGEIST.
`main.typ` includes the Themes and ZEITGEIST paragon path chapters only for that
selection, so the HOMEBREW branch in `glossary/themes.typ` currently never
prints. Revenant is separately commented out in `ancestries/root.typ`. Check
both mechanisms when changing campaign availability. Keep version changes and
release PDF generation within the requested scope.

The HOMEBREW theme text tells readers to ignore old skill-check bonuses pending
replacements; preserve that distinction.

The introduction calls the book largely complete through level 10, and
advancement levels 11 to 30 are marked `PROVISIONAL`. Paragon content does not
mean the higher-level ruleset is finished.

## 2.0 design notes and playtest charts

`upcoming/2.0/` holds design notes, many written before 2.0 became the book's
rules. Use them for reasoning and history. Where they disagree with the book or
`content/`, including status lines that call a change pending, the book and
`content/` win.

For the skill charts, edit `upcoming/2.0/skill-playtest-charts.html`. Its
assumptions are under **Playtest charts** in
[the skill mechanic note](../../../src/modern4e/upcoming/2.0/SKILL_MECHANIC_OVERHAUL.md);
the sections under **Earlier playtest variants** are superseded. Keep one line
per rank from its first available level through 30, highlighting of a hovered
line or legend label with the others dimmed, and a level slider showing exact
odds for every available rank.

## Typst coding style

- Use two-space indentation, double-quoted strings, and relative imports with
  forward slashes. Put imports at the top; match nearby namespace aliases or
  selective imports.
- Most functions, variables, and named arguments use camelCase, such as
  `skillsPage`, `className`, and `additionalRows`. Existing snake_case and
  hyphenated names remain valid conventions in their modules; retain them.
- Page modules usually expose a `namePage()` function. Keep presentation helpers
  separate from rule prose and compose pages through them.
- Prefer named arguments. Format larger calls and tuples across multiple lines
  with trailing commas. Preserve tuple syntax, including `(item,)` for one item.
- Write prose as Typst content blocks `[...]`, with `=`, `==`, and `===`
  headings, `*bold*` mechanical labels, `_italic_` flavor, and explicit line
  breaks as needed.
- Semicolons are common but not universal. Match the edited block.
- Reuse the page title, choice box, feat block, and table style helpers in
  `theme`, and `powerCard` for powers.
- JSON uses two-space indentation.
- Preserve deliberate `columns`, `grid`, `colbreak`, `pagebreak`, fixed image
  dimensions, and spacing adjustments. Pagination is part of the design.

The global ability-name show rule in `main.typ` works with `helpers/state.typ`.
Banner pages temporarily disable default highlighting. Keep state restoration
paired with those updates when editing banners.

## Validation

After any rulebook or content change, recompile from the monorepo root when the
Typst CLI is available. The user authorizes creating or overwriting `inDev.pdf`
in `src/modern4e/` as the temporary development build:

```sh
npm run typst:compile
# Or: make typst-compile
```

Run the tests for the areas you changed. Python suites are in `scripts/`, and
book-level Node suites are `scripts/test/modern4e-*.test.mjs` at the repository
root. [tests/README.md](../../../tests/README.md) lists the commands and the
Typst version they need.

The book requests Rokkitt, Merriweather, Bona Nova SC, and Alfa Slab One fonts.
Check missing-font warnings because substitutions can change pagination. Inspect
affected rendered pages for overflowing cards and tables, awkward column breaks,
stranded headings, image placement, footer contrast, and outline entries.
Shared-helper edits require checking representative pages across their consumers.

If Typst or fonts are unavailable, report the unperformed checks explicitly.
PDFs are ignored by `.gitignore`; use temporary validation output and preserve
existing release PDFs. Documentation-only edits need source and path
verification and a diff review, not a book rebuild.
