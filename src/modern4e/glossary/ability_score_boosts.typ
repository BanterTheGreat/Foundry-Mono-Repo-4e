#import "../helpers/theme.typ" as theme

#let abilityBoostsPage() = [
  #theme.pageTitle(title: "Ability Score Boosts")

  At level 1, assign your abilities as described in your class. At levels 8, 14, and 28, choose three different abilities and give each one boost. You can choose your main ability. At level 21, all six abilities get a boost.

  = Applying a Boost

  If your ability is *below +4*, raise it by 1. A single boost can take you from +3 to +4.

  If your ability is *+4 or higher*, it takes two boosts to raise it by 1. The first time, mark a note beside that ability. The next time you boost that ability, erase the mark and raise the ability by 1. The mark stays there even if you choose other abilities at your next level. Use the same rule for each of your six boosts at level 21.

  == Example

  Say you start with Strength +4, Constitution +3, and Wisdom +2. You choose those three abilities each time you get a choice.

  #table(
    columns: (auto, 1fr, 1fr, 1fr, 1.4fr, 2fr),
    stroke: theme.tableDivider,
    fill: theme.defaultTableStyle(),
    inset: 5pt,
    table.header([*Level*], [*Strength*], [*Constitution*], [*Wisdom*], [*Other three*], [*Banked boosts*]),
    [1], [+4], [+3], [+2], [+1, 0, −1], [None],
    [8], [+4], [+4], [+3], [+1, 0, −1], [Strength],
    [14], [+5], [+4], [+4], [+1, 0, −1], [Constitution],
    [21], [+5], [+5], [+4], [+2, +1, 0], [Strength, Wisdom],
    [28–30], [+6], [+5], [+5], [+2, +1, 0], [Constitution],
  )

  At level 21, Constitution goes up to +5 because you banked a boost at level 14. Strength and Wisdom each bank a boost that you use at level 28.
]
