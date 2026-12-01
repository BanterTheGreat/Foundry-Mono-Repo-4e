// Skill Point awards by character level.
#let skillIncreases = (
  "3": 3, "5": 1, "7": 3, "9": 1,
  "11": 5, "13": 5, "15": 3, "17": 5, "19": 3,
  "21": 8, "23": 8, "25": 5, "27": 8, "29": 5,
)

#let extraArmorLevels = (5, 9, 13, 17, 19, 25, 27, 29)

#let normalDcs = (
  14, 15, 15, 17, 17, 18, 18, 19, 19, 20,
  21, 22, 22, 24, 24, 25, 25, 26, 26, 27,
  28, 29, 29, 30, 30, 31, 31, 33, 33, 34,
)

#let skillNormalDcs = range(1, 31).map(level => {
  let mainAbility = if level < 14 { 4 } else if level < 28 { 5 } else { 6 }
  let benchmarkRank = if level < 4 { 3 } else if level < 11 { 5 } else if level < 21 { 7 } else { 9 }
  calc.floor(level / 2) + mainAbility + benchmarkRank + 5
})
