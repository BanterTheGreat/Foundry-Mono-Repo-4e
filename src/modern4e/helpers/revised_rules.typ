// Advancement schedules for the 2.0 PDF.
#let skillIncreases = (4, 8, 11, 14, 18, 21, 24, 28).map(level => (
  str(level), if level < 11 { 3 } else if level < 21 { 5 } else { 8 },
)).to-dict()

#let extraArmorLevels = (5, 9, 13, 17, 19, 25, 27, 29)

#let normalDcs = (
  14, 15, 15, 17, 17, 18, 18, 19, 19, 20,
  21, 22, 22, 24, 24, 25, 25, 26, 26, 27,
  28, 29, 29, 30, 30, 31, 31, 33, 33, 34,
)

#let skillNormalDcs = normalDcs.map(dc => dc - 3)
