# Two-tablet synchronisation

One tablet is the master and the other the slave. The master takes the instrument readings and so
owns the stations and legs. Both can draw. Every tablet has the same survey, kept level by sending
whole snapshots over Bluetooth whenever something changes.

## Roles

- Master: waits for the slave to call (RFCOMM server socket with `SyncManager.SERVICE_UUID`). Its
  stations, legs and trip replace the slave's. Where the two sketches disagree, the master wins.
- Slave: keeps calling the master chosen in Settings, Two tablets. It cannot change the master's
  stations. On the first link its survey must be empty (see below); it then takes over the master's.

The role can be set to automatic, in which case the tablet that has been paired with a survey
instrument (a remembered device, or a paired device that `InstrumentType` recognises) is the master
and the other is the slave. It is worked out when the link is started, so after pairing an
instrument, tap the link status in Settings to start again.

The role, the master's address and the link key are in `SyncPreferences`. Settings are in
`SettingsActivity.SyncFragment`.

## Snapshot

`SurveySnapshot.assemble` makes one JSON message holding the data, the plan and elevation sketches
(in the usual file formats), the custom-symbol library, the sender's role, the survey name and the
format number. `SyncFraming` puts a length in front of each message so it can be read back from the
stream. `SurveySnapshot.apply` takes one in.

Stations and legs are replaced in place (`Survey.replaceDataWith`) so that open screens keep
working, and the cross-sections of the sketches are moved onto the new station objects by name
(`Sketch.rebindCrossSections`).

## Merging sketches

Every `SketchDetail` has an id. An edit is a removal of the old detail and the addition of a new one,
so merging is a union by id. `Sketch.removedIds` remembers the ids of removed details (undo takes an
id back out of it) so a removal on one tablet is not undone by a merge with the other. `mergeFrom`
does the union, in place, and also merges the sub-sketches of cross-sections.

The galleries' offsets and styles are one value as far as merging goes: `Sketch.viewStamp` is the
time of the last change, the later one wins, and a tie goes to the master.

## Keeping level

`SyncManager.notifyLocalChange` is called by `SurveyManager` on autosave and when the survey is
announced as updated, and sends after a short delay. A check every 15 seconds sends anything that
was missed. A snapshot equal to the one sent last is not sent. A snapshot that is merged in is not
sent back unless it changed something here that the other tablet lacks.

## First link and safety

A slave remembers which master survey its survey has taken over (the link key). With a new key it
only takes over an empty survey; a survey with content is never overwritten, and the problem is
shown in the settings instead.

Not synchronised: the contents of the metadata file (links between surveys), exports, and symbols
deleted from the library on the master.
