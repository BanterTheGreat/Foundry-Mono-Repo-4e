#import "../helpers/revised_rules.typ" as revised
#import "../helpers/theme.typ" as theme

#let rulesTable(columns, headers, rows) = table(
  columns: columns,
  stroke: theme.tableDivider,
  fill: theme.defaultTableStyle(),
  align: left,
  inset: 5pt,
  table.header(..headers.map(strong)),
  ..rows.flatten().map(value => if type(value) == int { str(value) } else { value }),
)

#let dcTable(start) = rulesTable(
  (auto, 1fr, 1fr, 1fr, 1fr, 1fr),
  ("Level", "Very Easy", "Easy", "Normal", "Hard", "Very Hard"),
  range(start, start + 10).map(level => {
    let normal = revised.skillNormalDcs.at(level - 1)
    (level, ..(-6, -3, 0, 3, 6).map(offset => normal + offset))
  }),
)

#let skillsPage() = [
  #theme.pageTitle(title: "Skills & Checks")

  #columns(2)[
    = Making a check
    Tell the GM what you want to do and how you plan to do it. If the result is uncertain, the GM chooses the skill that fits the task and the ability that fits your approach. Roll *1d20 + half your level (rounded down) + your skill rank bonus*. Add half your ability points, rounded down, and any other bonuses or penalties that apply. If the ability is at −1, take a −2 penalty instead. If the ability is at −2 or lower, use the full penalty.

    When no skill fits, make an ability check. Roll *1d20 + half your level (rounded down) + your full ability points*, along with any other bonuses or penalties that apply.

    You might roll Dexterity with Stealth to slip past a lookout, or Wisdom with Stealth to spot a lookout who's hiding. You could use Charisma with Command to give an order, or Strength with Command to back up a threat by bending the bars of a gate.

    == Skill training
    Your class banner lists the skill you start Trained in or gives you a choice. Choose three other skills to start Trained in. Intelligence gives no extra skills. The rest start Untrained, except for any skill your theme grants at Novice.

    == Raising your ranks
    At certain levels, you get a fresh pool of Skill Points. Spend them to raise skills one rank at a time. You can split points across skills or buy several ranks in one skill as long as you stay within the rank limit. Any points left over expire when you reach your next level. In the *Heroic* tier, you can increase a skill up to Expert, in *Paragon*, Adept, and in *Epic*, Master


      #rulesTable(
        (1fr, auto, 1fr),
        ("Skill Points to Unlock", "Rank", "Skill Bonus"),
        (
          (1, "Novice", "+1"),
          (2, "Trained", "+3"),
          (3, "Expert", "+5"),
          (5, "Adept", "+7"),
          (8, "Master", "+9"),
        ),
      )

    For example: At level 4, you could spend all 3 points to raise a Trained skill to Expert, or spend 2 to raise a Novice skill to Trained and 1 to make another skill Novice.

    #colbreak()
    = The skill list <revised-skill-list>
    #rulesTable(
      (auto, auto, 1fr),
      ("Group", "Skill", "Use it to"),
      (
        ("Physical", "Athletics", "Climb, jump, swim, or vault over obstacles."),
        ("Physical", "Acrobatics", "Balance, tumble, or slip out of a restraint."),
        ("Physical", "Endurance", "Keep going through fatigue, harsh weather, or other physical strain."),
        ("Intrigue", "Stealth", "Move quietly, stay hidden, or spot someone trying to do the same."),
        ("Intrigue", "Finesse", "Perform acts of careful handwork."),
        ("Expertise", "Arcana", "Understand spells, wards, and enchanted devices."),
        ("Expertise", "Occultism", "Interpret omens, curses, and hauntings, or contact a spirit through a rite."),
        ("Expertise", "Crafting", "Make, repair, or examine objects, structures, and mechanisms."),
        ("Expertise", "Medicine", "Treat injuries, diagnose illness, or recognize signs of a wound."),
        (
          "Expertise",
          "Nature",
          "Read terrain and weather, track creatures, or identify plants, animals, and natural hazards, including underground.",
        ),
        ("Expertise", "Culture", "Recall history or understand local customs, laws, and institutions."),
        (
          "Expertise",
          "Religion",
          "Recognize religious symbols, beliefs, and rites, or identify undead and their traits.",
        ),
        ("Social", "Insight", "Read someone's emotions and intentions from what they say and do."),
        ("Social", "Streetwise", "Find people or information through informal local networks."),
        ("Social", "Deception", "Get someone to act on a lie, cover story, or misleading impression."),
        ("Social", "Command", "Get someone to act right away through authority, resolve, or a credible threat."),
      ),
    );
  ]



  #pagebreak()

  #columns(2)[
    == How to assign difficulty
    Pick a challenge level and a difficulty. Use the party's level as a starting point for challenges on par with the party. The target number is the Difficulty Class (DC). Compare the check total to the DC for the difficulty you chose.

    #rulesTable(
      (1fr, 2fr),
      ("Check total", "Outcome"),
      (
        (">.DC + 9", "Perfect success. You get what you were trying for."),
        (">=DC", "Success with a minor hurdle. You get what you wanted and face a cost or complication."),
        ("<DC", "Failure."),
      ),
    )

    A natural 1 is a failure. A natural 20 is a critical success, which gives you an extra benefit. Use the die result in either case, regardless of your total.

    Say you’re level 4 and you try to pick a Normal level 4 lock. You add +2 for half your level, +2 for half your Dexterity of +4, and +5 for Expert Finesse. That’s +9 against DC 14. Roll a 5 and you open the lock with a complication. Roll a 14 and it opens without trouble.

    #colbreak();

    == Skill check DCs
    For an ability check, add 3 to the listed DC.

    #dcTable(1),

    #dcTable(11),

    #dcTable(21),
  ]
]
