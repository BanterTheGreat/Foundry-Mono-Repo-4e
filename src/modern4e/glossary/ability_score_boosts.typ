#import "../helpers/theme.typ" as theme

#let abilityBoostsPage() = [
  #theme.pageTitle(title: "Ability Score Boosts")

  At level 1, assign your abilities as described in your class. At levels 8, 14, and 28, choose three different abilities and give each one boost. You can choose your main ability. At level 21, all six abilities get a boost.

  = Applying a Boost

  Each boost raises the ability by 1 right away. If you boost Strength when it’s at +4, it goes up to +5.

  == Example

  Say you start with Strength +4, Constitution +3, and Wisdom +2. You choose those three abilities each time you get a choice.

  #table(
    columns: (auto, 1fr, 1fr, 1fr, 1.4fr),
    stroke: theme.tableDivider,
    fill: theme.defaultTableStyle(),
    inset: 5pt,
    table.header([*Level*], [*Strength*], [*Constitution*], [*Wisdom*], [*Other three*]),
    [1], [+4], [+3], [+2], [+1, 0, −1],
    [8], [+5], [+4], [+3], [+1, 0, −1],
    [14], [+6], [+5], [+4], [+1, 0, −1],
    [21], [+7], [+6], [+5], [+2, +1, 0],
    [28–30], [+8], [+7], [+6], [+2, +1, 0],
  )
]
