# Release checklist

Nothing here is started. A release needs the owner's word for each of tag, publication and store pages.

## R0: is it ready to be judged?
- [ ] Every row of parity.md, config-map.csv and BACKLOG.md is done, dropped with a reason, or accepted as a known limit
- [ ] No open critical or high issue
- [ ] Licenses and credits: every file from elsewhere is named in CHANGES.md; nothing of the reference pack in the jar (`tools/check_artifact.py`)
- [ ] License review of the integration with Better Combat (W-111)

## R1: does it hold?
- [ ] Full reference pack starts, runs an hour, and restarts
- [ ] Two independent clients: trade, loot, claims, conquest
- [ ] Large battle and large settlement measured
- [ ] World of an earlier alpha opens, or the notes say that it does not

## R2: the candidate
- [ ] A fresh clone builds with the documented command
- [ ] The jar of that build, by checksum, passes T-01 to T-06
- [ ] Client and dedicated server, with and without the optional mods
- [ ] README, known limits, upgrade notes, changelog for players

## R3: publication, only when authorized
- [ ] Tag, release and store pages
- [ ] The published file is downloaded again and its checksum compared
