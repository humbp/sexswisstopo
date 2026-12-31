# Unreleased
- Fix SVG export failing on Android 13 and older (#365)
- Fork build made for the AGN, with a black theme, the AGN logo as app icon and in the About screen, credit to SexyTopo and its authors, its own signing key and French menu names (Télémètre, Développement)
- Two tablets can survey together over Bluetooth: the one paired with an instrument is the master and always has priority, the other draws, and the sketches and survey stay in sync automatically
- Bluetooth debug log, to help trace problems with instrument connections (shareable from the system log)
- Cross-sections on a leg: made from the long-press menu of a leg, a cut line dragged on the drawing, or a station; the section editor shows the upstream station, the downstream one, both or neither
- Galleries are separate layers: a branch of the survey can be moved on the drawing for readability without changing the survey, with its sketches, and brought back to its origin from any station
- Walls of a gallery lying under another one are shown dashed, only where borders already exist, keeping any colour set by hand; what stays behind where a gallery was moved is only the outline of its first stretch, and details are judged by the gallery they were drawn in
- Each gallery can be given its own colour, transparency and line type
- In the Manage menu, each gallery gets a colour: its stations are ringed in it and every line, area, symbol and text has a fine line to the station it is tied to (a grey cross if tied to none); the Info tool also says which gallery something is tied to
- New sketch tools: reshape (pick a line, then drag it), move, resize and rotate a drawing, delete by instance, an eraser with a size and filters, and custom symbols made from your own components (with new pit, chimney and moonmilk symbols)
- New Info tool giving the length, area (in m²) and details of lines, surfaces, symbols and texts
- Sketch screen controls rebuilt for a portrait tablet: foldable side rail of held buttons (Create, Modify, Erase, Move, Zoom), central pill showing the active menu and its options, swipe to change menu, a round button with Manage, Info, Settings and Standard, and floating Undo and Redo
- Private on-device tally of which controls are used (Statistics screen), to help improve the ergonomics
- Development menu: it now also holds the former Dev & debug items, with only the debugging entries hidden when developer mode is off
- Fictive galleries (Development menu): draw a leg and its station on the plan or an elevation instead of measuring it, by a drag from a station, or a tap for a random one (1 to 8 m, up to 30° off the gallery before, sideways and up or down); each new gallery also gets left, right, up and down splays and a few extra shots, and the end of a fictive gallery can be dragged to move it. The galleries are saved in the survey and drawn dashed, but they and their splays are not yet left out of exports and statistics
- Loop closure (Manage menu): tap the two stations that should be the same place, and the gap is shared along the loop; the measured legs are kept, and the walls, areas, symbols and texts are bent to follow in the plan and the elevation; it can be opened again or undone
- The side rail of the sketch screens can be moved: drag its grip to the other edge or up and down, and it remembers where it was put
- UIS symbols: pit, chimney, too tight, clay, moonmilk and debris redrawn after the UIS signs, and each symbol takes its UIS colour (speleothems yellow-orange, water blue, sand, clay and guano brown, air draught grey), which can still be changed by hand
- Underlying walls: a wall of a gallery crossing under another is solid up to the walls of the gallery above, dashed between them and solid beyond, worked out from the walls drawn and following when galleries are moved
- Correcting a reading in the table moves the drawing with the stations, and Undo Correction and Redo Correction in the Edit menu of the table take the correction back and make it again
- Cave coordinates (Swiss grid) on the first station, from the Trip screen or the station menu
- 1:10000 swisstopo map under the plan, in the layer 0.5 Carte, with an adjustable opacity; in the elevations the same button shows the ground above the main gallery as a curve; both are downloaded once after an internet warning and kept on the device
- KML export of the walls, centre line and entrance for a GIS
- Coordinates of the cave can be read from the tablet GPS, with its precision, or picked on a swisstopo map under a cross
- The Trip screen has a name for the cave, a photo of it (kept in the survey folder) and a map around the entrance; the exploration date is gone from it, as the survey date serves
- The map can be lined up by hand (View menu, in the plan): drag it under the survey, and the shift becomes the correction of the entrance coordinates, after a confirmation
- The Move menu is renamed View: move, rotate, whole survey, active gallery and background map; the active station is shown at the top left in a red outlined triangle; a latched side button is amber so it shows on the black theme
- From Android 13 the app language can be set for SexyTopo alone in the system settings; the manual is also in German

# 2026-12-14 1.16.4
- Fix Therion .th2 export writing decimal commas on phones set to languages such as French, which Therion couldn't read
- Undo and redo in the sketch now count as unsaved changes, so they are autosaved and prompt before closing

# 2026-12-02 1.16.3
- Location permission is no longer requested on Android 12 and above (it was only ever needed for Bluetooth discovery on older devices)

# 2026-12-02 1.16.2
- Fix crash when opening or rotating the sketch screens in landscape (#362)

# 2026-12-01 1.16.1
- New setting (under General) to change display from metres to feet

# 2026-11-27 1.16.0
- New area sketching tool for marking filled regions such as water
- Sketch lines can now be given a semantic type (e.g. wall)
- Context menus (long press) for the the new and existing sketch details; move, resize, change type etc.
- Delete / erase tool can now be dragged to remove multiple details and generally works better
- Big rendering engine refactor with some performance improvements
- Improved line simplification algorithm (with fix for bug which could cause progressive detail loss on joining lines)
- Highlight for active view button in action bar
- Little-used select tool retired to make way for area button
- Snap to Lines quick-menu mode now works more intelligently and is consequently on by default
- Tapping a linked survey in move or select mode offers to open it
- New Edit menu
- Tidy up sketch quick-menu (now with submenus)
- Pressing back out of the app now warns if the survey isn't saved
- Surveys that haven't been saved yet are now autosaved and restored when the app restarts
- Sketch and table edits are now autosaved when you leave a screen, not just when a new leg arrives
- Fix bug where automatic autosave restore was not fetching the extended elevation
- Change default for floating manual-entry buttons on table view to off (can be turned back on in settings, and manual entry can already be triggered from the menu)
- Fix Cavway X1 downward shots being recorded with clinos of 270-360° rather than negative values (#357)
- Lighter blue colour (including display of water) in dark mode for better visibility
- New Auto-Brown Mud quick-menu mode draws sand and clay areas and symbols in brown

# 2026-11-09 1.15.0
- Another new leg agreement algorithm "Slope-corrected angular deltas" that ought to solve issues with taking repeated readings on steep legs while remaining close in spirit to BCRA Grade 5; testing and feedback welcome (#321)
- Splays can now be marked as going to another feature, such as a stal. Survex ... is imported as another feature. Older versions of SexyTopo open these as ordinary splays to a wall (thanks Andrew Atkinson)
- Splays can be disabled from the leg menu or the edit dialog to hide readings (for calibration checks for example). Disabled splays are crossed out in the table, hidden in sketches, and dropped or commented out in file exports (thanks Andrew Atkinson).
- Fix Survex and Therion import of legs that were shot backwards, which were placed in the opposite direction (thanks Andrew Atkinson)
- Fix promoting a splay onto a leg that was shot backwards, which turned the leg round and added the splay in the wrong direction (thanks Andrew Atkinson)
- Fix splays restored from a promoted leg being listed the wrong way round in the table (thanks Andrew Atkinson)
- Fix editing a leg averaged from several shots, such as renaming one of its stations, which replaced the shots with their average. The shots are now kept unless the readings themselves are changed (thanks Andrew Atkinson)
- Fix leg and station comments added from the menu not being treated as an unsaved change (thanks Andrew Atkinson)
- Survex export now writes ISO dates (2026-01-05), which needs Survex 1.4.13 or later; Therion keeps 2026.01.05. Importing either accepts year-month-day dates separated by ".", "/" or "-" (thanks Andrew Atkinson)
- New flowstone symbol, exported to Therion as a flowstone point
- Fix column, air draught and too tight symbols missing from SVG exports
- Add more settings to Therion transient export screen

# 2026-09-30 1.14.0
- Calibration screen reworked: readings are labelled and grouped by the direction they were actually taken in, so the order of shots no longer matters and every reading is used
- Calibration readings can be viewed with their direction, roll and consistency with the rest of their set, and any reading can be replaced or deleted
- Calibration summary of the sets and directions covered, with the least consistent readings analysis shown
- Fix readings sometimes going missing after deleting a station while connected to an instrument (Issue #171)

# 2026-09-25 1.13.2
- Fix DistoXBLE calibration upload never reporting success
- Fix the DistoXBLE being forgotten after connecting to it
- Release notes can now be viewed in-app

# 2026-09-25 1.13.1
- Auto-(re)connect to instrument option, now for all supported instruments and with a time limit (thanks Brendan Hall)
- Fix a disconnected instrument being reported as ready, and a dropped connection being treated as a request to disconnect
- A copyright notice and licence can now be assigned to a survey, along with some light nudging towards free licences (with Andrew Atkinson)
- Legs can be drawn using only their vertical change in the extended elevation (thanks Andrew Atkinson)
- Survex export writes repeated leg readings as separate lines for Survex to average, rather than a pre-averaged leg; Survex and Therion import averages repeated readings back into one leg (thanks Andrew Atkinson)
- Survex export writes extended elevation directions to a separate .espec file instead of *extend commands, which made the .svx invalid; importing a folder picks up the .espec along with the .svx (thanks Andrew Atkinson)
- Survex export writes dates in ISO format (thanks Andrew Atkinson)
- Survex and Therion import recognise ".", ".." and "..." as splay stations as well as "-" (thanks Andrew Atkinson)
- Cross-sections can be added to the extended elevation, including horizontal and vertical sections (thanks Andrew Atkinson)
- Fix Therion export crashing when trip text contains a $ or backslash
- Fix SVG export writing an invalid file when text such as the copyright holder contains < or >

# 2026-07-08 1.12.3
- Fix Survex and Therion backwards leg bug (thanks Andrew Atkinson)

# 2026-07-08 1.12.2
- Fix accidantal omission of bug from 1.12.1

# 2026-07-08 1.12.1
- Fix SVG export writing station label coordinates broken in some locales

# 2026-06-30 1.12.0
- Separate cross-section editing view which also allows moving of sections and orientation adjustment (legacy behaviour can be mostly restored in Settings)
- Data import improvements: better error reporting & allow theolidite readings (thanks Andrew Atkinson)
- Toggleable option to automatically sketch water as blue
- SVG export improvements, including an optional legend and scale bar
- Added "Add Leg" and "Add Splay" to the Tools menu
- Setting for turning on/off floating buttons on Table view (thanks Andrew Atkinson)
- Therion export improvements (thanks Andrew Atkinson)
- Allow commenting on first station (thanks Andrew Atkinson)
- Selectable leg combination method, with endpoint-distance and pairwise options that handle steep legs correctly (#321)
- Inclination now always shows + or - in table
- Pinch-to-zoom now turn-offable
- Made deletion of details easier
- Fix a bug stopping deletion of text details
- Guard against leaving sketch artefacts (dots etc.) on long-pressing to open menu

# 2026-04-28 1.11.2
- Fix a bug causing cross-sections to be initially hidden

# 2026-04-19 1.11.1
- Fix a bug causing symbols to be hidden
- Fix a bug causing deletion radius to be badly calculated

# 2026-04-11 1.11.0
- Extensive Therion file and scrap naming improvements with cross-section handling (thanks Andrew Atkinson)
- Connection lines and splays in XVI export (thanks Andrew Atkinson)
- Added option to merge splay with leg (thanks Andrew Atkinson)
- PocketTopo .top file import support (thanks Andrew Atkinson)
- Trip management overhaul: date picker, team member selection, caver name storage (with Andrew Atkinson)
- LRUD perpendicular mode option (thanks Damian Ivereigh)
- Improved context menus: separate leg and station menus, with from/to station awareness (with Damian Ivereigh). This is partly a reversion to previous behaviour, but keeping the unified station menu across different views.
- New compass display on plan view (turn-offable in sketch quick settings)
- Basic survey sharing support through the Android share system
- Experimental 3D view (a bit of a toy at this point - don't complain about the lack of features!)
- Drawing engine now uses dp instead of pixels for screen-size scaling
- Colour tweaks to distinguish different data items in sketch view
- Sketch items too small to be visible are now culled for performance
- Landscape mode layout improvements
- Version and survey name added to non-survey data files
- Translation updates
- Material3 component and style updates throughout

# 2026-02-21 1.10.2
- Several bugs fixed (thanks Damian Ivereigh and Andrew Atkinson)
- Improved comment handling on table view (thanks Damian Ivereigh)
- SVG export improvements (thanks Damian Ivereigh)
- Work in progress for supporting CavwayX1
- Improved UI for linking surveys
- New "Find Station" tool
- Italian, Spanish, Polish and Portuguese translations
- Some updates to the Manual

# 2026-01-16 1.10.1
- Bugfixes including another rotation bug and station renaming issues

# 2026-01-16 1.10.0
- Table UI redesign - tap to view / edit rows and edit data more intuitively
- Unified context menu - can now do (most) operations from any data view
- Symbols and text now drawn in XVI file for Therion export (thanks TopoDroid!)
- Symbol export now optional
- Material Design for dialogs and remaining views
- Lots of miscellaneous minor UI improvements
- Bugfixes for issues including corrupted SVG export and device rotation crash

# 2025-11-23 1.9.0
- Support for new instruments: the DiscoX, and (very experimentally) CavwayX1
- Improved support for FCL (thanks Michael Glazer)
- Improved leg detection algorithm (thanks Thomas Holder)
- Better formatting and performance for Data Table view
- New SVG export options
- Better colours, especially in dark mode
- Better use of Material Design (i.e. generally looks nicer)
- Menu reorganisation
- Instrument connection quick-action in menu and better instrument state management
- Fullscreen mode toggle
- Miscellaneous bugfixes and other minor UI improvements

# 2024-09-19 1.8.3
- French translation
- FCL support
- Minor bugfixes

# 2024-04-09 1.8.2
- Fix for default Therion export thconfig file possibly refusing to build

# 2024-03-21 1.8.1
- German translation

# 2024-03-02 1.8.0
- Support for symbols
- Export improvements

# 2023-09-19 1.7.0
- Google-enforced change to file handling: users now have to select/create folders or files themselves to open or save things
- Google-enforced Android version increase to SDK 22 (Android 5/Lollipop)
- The file handling changes described above gives users more control over project structure
- Supports the new SAP6 (thanks Phil Underwood for the code)
- Support for the new DistoX BLE (thanks Siwei Tian)
- Bluetooth should now work properly on modern phones
- First attempt at the oft-requested dark mode
- Better scaling of text with bigger screens
- Autosave now tracks more stuff
- Minor performance improvements
- Most text now in XML, paving the way for translations soon
- Minor text improvements
- Minor GUI improvements (thanks Olly Legg for a PR)
- Several minor bug fixes
- Code improvements, e.g. preference code rewritten
- A lot of Google-enforced admin changes
- Git: "master" branch is now "main"
- Github: automated tests now running on check-in to main

# 2021-07-18 1.6.0
- Big performance improvements (thanks Dan Workman)
- Rewrite of the comms logic to better handle different instruments
- Fix a bug with newest versions of Android not being able to access files
- Survey files will now be saved with whitespace instead of just a big text blob
- Most doubles in the code now replaced with floats to save memory and reduce messy casts
- Big tidy up of the code with most lint warnings fixed
- Menu entries tidied up and dev menu now hidden behind a settings flag
- Some instrumented (higher level) tests created, which should start improving stability going forward

# 2021-03-30 1.5.0
- Improvements to text autoscaling

# 2020-01-18 1.4.2
- Fix problems with reversed legs
- Allow partial deletion of sketch lines

# 2020-01-13 1.4.0
- Data entries are now in chronological order
- Made SexyTopo more stable in a bunch of different places
- The station notification buzz should keep working now (hopefully)
- Calibration screen no longer times out
- Several minor UI improvements
- Increase minimum SDK version

# 2019-08-06 1.3.6
- Fixed problems importing PocketTopo files
- Add basic ability to jump between stations in different views
- Minor performance improvement for Table

# 2019-07-31 1.3.5
- Bugfixes

# 2019-07-08 1.3.4
- Fixed linked survey transparency bug
- Some more performance improvements
- Minor change to Therion file layout
- Graphical display of hot corners

# 2019-06-12 1.3.2
- Performance improvements

# 2019-06-09 1.3.1
- Fix major Therion export bug
- Simple SVG exporter

# 2019-06-04 1.3.0
- More performance improvements when updating with new info (more to come)
- Stations with X-sections now have an indicator showing their angle and direction
- Handle any X-section error more gracefully
- Less confusing warning when deleting stations
- System log now starts off at the latest (bottom) entry
- Slight rejigging of menus
- Fix a rare null pointer bug
- Add extra a couple of extra stats to stats page
- Working with the new Shetland Attack Pony (thanks Phil Underwood)
