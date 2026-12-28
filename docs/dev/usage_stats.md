# Usage statistics

`UsageStats` keeps a private tally, in `usage_stats.json` in the app's files folder, of which
controls are used and for how long, to show where the interface could be quicker. It holds only
counters: no survey data, no drawing, no coordinates. Nothing is sent anywhere; the user can share a
CSV export from Settings, Developer, Usage statistics, or clear it. It can be switched off with
Keep usage statistics.

Keys, each with a count and (for times) milliseconds:

- `sketch:<id name>`: a button or action in the sketch screens, by its resource name.
- `menu:<id name>`: a menu item (the same item reaching two handlers counts once).
- `mode:<mode>` and `time_in_mode:<mode>`: the sketch mode chosen, and time spent in each.
- `undo_after:<tool>`: undo pressed with a tool selected, a sign the tool is hard to use.
- `screen:<activity>` and `time_on_screen:<activity>`.

The counts are saved whenever a screen is left. Record with `UsageStats.record`, `recordTime` or
`recordControl`; they do nothing before the app has started or when the setting is off.
