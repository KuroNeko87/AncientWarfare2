# Documents

One place for each topic. If two files disagree, the one listed here for the topic is right.

| Question | File |
|---|---|
| Where are we today, what is next? | [PORT_STATUS.md](../PORT_STATUS.md) |
| Where is this going, how far is it, in numbers? | [MASTER_ROADMAP.md](MASTER_ROADMAP.md) |
| What is missing, and whose turn is it? | [BACKLOG.md](BACKLOG.md) |
| What is broken? | [ISSUE_REGISTER.md](ISSUE_REGISTER.md) |
| How do I test a milestone on my own computer? | [tools/verify/verify-aw2.ps1](../tools/verify/verify-aw2.ps1), usage at its top |
| What was tested, and what never? | [TEST_MATRIX.md](TEST_MATRIX.md), [performance-baseline.md](performance-baseline.md) |
| What changed, where does the code come from, under which license? | [CHANGES.md](../CHANGES.md) |
| Why is it like this? | [DECISIONS.md](DECISIONS.md) |
| Which feature of 1.12.2 is there? | [parity.md](parity.md) |
| How do I play it? What does each setting do? | [wiki/Home.md](wiki/Home.md), [wiki/Configuration.md](wiki/Configuration.md) |
| Which setting became what? | [config-map.csv](config-map.csv) |
| Which mods were tried? | [compat-matrix.csv](compat-matrix.csv), [compatibility-framework.md](compatibility-framework.md), [pack-migration-report.md](pack-migration-report.md) |
| Who may command whom, and what do claims allow? | [faction-integrations.md](faction-integrations.md) |
| Who is a hired NPC, and how do other mods refer to one? | [hired-people.md](hired-people.md) |
| How is it built? | [ARCHITECTURE.md](ARCHITECTURE.md) |
| How do I write datapacks and buildings? | [datapack-reference.md](datapack-reference.md), [schemas/](schemas), [building-authoring.md](building-authoring.md), `examples/` |
| Which buildings come with the mod, and how do I choose? | [wiki/Building-Packs.md](wiki/Building-Packs.md), [structure-library.csv](structure-library.csv), [structure-credits.md](structure-credits.md) |
| How does another mod give orders to soldiers? | [hired-people.md](hired-people.md#orders-to-soldiers) |
| What is in the old templates? | [structure-inventory.md](structure-inventory.md), [template-inventory.csv](template-inventory.csv) |
| What stands in for content of missing mods? | [replacement-matrix.csv](replacement-matrix.csv), [block-replacements.csv](block-replacements.csv), [entity-replacements.csv](entity-replacements.csv) |
| Plans and reviews of milestones | [plans/](plans), [audits/](audits) |
| What has to happen before a release? | [release/RELEASE_CHECKLIST.md](release/RELEASE_CHECKLIST.md) |
| How do we use Better Combat, and what do we not ship? | [better-combat.md](better-combat.md) |
| What is in the 1.21.1 pack? | [pack-1.21.md](pack-1.21.md) |
| How does the other 1.20.1 port differ? | [remaster-comparison.md](remaster-comparison.md) |

## For readers who look for other names

| Asked for | Here |
|---|---|
| PROJECT_STATUS | PORT_STATUS.md |
| DECISION_LOG | DECISIONS.md |
| PARITY_MATRIX | parity.md, config-map.csv, template-inventory.csv |
| PORTING (deliberate differences from the original, by subsystem) | CHANGES.md, "Different for players" |
| INTEROPERABILITY_MATRIX | [INTEROPERABILITY_MATRIX.md](INTEROPERABILITY_MATRIX.md); single jars in compat-matrix.csv |
| MODERNIZATION_BACKLOG | [MODERNIZATION_BACKLOG.md](MODERNIZATION_BACKLOG.md) |
| Release checklist and notes | release/ |
| wiki | [wiki/Home.md](wiki/Home.md), begun; the rest W-113 |

Not kept: `PORTING.md` and `DATAPACKS.md` (covered by CHANGES.md and the two guides), `dependencies.csv` (versions are in `gradle.properties` and the compatibility matrix), `LICENSE_AUDIT.md` (part of CHANGES.md until R0).
