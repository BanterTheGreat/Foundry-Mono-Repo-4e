import assert from "node:assert/strict";
import { execFileSync, spawnSync } from "node:child_process";
import { fileURLToPath } from "node:url";
import test from "node:test";

const book = fileURLToPath(new URL("../../src/modern4e/", import.meta.url));
const typst = process.env.TYPST_BIN || "typst";

test("Modern 4e 2.0 uses the new advancement, armor, and DCs", (t) => {
  const probe = spawnSync(typst, ["--version"], { encoding: "utf8" });
  if (!process.env.TYPST_BIN && probe.error?.code === "ENOENT") {
    t.skip("Typst is unavailable. Set TYPST_BIN to run the rulebook checks.");
    return;
  }
  assert.equal(probe.status, 0, probe.error?.message ?? probe.stderr);

  const expression = `{
    import "/helpers/revised_rules.typ" as revised
    import "/helpers/creation_content.typ" as creation
    import "/helpers/equipment.typ" as equipment
    import "/helpers/class_content.typ" as classes
    let rows = creation.tableCells().chunks(5)
    (
      revisedSkills: query(<revised-skill-list>).len(),
      advancement: (4, 8, 14, 18, 21, 28).map(level => rows.at(level - 1).at(1).text),
      attackBonusRows: rows.enumerate()
        .filter(((_, row)) => repr(row.at(2)).contains("player attack bonus"))
        .map(((index, row)) => (index + 1, row.at(2).text)),
      plate: equipment.armorRow(equipment.entries.at("modern4e.armor.plate")),
      hide: equipment.armorRow(equipment.entries.at("modern4e.armor.hide")).at(1),
      armorCaps: ("light-armor", "heavy-armor").map(id => equipment.sectionRows(
        equipment.catalog.sections.find(section => section.id == id),
        showAbilityCap: true,
      ).chunks(5).map(row => row.last())),
      skillPoints: revised.skillIncreases,
      extraArmor: revised.extraArmorLevels,
      tableAcIncreases: rows.enumerate()
        .filter(((_, row)) => repr(row.at(2)).contains("+1 AC"))
        .map(((index, _)) => index + 1),
      normalDcs: revised.normalDcs,
      classTraining: ("rogue", "wizard").map(name => {
        let class = classes.entry("modern4e.class." + name)
        repr(classes.classReference(class))
      }),
    )
  }`;
  const revised = JSON.parse(execFileSync(
    typst, ["query", "--root", ".", "-", "<rule-checks>", "--field", "value", "--one"], {
      cwd: book,
      encoding: "utf8",
      input: `#include "main.typ"\n#context [#metadata(${expression}) <rule-checks>]`,
    },
  ));
  assert.equal(revised.revisedSkills, 1);
  assert.deepEqual(revised.advancement, [
    "—", "Boost 3 different abilities", "Boost 3 different abilities",
    "—", "Boost all six abilities", "Boost 3 different abilities",
  ]);
  assert.deepEqual(revised.attackBonusRows.map(([level]) => level), [8, 21]);
  assert.match(revised.attackBonusRows[0][1], /player attack bonus \+1 total/);
  assert.match(revised.attackBonusRows[1][1], /player attack bonus \+2 total/);
  assert.deepEqual(revised.plate.slice(1), ["+7", "-1", "-1"]);
  assert.equal(revised.hide, "+3");
  assert.deepEqual(revised.armorCaps, [["+3", "+3", "+3"], ["0", "0", "0"]]);
  assert.deepEqual(revised.skillPoints, { 4: 3, 8: 3, 11: 5, 14: 5, 18: 5, 21: 8, 24: 8, 28: 8 });
  assert.deepEqual(revised.extraArmor, [5, 9, 13, 17, 19, 25, 27, 29]);
  assert.deepEqual(revised.tableAcIncreases, revised.extraArmor);
  assert.deepEqual(revised.normalDcs, [
    14, 15, 15, 17, 17, 18, 18, 19, 19, 20,
    21, 22, 22, 24, 24, 25, 25, 26, 26, 27,
    28, 29, 29, 30, 30, 31, 31, 33, 33, 34,
  ]);
  assert.match(revised.classTraining[0], /strong\(body: \[Skills\]\).*?\[Stealth, Finesse or Deception\]/s);
  assert.match(revised.classTraining[1], /strong\(body: \[Skills\]\).*?\[Arcana\]/s);
});
